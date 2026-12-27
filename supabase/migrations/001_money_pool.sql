-- Money Pool schema. Run this in Supabase SQL Editor.
create extension if not exists pgcrypto with schema extensions;

create table if not exists public.admin_allowlist (
  email text primary key,
  created_at timestamptz not null default now()
);

create table if not exists public.groups (
  id uuid primary key default gen_random_uuid(),
  admin_id uuid not null references auth.users(id) on delete cascade,
  name text not null,
  contribution_amount integer not null check (contribution_amount > 0),
  currency text not null default 'EGP',
  member_count integer not null default 5 check (member_count = 5),
  group_code_hash text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.group_members (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.groups(id) on delete cascade,
  member_no integer not null check (member_no between 1 and 5),
  member_name text not null,
  user_id uuid references auth.users(id) on delete set null,
  joined_at timestamptz not null default now(),
  unique(group_id, member_no),
  unique(group_id, user_id)
);

create table if not exists public.group_access (
  group_id uuid not null references public.groups(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  member_no integer not null check (member_no between 1 and 5),
  created_at timestamptz not null default now(),
  primary key(group_id, user_id),
  unique(group_id, member_no)
);

create table if not exists public.pool_cycles (
  id uuid primary key default gen_random_uuid(),
  group_id uuid not null references public.groups(id) on delete cascade,
  cycle_number integer not null check (cycle_number >= 1),
  recipient_member_no integer not null check (recipient_member_no between 1 and 5),
  status text not null default 'collecting' check (status in ('collecting','ready','paid')),
  created_at timestamptz not null default now(),
  completed_at timestamptz,
  unique(group_id, cycle_number)
);

create table if not exists public.payments (
  id uuid primary key default gen_random_uuid(),
  cycle_id uuid not null references public.pool_cycles(id) on delete cascade,
  member_no integer not null check (member_no between 1 and 5),
  amount integer not null check (amount > 0),
  is_paid boolean not null default false,
  paid_at timestamptz,
  confirmed_by uuid references auth.users(id),
  unique(cycle_id, member_no)
);

create index if not exists group_members_user_idx on public.group_members(user_id);
create index if not exists group_access_user_idx on public.group_access(user_id);
create index if not exists pool_cycles_group_idx on public.pool_cycles(group_id, cycle_number desc);

create or replace function public.is_group_admin(p_group_id uuid)
returns boolean language sql stable security definer set search_path = '' as $$
  select exists(select 1 from public.groups g where g.id = p_group_id and g.admin_id = auth.uid());
$$;

create or replace function public.can_view_group(p_group_id uuid)
returns boolean language sql stable security definer set search_path = '' as $$
  select public.is_group_admin(p_group_id)
      or exists(select 1 from public.group_access a where a.group_id = p_group_id and a.user_id = auth.uid());
$$;

create or replace function public.create_group(p_name text, p_contribution_amount integer)
returns table(group_id uuid, group_code text)
language plpgsql security definer set search_path = '' as $$
declare
  v_group_id uuid;
  v_code text;
  v_email text;
begin
  select lower(coalesce(auth.jwt() ->> 'email','')) into v_email;
  if not exists(select 1 from public.admin_allowlist a where lower(a.email) = v_email) then
    raise exception 'This account is not authorized as the administrator';
  end if;
  if p_contribution_amount <= 0 then raise exception 'Contribution must be greater than zero'; end if;
  v_code := upper(substr(encode(extensions.gen_random_bytes(8), 'hex'), 1, 10));
  insert into public.groups(admin_id, name, contribution_amount, group_code_hash)
    values(auth.uid(), coalesce(nullif(trim(p_name),''),'Money Pool'), p_contribution_amount,
           encode(extensions.digest(v_code, 'sha256'), 'hex'))
    returning id into v_group_id;
  insert into public.group_members(group_id, member_no, member_name)
    select v_group_id, n, 'Member ' || n from generate_series(1,5) n;
  insert into public.pool_cycles(group_id, cycle_number, recipient_member_no)
    values(v_group_id, 1, 1);
  insert into public.payments(cycle_id, member_no, amount)
    select (select id from public.pool_cycles where group_id = v_group_id and cycle_number = 1), n, p_contribution_amount
    from generate_series(1,5) n;
  return query select v_group_id, v_code;
end;
$$;

create or replace function public.redeem_group_code(p_code text, p_member_name text)
returns integer language plpgsql security definer set search_path = '' as $$
declare
  v_group public.groups%rowtype;
  v_member_no integer;
begin
  if auth.uid() is null then raise exception 'Sign in first'; end if;
  if length(trim(coalesce(p_member_name,''))) < 2 then raise exception 'Enter your name'; end if;
  select * into v_group from public.groups g
   where g.group_code_hash = encode(extensions.digest(upper(trim(p_code)), 'sha256'), 'hex')
   order by g.created_at desc limit 1;
  if v_group.id is null then raise exception 'Invalid group code'; end if;
  if exists(select 1 from public.group_access a where a.group_id = v_group.id and a.user_id = auth.uid()) then
    select a.member_no into v_member_no from public.group_access a where a.group_id = v_group.id and a.user_id = auth.uid();
    return v_member_no;
  end if;
  select m.member_no into v_member_no from public.group_members m
    where m.group_id = v_group.id and m.user_id is null order by m.member_no limit 1 for update;
  if v_member_no is null then raise exception 'This group already has five members'; end if;
  update public.group_members set user_id = auth.uid(), member_name = trim(p_member_name)
    where group_id = v_group.id and member_no = v_member_no;
  insert into public.group_access(group_id, user_id, member_no) values(v_group.id, auth.uid(), v_member_no);
  return v_member_no;
end;
$$;

create or replace function public.confirm_payment(p_group_id uuid, p_member_no integer)
returns void language plpgsql security definer set search_path = '' as $$
declare v_cycle public.pool_cycles%rowtype;
begin
  if not public.is_group_admin(p_group_id) then raise exception 'Only the administrator can confirm payments'; end if;
  select * into v_cycle from public.pool_cycles c where c.group_id = p_group_id and c.status = 'collecting'
    order by c.cycle_number desc limit 1 for update;
  if v_cycle.id is null then raise exception 'No active collection cycle'; end if;
  update public.payments set is_paid = true, paid_at = now(), confirmed_by = auth.uid()
    where cycle_id = v_cycle.id and member_no = p_member_no;
  if not found then raise exception 'Member payment record not found'; end if;
  if not exists(select 1 from public.payments p where p.cycle_id = v_cycle.id and not p.is_paid) then
    update public.pool_cycles set status = 'ready' where id = v_cycle.id;
  end if;
end;
$$;

create or replace function public.complete_payout(p_group_id uuid)
returns void language plpgsql security definer set search_path = '' as $$
declare v_cycle public.pool_cycles%rowtype;
begin
  if not public.is_group_admin(p_group_id) then raise exception 'Only the administrator can complete a payout'; end if;
  select * into v_cycle from public.pool_cycles c where c.group_id = p_group_id
    order by c.cycle_number desc limit 1 for update;
  if v_cycle.status <> 'ready' then raise exception 'All five payments must be confirmed before payout'; end if;
  update public.pool_cycles set status = 'paid', completed_at = now() where id = v_cycle.id;
end;
$$;

create or replace function public.start_next_cycle(p_group_id uuid)
returns void language plpgsql security definer set search_path = '' as $$
declare v_prev public.pool_cycles%rowtype; v_next integer; v_amount integer;
begin
  if not public.is_group_admin(p_group_id) then raise exception 'Only the administrator can start the next cycle'; end if;
  select * into v_prev from public.pool_cycles c where c.group_id = p_group_id
    order by c.cycle_number desc limit 1 for update;
  if v_prev.status <> 'paid' then raise exception 'Complete the current payout first'; end if;
  v_next := v_prev.cycle_number + 1;
  select g.contribution_amount into v_amount from public.groups g where g.id = p_group_id;
  insert into public.pool_cycles(group_id, cycle_number, recipient_member_no)
    values(p_group_id, v_next, ((v_next - 1) % 5) + 1);
  insert into public.payments(cycle_id, member_no, amount)
    select (select c.id from public.pool_cycles c where c.group_id = p_group_id and c.cycle_number = v_next), n, v_amount
    from generate_series(1,5) n;
end;
$$;

create or replace view public.group_dashboard with (security_invoker = true) as
select g.id as group_id, g.name as group_name, g.contribution_amount, g.currency, g.member_count
from public.groups g;

create or replace view public.member_status with (security_invoker = true) as
select g.id as group_id, m.member_no, m.member_name, p.is_paid, p.paid_at
from public.groups g
join public.pool_cycles c on c.group_id = g.id
join public.group_members m on m.group_id = g.id
join public.payments p on p.cycle_id = c.id and p.member_no = m.member_no
where c.cycle_number = (select max(c2.cycle_number) from public.pool_cycles c2 where c2.group_id = g.id);

alter table public.admin_allowlist enable row level security;
alter table public.groups enable row level security;
alter table public.group_members enable row level security;
alter table public.group_access enable row level security;
alter table public.pool_cycles enable row level security;
alter table public.payments enable row level security;

create policy groups_read on public.groups for select to authenticated using (public.can_view_group(id));
create policy members_read on public.group_members for select to authenticated using (public.can_view_group(group_id));
create policy access_read_self on public.group_access for select to authenticated using (user_id = auth.uid());
create policy cycles_read on public.pool_cycles for select to authenticated using (public.can_view_group(group_id));
create policy payments_read on public.payments for select to authenticated using (
  exists(select 1 from public.pool_cycles c where c.id = cycle_id and public.can_view_group(c.group_id))
);

revoke all on public.admin_allowlist from anon, authenticated;
revoke all on public.groups, public.group_members, public.group_access, public.pool_cycles, public.payments from anon, authenticated;
grant select on public.groups to authenticated;
grant select on public.group_members, public.group_access, public.pool_cycles, public.payments to authenticated;
grant select on public.group_dashboard, public.member_status to authenticated;
grant execute on function public.create_group(text, integer) to authenticated;
grant execute on function public.redeem_group_code(text, text) to authenticated;
grant execute on function public.confirm_payment(uuid, integer) to authenticated;
grant execute on function public.complete_payout(uuid) to authenticated;
grant execute on function public.start_next_cycle(uuid) to authenticated;
grant execute on function public.is_group_admin(uuid) to authenticated;
grant execute on function public.can_view_group(uuid) to authenticated;

-- After creating your admin user in Supabase Authentication, run:
-- insert into public.admin_allowlist(email) values ('YOUR_ADMIN_EMAIL');
