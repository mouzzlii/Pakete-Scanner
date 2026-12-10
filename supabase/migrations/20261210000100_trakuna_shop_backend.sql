-- TRAKUNA shop backend: tenant isolation, staff invitations, parcel sync.
-- Apply once to a fresh TRAKUNA Supabase project. Never put service-role keys in Android.

create schema if not exists private;
revoke all on schema private from public, anon;
grant usage on schema private to authenticated;

create table public.shops (
  id uuid primary key default gen_random_uuid(),
  name text not null check (char_length(btrim(name)) between 2 and 100),
  created_by uuid not null references auth.users(id) on delete restrict,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index shops_created_by_idx on public.shops(created_by);

create table public.shop_memberships (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null check (role in ('admin','employee')),
  status text not null default 'active' check (status in ('active','suspended','revoked')),
  created_at timestamptz not null default now(),
  unique (shop_id,user_id)
);

create index shop_memberships_user_idx on public.shop_memberships(user_id);

create table public.devices (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  device_name text not null default 'Android-Gerät' check (char_length(device_name) between 1 and 80),
  app_version text check (app_version is null or char_length(app_version) <= 40),
  created_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  revoked_at timestamptz
);

create index devices_shop_idx on public.devices(shop_id);
create index devices_user_idx on public.devices(user_id);

create table public.parcels (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id) on delete cascade,
  code text not null check (char_length(btrim(code)) between 1 and 160),
  carrier text not null check (carrier in ('Hermes','DPD','GLS','UPS','DHL','FedEx')),
  created_by uuid not null default auth.uid() references auth.users(id) on delete restrict,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (shop_id,id)
);
create unique index parcels_shop_code_unique on public.parcels(shop_id,upper(btrim(code)));
create index parcels_shop_created_idx on public.parcels(shop_id,created_at desc);
create index parcels_created_by_idx on public.parcels(created_by);

create table public.warehouse_entries (
  parcel_id uuid primary key,
  shop_id uuid not null references public.shops(id) on delete cascade,
  location text not null check (char_length(btrim(location)) between 1 and 60),
  status text not null default 'EINGELAGERT'
    check (status in ('EINGELAGERT','ABHOLBEREIT','ABGEHOLT')),
  updated_by uuid not null default auth.uid() references auth.users(id) on delete restrict,
  updated_at timestamptz not null default now(),
  constraint warehouse_parcel_same_shop_fk
    foreign key (shop_id,parcel_id) references public.parcels(shop_id,id) on delete cascade
);
create index warehouse_entries_shop_idx on public.warehouse_entries(shop_id);
create index warehouse_entries_updated_by_idx on public.warehouse_entries(updated_by);
create index warehouse_entries_shop_parcel_idx on public.warehouse_entries(shop_id,parcel_id);

create table public.audit_events (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id) on delete cascade,
  actor_id uuid not null default auth.uid() references auth.users(id) on delete restrict,
  parcel_id uuid,
  event_type text not null check (char_length(event_type) between 1 and 80),
  carrier text check (carrier is null or carrier in ('Hermes','DPD','GLS','UPS','DHL','FedEx')),
  created_at timestamptz not null default now(),
  constraint audit_parcel_same_shop_fk
    foreign key (shop_id,parcel_id) references public.parcels(shop_id,id)
    on delete set null (parcel_id)
);
create index audit_events_shop_created_idx on public.audit_events(shop_id,created_at desc);
create index audit_events_actor_idx on public.audit_events(actor_id);
create index audit_events_shop_parcel_idx on public.audit_events(shop_id,parcel_id);

create table public.shop_invitations (
  id uuid primary key default gen_random_uuid(),
  shop_id uuid not null references public.shops(id) on delete cascade,
  email text not null check (email=lower(btrim(email)) and char_length(email) between 3 and 254),
  role text not null default 'employee' check (role='employee'),
  token_hash bytea not null unique,
  created_by uuid not null references auth.users(id) on delete restrict,
  expires_at timestamptz not null,
  accepted_at timestamptz,
  created_at timestamptz not null default now()
);
create index shop_invitations_shop_idx on public.shop_invitations(shop_id);
create index shop_invitations_created_by_idx on public.shop_invitations(created_by);
create unique index shop_invitations_pending_unique
  on public.shop_invitations(shop_id,email) where accepted_at is null;

