-- =============================================================================
-- Thattanpadi Sree Karinkuttikkavu Temple, Edappal — Kuri Ledger Schema & RLS
-- Target: PostgreSQL 15+ / Supabase Auth + Row Level Security + Atomic RPCs
-- NOTE: Store project URL and anon key only in environment configuration.
--       NEVER embed service_role secrets in client code or VCS repositories.
-- =============================================================================

create extension if not exists "pgcrypto";

-- 1. Roles, Committee Admins & Single-Use Invite Codes
create table if not exists public.admin_users (
    uid uuid primary key references auth.users(id) on delete cascade,
    email text not null unique,
    display_name text not null,
    role_id text not null default 'committee_treasurer',
    role_name text not null default 'Committee Treasurer',
    permissions jsonb not null default '[]'::jsonb,
    super_admin boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.admin_invites (
    id uuid primary key default gen_random_uuid(),
    code_hash text not null unique,
    invited_email text not null default '',
    role_id text not null,
    role_name text not null,
    permissions jsonb not null default '[]'::jsonb,
    used boolean not null default false,
    claimed_by_uid uuid references auth.users(id),
    expires_at timestamptz not null,
    created_by_uid uuid not null references auth.users(id),
    created_at timestamptz not null default now()
);

-- 2. Member Directory & Devotee Profiles
create table if not exists public.user_profiles (
    uid uuid primary key references auth.users(id) on delete cascade,
    email text not null,
    full_name text not null,
    full_name_ml text not null default '',
    phone text not null,
    house_name text not null default '',
    membership_id text not null unique,
    role text not null default 'member' check (role in ('member', 'admin')),
    approval_status text not null default 'pending' check (approval_status in ('pending', 'approved', 'rejected')),
    active_status text not null default 'active' check (active_status in ('active', 'inactive')),
    preferred_language text not null default 'en' check (preferred_language in ('en', 'ml')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.members (
    id uuid primary key default gen_random_uuid(),
    membership_id text not null unique,
    full_name text not null,
    full_name_ml text not null default '',
    phone text not null,
    house_name text not null default '',
    email text not null default '',
    linked_uid uuid references auth.users(id),
    approval_status text not null default 'pending',
    active_status text not null default 'active',
    nominee_name text not null default '',
    nominee_relation text not null default '',
    nominee_phone text not null default '',
    id_proof_type text not null default '',
    id_proof_number_masked text not null default '',
    document_storage_path text not null default '',
    custom_fields jsonb not null default '{}'::jsonb,
    notes text not null default '',
    created_by_uid uuid references auth.users(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 3. Kuri Groups, Enrollments & Schedules
create table if not exists public.kuri_groups (
    id uuid primary key default gen_random_uuid(),
    name text not null,
    name_ml text not null default '',
    kuri_amount bigint not null check (kuri_amount > 0),
    installment_amount bigint not null check (installment_amount > 0),
    duration_months integer not null check (duration_months > 0),
    current_month integer not null default 1,
    collection_day integer not null default 5 check (collection_day between 1 and 31),
    grace_days integer not null default 5 check (grace_days >= 0),
    late_fee_amount bigint not null default 0 check (late_fee_amount >= 0),
    max_advance_months integer not null default 6,
    rules_text text not null default '',
    rules_text_ml text not null default '',
    status text not null default 'active' check (status in ('active', 'completed', 'archived')),
    created_by_uid uuid references auth.users(id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.kuri_enrollments (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references public.kuri_groups(id) on delete cascade,
    member_id uuid not null references public.members(id) on delete cascade,
    linked_uid uuid references auth.users(id),
    token_number integer not null check (token_number > 0),
    total_paid bigint not null default 0 check (total_paid >= 0),
    advance_balance bigint not null default 0 check (advance_balance >= 0),
    outstanding_balance bigint not null default 0 check (outstanding_balance >= 0),
    paid_months_count integer not null default 0,
    prized_month integer,
    status text not null default 'active' check (status in ('active', 'prized', 'completed', 'inactive')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    unique (group_id, token_number)
);

create table if not exists public.installments (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references public.kuri_groups(id) on delete cascade,
    enrollment_id uuid not null references public.kuri_enrollments(id) on delete cascade,
    linked_uid uuid references auth.users(id),
    month_number integer not null check (month_number > 0),
    due_date date not null,
    expected_amount bigint not null check (expected_amount > 0),
    paid_amount bigint not null default 0 check (paid_amount >= 0),
    advance_applied bigint not null default 0 check (advance_applied >= 0),
    penalty_amount bigint not null default 0 check (penalty_amount >= 0),
    status text not null default 'pending' check (status in ('pending', 'partial', 'paid', 'overdue', 'advance')),
    updated_at timestamptz not null default now(),
    unique (enrollment_id, month_number)
);

-- 4. Immutable Receipts, Draws, Cashbook, Maker-Checker & Studio Config Versions
create table if not exists public.payments (
    id uuid primary key default gen_random_uuid(),
    receipt_number text not null unique,
    idempotency_key text not null unique,
    group_id uuid not null references public.kuri_groups(id),
    enrollment_id uuid not null references public.kuri_enrollments(id),
    member_id uuid not null references public.members(id),
    linked_uid uuid references auth.users(id),
    month_number integer not null,
    amount bigint not null check (amount > 0),
    penalty_amount bigint not null default 0 check (penalty_amount >= 0),
    payment_mode text not null check (payment_mode in ('CASH', 'UPI', 'BANK')),
    payment_ref text not null default '',
    proof_storage_path text not null default '',
    qr_payload text not null default '',
    receipt_footer_snapshot text not null default '',
    custom_fields jsonb not null default '{}'::jsonb,
    verification_status text not null default 'verified' check (verification_status in ('pending_verification', 'verified', 'rejected', 'reconciled')),
    recorded_by_uid uuid not null references auth.users(id),
    verified_by_uid uuid references auth.users(id),
    notes text not null default '',
    paid_at timestamptz not null default now()
);

create table if not exists public.kuri_draws (
    id uuid primary key default gen_random_uuid(),
    group_id uuid not null references public.kuri_groups(id),
    month_number integer not null,
    scheduled_date date not null,
    winner_enrollment_id uuid references public.kuri_enrollments(id),
    winner_token integer,
    prize_amount bigint not null check (prize_amount > 0),
    payout_status text not null default 'scheduled' check (payout_status in ('scheduled', 'drawn', 'disbursed')),
    payout_mode text not null default '',
    payout_reference text not null default '',
    conducted_by_uid uuid references auth.users(id),
    draw_date timestamptz not null default now(),
    unique (group_id, month_number)
);

create table if not exists public.cashbook_entries (
    id uuid primary key default gen_random_uuid(),
    entry_type text not null check (entry_type in ('KURI_COLLECTION', 'KURI_PAYOUT', 'TEMPLE_INCOME', 'TEMPLE_EXPENSE', 'RECONCILIATION')),
    category text not null,
    category_ml text not null default '',
    amount bigint not null,
    payment_mode text not null check (payment_mode in ('CASH', 'UPI', 'BANK')),
    reference_id text not null default '',
    group_id uuid references public.kuri_groups(id),
    description text not null default '',
    recorded_by_uid uuid not null references auth.users(id),
    entry_date timestamptz not null default now()
);

create table if not exists public.approval_requests (
    id uuid primary key default gen_random_uuid(),
    request_type text not null,
    target_id text not null,
    summary text not null,
    amount bigint not null default 0,
    payload jsonb not null default '{}'::jsonb,
    maker_uid uuid not null references auth.users(id),
    checker_uid uuid references auth.users(id),
    status text not null default 'pending_checker' check (status in ('pending_checker', 'approved', 'rejected')),
    decision_notes text not null default '',
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table if not exists public.audit_logs (
    id uuid primary key default gen_random_uuid(),
    actor_uid uuid not null references auth.users(id),
    action_type text not null,
    target_collection text not null,
    target_id text not null,
    summary text not null,
    created_at timestamptz not null default now()
);

create table if not exists public.app_configs (
    id text primary key default 'live',
    version bigint not null default 1,
    config_json jsonb not null,
    updated_by_uid uuid references auth.users(id),
    updated_at timestamptz not null default now()
);

create table if not exists public.config_versions (
    version bigint primary key,
    config_json jsonb not null,
    change_note text not null,
    published_by_uid uuid not null references auth.users(id),
    published_at timestamptz not null default now()
);

-- 5. Zero-Trust Row Level Security (RLS)
alter table public.admin_users enable row level security;
alter table public.admin_invites enable row level security;
alter table public.user_profiles enable row level security;
alter table public.members enable row level security;
alter table public.kuri_groups enable row level security;
alter table public.kuri_enrollments enable row level security;
alter table public.installments enable row level security;
alter table public.payments enable row level security;
alter table public.kuri_draws enable row level security;
alter table public.cashbook_entries enable row level security;
alter table public.approval_requests enable row level security;
alter table public.audit_logs enable row level security;
alter table public.app_configs enable row level security;
alter table public.config_versions enable row level security;

create or replace function public.is_temple_admin()
returns boolean language sql stable security definer as $$
    select exists (select 1 from public.admin_users where uid = auth.uid());
$$;

create or replace function public.is_super_admin()
returns boolean language sql stable security definer as $$
    select exists (select 1 from public.admin_users where uid = auth.uid() and super_admin = true);
$$;

-- Profiles: users read/update non-privileged fields of own profile; never self-promote role
create policy "profiles_select_own_or_admin" on public.user_profiles
    for select using (uid = auth.uid() or public.is_temple_admin());
create policy "profiles_insert_member_only" on public.user_profiles
    for insert with check (uid = auth.uid() and role = 'member' and approval_status = 'pending');
create policy "profiles_update_admin_only" on public.user_profiles
    for update using (public.is_temple_admin());

-- Ledger & Financial tables: members read own; committee admins manage with RBAC
create policy "members_read_own_or_admin" on public.members
    for select using (linked_uid = auth.uid() or public.is_temple_admin());
create policy "members_admin_write" on public.members
    for all using (public.is_temple_admin()) with check (public.is_temple_admin());

create policy "enrollments_read" on public.kuri_enrollments
    for select using (linked_uid = auth.uid() or public.is_temple_admin());
create policy "enrollments_admin_write" on public.kuri_enrollments
    for all using (public.is_temple_admin()) with check (public.is_temple_admin());

create policy "installments_read" on public.installments
    for select using (linked_uid = auth.uid() or public.is_temple_admin());
create policy "installments_admin_write" on public.installments
    for all using (public.is_temple_admin()) with check (public.is_temple_admin());

create policy "payments_read" on public.payments
    for select using (linked_uid = auth.uid() or public.is_temple_admin());
create policy "payments_insert_proof_or_admin" on public.payments
    for insert with check (
        public.is_temple_admin()
        or (linked_uid = auth.uid() and verification_status = 'pending_verification')
    );

create policy "audit_immutable_read_admin" on public.audit_logs
    for select using (public.is_temple_admin());
create policy "audit_append_only" on public.audit_logs
    for insert with check (public.is_temple_admin());

create policy "app_config_read_authenticated" on public.app_configs
    for select using (auth.role() = 'authenticated');
create policy "app_config_super_admin_write" on public.app_configs
    for all using (public.is_super_admin()) with check (public.is_super_admin());

-- 6. Atomic Server-Side RPC: Single-Use Invite Redemption
create or replace function public.claim_admin_invite(p_plaintext_code text, p_display_name text)
returns jsonb language plpgsql security definer set search_path = public as $$
declare
    v_hash text := encode(digest(trim(p_plaintext_code), 'sha256'), 'hex');
    v_inv public.admin_invites%rowtype;
begin
    select * into v_inv from public.admin_invites
    where code_hash = v_hash and used = false and expires_at > now()
    for update;

    if not found then
        raise exception 'Invalid or expired committee invite code';
    end if;

    insert into public.admin_users (uid, email, display_name, role_id, role_name, permissions, super_admin)
    values (
        auth.uid(),
        coalesce(auth.jwt()->>'email', ''),
        p_display_name,
        v_inv.role_id,
        v_inv.role_name,
        v_inv.permissions,
        (v_inv.role_id = 'super_admin')
    )
    on conflict (uid) do update set role_id = excluded.role_id, role_name = excluded.role_name, permissions = excluded.permissions;

    update public.admin_invites set used = true, claimed_by_uid = auth.uid() where id = v_inv.id;
    return jsonb_build_object('status', 'activated', 'role_name', v_inv.role_name);
end;
$$;
