# Money Pool — Android source

A Kotlin + Jetpack Compose Android app for a private five-person rotating savings pool. The backend is Supabase (PostgreSQL + Auth + PostgREST).

## What is included

- Exactly five member slots per group.
- One shared invitation code for members to join.
- One administrator account per group (the account that created it).
- Only the administrator can confirm payments, complete a payout, or start the next cycle.
- The next recipient rotates automatically: member 1, 2, 3, 4, 5, then back to 1.
- Each cycle is blocked until all five payments are confirmed and the administrator marks the payout complete.
- Members can see the five names and payment status.

The app refreshes data when the Refresh icon is tapped; it does not currently use a live WebSocket subscription.

## 1. Create the Supabase project

1. Create a project at https://supabase.com.
2. Open **SQL Editor** and run `supabase/migrations/001_money_pool.sql`.
3. In **Authentication → Users**, create your administrator account with email and password.
4. Copy that user's exact email and run this SQL in the SQL Editor:

   ```sql
   insert into public.admin_allowlist(email) values ('YOUR_ADMIN_EMAIL');
   ```

5. In **Authentication → Sign In / Providers**, enable **Anonymous Sign-Ins**. Members use anonymous accounts and join with the shared group code.
6. From **Project Settings → API**, copy the Project URL and the `anon` / publishable key. Never put the `service_role` key in the Android app.

## 2. Add Supabase settings

Open `app/build.gradle.kts` and replace the two empty values in `buildConfigField`:

```kotlin
buildConfigField("String", "SUPABASE_URL", "\"https://YOUR_PROJECT.supabase.co\"")
buildConfigField("String", "SUPABASE_ANON_KEY", "\"YOUR_SUPABASE_ANON_OR_PUBLISHABLE_KEY\"")
```

Do not commit private keys. The anon/publishable key is designed for client use; database access is protected by RLS and the server-side functions. For a public GitHub repository, use a private repository or inject values through CI secrets before publishing a production build.

## 3. Build the Android app

1. Open this folder in Android Studio (recent stable version).
2. Allow Gradle sync and install Android SDK 36 if prompted.
3. Run the `app` configuration on an Android 8.0+ device/emulator.

The GitHub Actions workflow in `.github/workflows/android.yml` builds a debug APK. Add `SUPABASE_URL` and `SUPABASE_ANON_KEY` as GitHub Actions secrets and update the workflow to inject them if you want CI to build a configured app. Do not publish a configured APK containing credentials in a public artifact.

## 4. Use the app

1. Sign in as the administrator.
2. Create a group and set the monthly contribution (example: 500 EGP).
3. Share the generated group code with the other four people. The administrator is the group owner; the five member slots are the five contributors. If you want the administrator to also be one of the five contributors, join the group from a separate member session/device using the group code.
4. Each member joins with their name and the group code.
5. The administrator confirms each payment after receiving it.
6. When all five are paid, the administrator marks the payout completed, then starts the next cycle.

Example: 5 members × 500 EGP = 2,500 EGP per cycle.

## Important production notes

- This is a starter project, not a financial custody or payment-processing system. It records administrator-confirmed payments; it does not move money.
- Admin allowlisting is email-based. Keep the allowlist limited to the administrator's email.
- The app currently keeps the access token in memory, so users sign in again after restarting the app. Add secure token persistence/refresh before production.
- Member anonymous accounts are tied to the app installation/session. If app data is cleared, the member may need to join again; the group slot remains assigned to the old anonymous user until an administrator-supported recovery flow is implemented. Do not clear app data for a joined member account.
- Add a secure admin recovery and member transfer workflow before using this for real pooled funds.
- The shared group code is a bearer invitation secret. Share it privately and do not post it publicly.
