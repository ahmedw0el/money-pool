# Money Pool Android — Demo Mode

A Kotlin + Jetpack Compose / Material 3 preview of a five-member rotating money pool.

## Run the demo (no API required)

1. Open this project in Android Studio.
2. Let Gradle sync.
3. Run the `app` configuration on an emulator or Android device.
4. On the welcome screen, choose **Continue as any member** and tap any sample member, or choose **Enter as administrator (bypass)**.

No email, password, group code, Supabase project, API key, or internet connection is required for this preview.

## Demo credentials

There are no credentials. Every role is deliberately open in demo mode.

- Administrator: tap **Enter as administrator (bypass)**.
- Members: Ahmed, Mona, Omar, Sara, or Youssef.
- Sample group code shown in the app: `DEMO2026` (display-only; it is not validated).
- Monthly contribution: 500 EGP per member.
- Total payout: 2,500 EGP per cycle.

## What you can test

- Switch between administrator and any of the five member views.
- Members can view the payment status but cannot confirm payments.
- The demo administrator can mark any member as paid.
- Payout completion stays disabled until all five members are marked paid.
- After payout completion, the administrator can start the next cycle.
- The recipient rotates automatically to the next member.
- **Reset demo** restores the initial sample payments.

## Important limitations

This build is a local UI prototype. Demo changes exist only in app memory and reset when the process is restarted. It does not connect to Supabase or any backend, does not authenticate users, and does not move real money. The `Api.kt` and SQL migration are retained as the planned backend foundation but are not used by this demo screen.

Before a real release, replace the demo bypass with secure authentication and server-side authorization. Never ship the bypass build as a production money-handling app.