-- Tenant checks read the authoritative membership table, never user-editable metadata.
create or replace function private.is_shop_member(p_shop_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select exists (
    select 1 from public.shop_memberships m
    where m.shop_id=p_shop_id and m.user_id=(select auth.uid()) and m.status='active'
  );
$$;

create or replace function private.is_shop_admin(p_shop_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
  select exists (
    select 1 from public.shop_memberships m
    where m.shop_id=p_shop_id and m.user_id=(select auth.uid())
      and m.status='active' and m.role='admin'
  );
$$;

create or replace function private.touch_updated_at()
returns trigger language plpgsql set search_path = ''
as $$
begin
  new.updated_at := now();
  return new;
end;
$$;

create or replace function private.touch_warehouse_updated_at()
returns trigger language plpgsql set search_path = ''
as $$
begin
  new.updated_at := now();
  new.updated_by := auth.uid();
  return new;
end;
$$;

create trigger shops_touch_updated_at before update on public.shops
for each row execute function private.touch_updated_at();
create trigger parcels_touch_updated_at before update on public.parcels
for each row execute function private.touch_updated_at();
create trigger warehouse_touch_updated_at before update on public.warehouse_entries
for each row execute function private.touch_warehouse_updated_at();

-- Privileged internals are outside the exposed API schema and use a fixed empty search_path.
create or replace function private.create_shop_internal(p_name text)
returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_user_id uuid := auth.uid(); v_shop_id uuid;
begin
  if v_user_id is null or not exists (
    select 1 from auth.users u where u.id=v_user_id and u.email_confirmed_at is not null
  ) then raise exception 'VERIFIED_ACCOUNT_REQUIRED' using errcode='28000'; end if;
  if p_name is null or char_length(btrim(p_name)) not between 2 and 100 then
    raise exception 'INVALID_SHOP_NAME' using errcode='22023';
  end if;
  insert into public.shops(name,created_by) values(btrim(p_name),v_user_id) returning id into v_shop_id;
  insert into public.shop_memberships(shop_id,user_id,role) values(v_shop_id,v_user_id,'admin');
  return v_shop_id;
end;
$$;

create or replace function private.create_shop_invitation_internal(p_shop_id uuid,p_email text)
returns table(invitation_token text,expires_at timestamptz)
language plpgsql security definer set search_path = ''
as $$
declare v_token text; v_expires timestamptz := now()+interval '7 days';
begin
  if auth.uid() is null then raise exception 'AUTH_REQUIRED' using errcode='28000'; end if;
  if not private.is_shop_admin(p_shop_id) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
  if p_email is null or p_email !~* '^[A-Z0-9._%+-]+@[A-Z0-9.-]+[.][A-Z]{2,}$' then
    raise exception 'INVALID_EMAIL' using errcode='22023';
  end if;
  v_token := encode(extensions.gen_random_bytes(32),'hex');
  insert into public.shop_invitations(shop_id,email,role,token_hash,created_by,expires_at)
  values(p_shop_id,lower(btrim(p_email)),'employee',
    extensions.digest(convert_to(v_token,'UTF8'),'sha256'),auth.uid(),v_expires)
  on conflict (shop_id,email) where accepted_at is null
  do update set token_hash=excluded.token_hash,created_by=excluded.created_by,
    expires_at=excluded.expires_at,created_at=now();
  return query select v_token,v_expires;
end;
$$;

create or replace function private.redeem_shop_invitation_internal(p_token text)
returns uuid language plpgsql security definer set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_email text := lower(coalesce(auth.jwt()->>'email',''));
  v_invitation public.shop_invitations%rowtype;
begin
  if v_user_id is null or not exists (
    select 1 from auth.users u where u.id=v_user_id and u.email_confirmed_at is not null
  ) then raise exception 'VERIFIED_ACCOUNT_REQUIRED' using errcode='28000'; end if;
  if p_token is null or char_length(p_token)<>64 then
    raise exception 'INVALID_INVITATION' using errcode='22023';
  end if;
  select * into v_invitation from public.shop_invitations i
    where i.token_hash=extensions.digest(convert_to(p_token,'UTF8'),'sha256') for update;
  if not found or v_invitation.accepted_at is not null or v_invitation.expires_at<=now() then
    raise exception 'INVITATION_INVALID_OR_EXPIRED' using errcode='22023';
  end if;
  if v_email='' or v_email<>v_invitation.email then
    raise exception 'INVITATION_EMAIL_MISMATCH' using errcode='42501';
  end if;
  if exists(select 1 from public.shop_memberships m
    where m.shop_id=v_invitation.shop_id and m.user_id=v_user_id) then
    raise exception 'ALREADY_MEMBER' using errcode='23505';
  end if;
  insert into public.shop_memberships(shop_id,user_id,role)
    values(v_invitation.shop_id,v_user_id,'employee');
  update public.shop_invitations set accepted_at=now() where id=v_invitation.id;
  return v_invitation.shop_id;
end;
$$;

create or replace function private.revoke_shop_invitation_internal(p_invitation_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
begin
  update public.shop_invitations i set expires_at=now()
  where i.id=p_invitation_id and private.is_shop_admin(i.shop_id) and i.accepted_at is null;
  if not found then raise exception 'INVITATION_NOT_FOUND_OR_ALREADY_USED' using errcode='22023'; end if;
end;
$$;

create or replace function private.set_shop_member_status_internal(p_shop_id uuid,p_user_id uuid,p_status text)
returns void language plpgsql security definer set search_path = ''
as $$
declare v_role text;
begin
  if auth.uid() is null then raise exception 'AUTH_REQUIRED' using errcode='28000'; end if;
  if not private.is_shop_admin(p_shop_id) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
  if p_user_id=auth.uid() then raise exception 'CANNOT_CHANGE_OWN_MEMBERSHIP' using errcode='42501'; end if;
  if p_status not in ('active','suspended','revoked') then raise exception 'INVALID_STATUS' using errcode='22023'; end if;
  select role into v_role from public.shop_memberships
    where shop_id=p_shop_id and user_id=p_user_id for update;
  if not found or v_role<>'employee' then raise exception 'EMPLOYEE_NOT_FOUND' using errcode='22023'; end if;
  update public.shop_memberships set status=p_status where shop_id=p_shop_id and user_id=p_user_id;
end;
$$;

revoke all on function private.is_shop_member(uuid) from public,anon;
revoke all on function private.is_shop_admin(uuid) from public,anon;
revoke all on function private.create_shop_internal(text) from public,anon;
revoke all on function private.create_shop_invitation_internal(uuid,text) from public,anon;
revoke all on function private.redeem_shop_invitation_internal(text) from public,anon;
revoke all on function private.revoke_shop_invitation_internal(uuid) from public,anon;
revoke all on function private.set_shop_member_status_internal(uuid,uuid,text) from public,anon;
grant execute on function private.is_shop_member(uuid) to authenticated;
grant execute on function private.is_shop_admin(uuid) to authenticated;
grant execute on function private.create_shop_internal(text) to authenticated;
grant execute on function private.create_shop_invitation_internal(uuid,text) to authenticated;
grant execute on function private.redeem_shop_invitation_internal(text) to authenticated;
grant execute on function private.revoke_shop_invitation_internal(uuid) to authenticated;
grant execute on function private.set_shop_member_status_internal(uuid,uuid,text) to authenticated;

-- Public RPC wrappers are SECURITY INVOKER; authorization stays in the private routines.
create or replace function public.create_shop(p_name text)
returns uuid language sql security invoker set search_path = ''
as $$ select private.create_shop_internal(p_name); $$;
create or replace function public.create_shop_invitation(p_shop_id uuid,p_email text)
returns table(invitation_token text,expires_at timestamptz)
language sql security invoker set search_path = ''
as $$ select * from private.create_shop_invitation_internal(p_shop_id,p_email); $$;
create or replace function public.redeem_shop_invitation(p_token text)
returns uuid language sql security invoker set search_path = ''
as $$ select private.redeem_shop_invitation_internal(p_token); $$;
create or replace function public.revoke_shop_invitation(p_invitation_id uuid)
returns void language sql security invoker set search_path = ''
as $$ select private.revoke_shop_invitation_internal(p_invitation_id); $$;
create or replace function public.set_shop_member_status(p_shop_id uuid,p_user_id uuid,p_status text)
returns void language sql security invoker set search_path = ''
as $$ select private.set_shop_member_status_internal(p_shop_id,p_user_id,p_status); $$;

revoke all on function public.create_shop(text) from public,anon;
revoke all on function public.create_shop_invitation(uuid,text) from public,anon;
revoke all on function public.redeem_shop_invitation(text) from public,anon;
revoke all on function public.revoke_shop_invitation(uuid) from public,anon;
revoke all on function public.set_shop_member_status(uuid,uuid,text) from public,anon;
grant execute on function public.create_shop(text) to authenticated;
grant execute on function public.create_shop_invitation(uuid,text) to authenticated;
grant execute on function public.redeem_shop_invitation(text) to authenticated;
grant execute on function public.revoke_shop_invitation(uuid) to authenticated;
grant execute on function public.set_shop_member_status(uuid,uuid,text) to authenticated;

alter table public.shops enable row level security;
alter table public.shop_memberships enable row level security;
alter table public.devices enable row level security;
alter table public.parcels enable row level security;
alter table public.warehouse_entries enable row level security;
alter table public.audit_events enable row level security;
alter table public.shop_invitations enable row level security;

revoke all on all tables in schema public from public,anon,authenticated;
grant select on public.shops to authenticated;
grant update(name) on public.shops to authenticated;
grant select on public.shop_memberships to authenticated;
grant select,insert,delete on public.devices to authenticated;
grant update(device_name,app_version,last_seen_at,revoked_at) on public.devices to authenticated;
grant select,insert,delete on public.parcels to authenticated;
grant update(code,carrier) on public.parcels to authenticated;
grant select,insert,delete on public.warehouse_entries to authenticated;
grant update(location,status) on public.warehouse_entries to authenticated;
grant select,insert on public.audit_events to authenticated;
grant select on public.shop_invitations to authenticated;

create policy shops_member_read on public.shops
for select to authenticated using (private.is_shop_member(id));
create policy shops_admin_update on public.shops
for update to authenticated using (private.is_shop_admin(id))
with check (private.is_shop_admin(id));

create policy memberships_member_read on public.shop_memberships
for select to authenticated using (private.is_shop_member(shop_id));

create policy devices_member_read on public.devices
for select to authenticated using (
  private.is_shop_member(shop_id) and (user_id=(select auth.uid()) or private.is_shop_admin(shop_id))
);
create policy devices_self_or_admin_insert on public.devices
for insert to authenticated with check (
  user_id=(select auth.uid()) and private.is_shop_member(shop_id)
);
create policy devices_self_or_admin_update on public.devices
for update to authenticated
using (user_id=(select auth.uid()) or private.is_shop_admin(shop_id))
with check (private.is_shop_member(shop_id) and (user_id=(select auth.uid()) or private.is_shop_admin(shop_id)));
create policy devices_self_or_admin_delete on public.devices
for delete to authenticated using (user_id=(select auth.uid()) or private.is_shop_admin(shop_id));

create policy parcels_member_read on public.parcels
for select to authenticated using (private.is_shop_member(shop_id));
create policy parcels_member_insert on public.parcels
for insert to authenticated with check (
  private.is_shop_member(shop_id) and created_by=(select auth.uid())
);
create policy parcels_member_update on public.parcels
for update to authenticated using (private.is_shop_member(shop_id))
with check (private.is_shop_member(shop_id));
create policy parcels_member_delete on public.parcels
for delete to authenticated using (private.is_shop_member(shop_id));

create policy warehouse_member_read on public.warehouse_entries
for select to authenticated using (private.is_shop_member(shop_id));
create policy warehouse_member_insert on public.warehouse_entries
for insert to authenticated with check (
  private.is_shop_member(shop_id) and updated_by=(select auth.uid())
);
create policy warehouse_member_update on public.warehouse_entries
for update to authenticated using (private.is_shop_member(shop_id))
with check (private.is_shop_member(shop_id));
create policy warehouse_member_delete on public.warehouse_entries
for delete to authenticated using (private.is_shop_member(shop_id));

create policy audit_member_read on public.audit_events
for select to authenticated using (private.is_shop_member(shop_id));
create policy audit_member_insert on public.audit_events
for insert to authenticated with check (
  private.is_shop_member(shop_id) and actor_id=(select auth.uid())
);

create policy invitations_admin_read on public.shop_invitations
for select to authenticated using (private.is_shop_admin(shop_id));

comment on table public.shops is 'TRAKUNA shop tenants; membership is the tenant boundary.';
comment on table public.shop_memberships is 'Authoritative shop roles; never derive authorization from user-editable metadata.';
comment on table public.parcels is 'Parcel records for supported carriers only; Austrian Post is intentionally excluded.';
comment on table public.audit_events is 'Metadata-only audit trail; never store tracking codes or passwords here.';
