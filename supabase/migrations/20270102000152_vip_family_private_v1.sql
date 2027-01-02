-- VIP Finance Family v1. Only expressly created family records are stored here.
create schema vip_family_private;
revoke all on schema vip_family_private from public, anon, authenticated;
grant usage on schema vip_family_private to authenticated;

create table vip_family_private.spaces (
 id uuid primary key default gen_random_uuid(),
 name text not null check (char_length(btrim(name)) between 1 and 80),
 currency text not null check (currency in ('RUB','USD','EUR')),
 created_at timestamptz not null default now()
);
create table vip_family_private.members (
 space_id uuid not null references vip_family_private.spaces(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete restrict,
 nickname text not null check (char_length(btrim(nickname)) between 1 and 60),
 role text not null check (role in ('owner','editor','viewer')),
 joined_at timestamptz not null default now(),
 primary key (space_id,user_id)
);
create unique index family_one_owner on vip_family_private.members(space_id) where role='owner';
create index family_members_by_user on vip_family_private.members(user_id, space_id);
create table vip_family_private.invites (
 id uuid primary key default gen_random_uuid(),
 space_id uuid not null references vip_family_private.spaces(id) on delete cascade,
 token_hash bytea unique not null,
 role text not null check (role in ('editor','viewer')),
 expires_at timestamptz not null default now()+interval '24 hours',
 consumed_at timestamptz,
 created_at timestamptz not null default now()
);
create index family_invites_space on vip_family_private.invites(space_id);
create table vip_family_private.resources (
 id uuid not null,
 space_id uuid not null references vip_family_private.spaces(id) on delete cascade,
 kind text not null check (kind in ('account','budget','goal','project')),
 name text not null check (char_length(btrim(name)) between 1 and 80),
 amount_minor bigint not null check (amount_minor between -100000000000 and 100000000000),
 archived boolean not null default false,
 version integer not null default 1,
 created_at timestamptz not null default now(),
 primary key (space_id,id),
 check (kind='account' or amount_minor > 0)
);
create table vip_family_private.entries (
 id uuid not null,
 space_id uuid not null references vip_family_private.spaces(id) on delete cascade,
 account_id uuid not null,
 budget_id uuid,
 goal_id uuid,
 project_id uuid,
 kind text not null check (kind in ('income','expense','saving')),
 amount_minor bigint not null check (amount_minor between 1 and 100000000000),
 title text not null check (char_length(btrim(title)) between 1 and 160),
 occurred_date date not null,
 created_by uuid not null,
 actor_name text not null,
 created_at timestamptz not null default now(),
 reversed_at timestamptz,
 reversed_by uuid,
 primary key (space_id,id),
 foreign key (space_id,account_id) references vip_family_private.resources(space_id,id),
 foreign key (space_id,budget_id) references vip_family_private.resources(space_id,id),
 foreign key (space_id,goal_id) references vip_family_private.resources(space_id,id),
 foreign key (space_id,project_id) references vip_family_private.resources(space_id,id),
 check ((kind='saving' and goal_id is not null and budget_id is null and project_id is null)
 or (kind='expense' and goal_id is null) or (kind='income' and goal_id is null and budget_id is null and project_id is null))
);
create index family_entries_date on vip_family_private.entries(space_id, occurred_date desc, created_at desc);
create index family_entries_account on vip_family_private.entries(space_id, account_id);
create index family_entries_budget on vip_family_private.entries(space_id, budget_id);
create index family_entries_goal on vip_family_private.entries(space_id, goal_id);
create index family_entries_project on vip_family_private.entries(space_id, project_id);

alter table vip_family_private.spaces enable row level security;
alter table vip_family_private.members enable row level security;
alter table vip_family_private.invites enable row level security;
alter table vip_family_private.resources enable row level security;
alter table vip_family_private.entries enable row level security;
revoke all on all tables in schema vip_family_private from public, anon, authenticated;

-- RPC authorization lives exclusively here; no direct access to private tables.
create function vip_family_private.dispatch(p_action text, p_payload jsonb)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
 actor uuid := auth.uid();
 space uuid;
 member_role text;
 member_name text;
 item uuid;
 account uuid;
 budget uuid;
 goal uuid;
 project uuid;
 target_user uuid;
 n text;
 k text;
 role_new text;
 cur text;
 amt bigint;
 ver int;
 day date;
 month_start date;
 code text;
 inv vip_family_private.invites%rowtype;
 existing vip_family_private.entries%rowtype;
 resource vip_family_private.resources%rowtype;
 result jsonb;
begin
 if actor is null then raise exception using errcode='42501',message='family_auth_required'; end if;
 if p_payload is null or jsonb_typeof(p_payload)<>'object' or octet_length(p_payload::text)>8192 then
  raise exception using errcode='22023',message='family_invalid_payload';
 end if;
 if p_action='list' then
  return coalesce((select jsonb_agg(jsonb_build_object('id',s.id,'name',s.name,'currency',s.currency,'role',m.role) order by s.created_at) from vip_family_private.members m join vip_family_private.spaces s on s.id=m.space_id where m.user_id=actor),'[]'::jsonb);
 elsif p_action='create' then
  n:=btrim(p_payload->>'name'); cur:=p_payload->>'currency'; member_name:=btrim(p_payload->>'nickname');
  if n is null or char_length(n) not between 1 and 80 or member_name is null or char_length(member_name) not between 1 and 60 or cur not in ('RUB','USD','EUR') or cur is null then raise exception using errcode='22023',message='family_invalid_fields'; end if;
  -- Same user cannot race the limit. The create ID is stable across a retry.
  perform pg_advisory_xact_lock(hashtextextended(actor::text,0));
  space:=(p_payload->>'space_id')::uuid;
  if space is null then raise exception using errcode='22023',message='family_invalid_id'; end if;
  if exists(select 1 from vip_family_private.members where space_id=space and user_id=actor and role='owner') then return jsonb_build_object('id',space); end if;
  if (select count(*) from vip_family_private.members where user_id=actor)>=10 then raise exception using errcode='22023',message='family_space_limit'; end if;
  insert into vip_family_private.spaces(id,name,currency) values(space,n,cur);
  insert into vip_family_private.members(space_id,user_id,nickname,role) values(space,actor,member_name,'owner');
  return jsonb_build_object('id',space);
 elsif p_action='join' then
  code:=lower(btrim(p_payload->>'code')); member_name:=btrim(p_payload->>'nickname');
  if code is null or code !~ '^[0-9a-f]{64}$' or member_name is null or char_length(member_name) not between 1 and 60 then raise exception using errcode='22023',message='family_invalid_invite'; end if;
  select * into inv from vip_family_private.invites where token_hash=sha256(convert_to(code,'UTF8'));
  if not found then raise exception using errcode='22023',message='family_invalid_invite'; end if;
  perform pg_advisory_xact_lock(hashtextextended(actor::text,0));
  perform 1 from vip_family_private.spaces where id=inv.space_id for update;
  select * into inv from vip_family_private.invites where id=inv.id for update;
  if not found or inv.expires_at<=clock_timestamp() or inv.consumed_at is not null then raise exception using errcode='22023',message='family_invalid_invite'; end if;
  if exists(select 1 from vip_family_private.members where space_id=inv.space_id and user_id=actor) then raise exception using errcode='22023',message='family_already_member'; end if;
  if (select count(*) from vip_family_private.members where space_id=inv.space_id)>=20 or (select count(*) from vip_family_private.members where user_id=actor)>=10 then raise exception using errcode='22023',message='family_member_limit'; end if;
  insert into vip_family_private.members(space_id,user_id,nickname,role) values(inv.space_id,actor,member_name,inv.role);
  update vip_family_private.invites set consumed_at=now() where id=inv.id;
  return jsonb_build_object('id',inv.space_id);
 end if;
 if p_action not in ('snapshot','invite','revoke_invite','member_role','remove_member','leave','transfer_owner','resource_save','resource_archive','entry_add','entry_reverse') then
  raise exception using errcode='22023',message='family_invalid_action';
 end if;
 space:=(p_payload->>'space_id')::uuid;
 -- Verify membership before locking to avoid unauthorized users blocking valid families.
 select role,nickname into member_role,member_name from vip_family_private.members where space_id=space and user_id=actor;
 if not found then raise exception using errcode='42501',message='family_access_denied'; end if;
 if p_action='snapshot' then
  perform 1 from vip_family_private.spaces where id=space for share;
  select role,nickname into member_role,member_name from vip_family_private.members where space_id=space and user_id=actor;
  if not found then raise exception using errcode='42501',message='family_access_denied'; end if;
  month_start:=date_trunc('month',coalesce((p_payload->>'month')::date,current_date)::timestamp)::date;
  -- Return only family objects, with exact integer totals; no personal ledger exists on this server.
  select jsonb_build_object(
   'id',s.id,'name',s.name,'currency',s.currency,'role',member_role,'actor_id',actor,'month',month_start,
   'members',coalesce((select jsonb_agg(jsonb_build_object('id',m.user_id,'nickname',m.nickname,'role',m.role) order by m.joined_at) from vip_family_private.members m where m.space_id=space),'[]'::jsonb),
   'invites',case when member_role='owner' then coalesce((select jsonb_agg(jsonb_build_object('id',i.id,'role',i.role,'expires_at',i.expires_at) order by i.created_at desc) from vip_family_private.invites i where i.space_id=space and i.expires_at>now() and i.consumed_at is null),'[]'::jsonb) else '[]'::jsonb end,
   'resources',coalesce((select jsonb_agg(jsonb_build_object('id',r.id,'kind',r.kind,'name',r.name,'amount_minor',r.amount_minor,'archived',r.archived,'version',r.version,
    'used_minor',case r.kind
     when 'account' then r.amount_minor+coalesce((select sum(case e.kind when 'income' then e.amount_minor else -e.amount_minor end) from vip_family_private.entries e where e.space_id=space and e.account_id=r.id and e.reversed_at is null),0)
     when 'budget' then coalesce((select sum(e.amount_minor) from vip_family_private.entries e where e.space_id=space and e.budget_id=r.id and e.kind='expense' and e.reversed_at is null and e.occurred_date>=month_start and e.occurred_date<month_start+interval '1 month'),0)
     when 'project' then coalesce((select sum(e.amount_minor) from vip_family_private.entries e where e.space_id=space and e.project_id=r.id and e.kind='expense' and e.reversed_at is null),0)
     when 'goal' then coalesce((select sum(e.amount_minor) from vip_family_private.entries e where e.space_id=space and e.goal_id=r.id and e.kind='saving' and e.reversed_at is null),0) end) order by r.created_at) from vip_family_private.resources r where r.space_id=space),'[]'::jsonb),
   'entries',coalesce((select jsonb_agg(to_jsonb(e) - 'space_id' - 'created_by' - 'reversed_by' order by e.occurred_date desc,e.created_at desc) from (select * from vip_family_private.entries where space_id=space and occurred_date>=month_start and occurred_date<month_start+interval '1 month' order by occurred_date desc,created_at desc limit 500) e),'[]'::jsonb),
   'entries_count',(select count(*) from vip_family_private.entries where space_id=space and occurred_date>=month_start and occurred_date<month_start+interval '1 month'),
   'income_minor',coalesce((select sum(amount_minor) from vip_family_private.entries where space_id=space and kind='income' and reversed_at is null and occurred_date>=month_start and occurred_date<month_start+interval '1 month'),0),
   'expense_minor',coalesce((select sum(amount_minor) from vip_family_private.entries where space_id=space and kind='expense' and reversed_at is null and occurred_date>=month_start and occurred_date<month_start+interval '1 month'),0),
   'saving_minor',coalesce((select sum(amount_minor) from vip_family_private.entries where space_id=space and kind='saving' and reversed_at is null and occurred_date>=month_start and occurred_date<month_start+interval '1 month'),0)
  ) into result from vip_family_private.spaces s where s.id=space;
  if result is null then raise exception using errcode='42501',message='family_access_denied'; end if;
  return result;
 end if;
 perform 1 from vip_family_private.spaces where id=space for update;
 select role,nickname into member_role,member_name from vip_family_private.members where space_id=space and user_id=actor;
 if not found then raise exception using errcode='42501',message='family_access_denied'; end if;
 if p_action='leave' then
  if member_role='owner' then raise exception using errcode='42501',message='family_owner_transfer_required'; end if;
  delete from vip_family_private.members where space_id=space and user_id=actor;
  return '{}'::jsonb;
 end if;
 if p_action in ('invite','revoke_invite','member_role','remove_member','transfer_owner') and member_role<>'owner' then raise exception using errcode='42501',message='family_owner_required'; end if;
 if p_action in ('resource_save','resource_archive','entry_add','entry_reverse') and member_role not in ('owner','editor') then raise exception using errcode='42501',message='family_read_only'; end if;
 if p_action='invite' then
  role_new:=p_payload->>'role';
  if role_new is null or role_new not in ('editor','viewer') then raise exception using errcode='22023',message='family_invalid_role'; end if;
  if (select count(*) from vip_family_private.invites where space_id=space and consumed_at is null and expires_at>now())>=10 then raise exception using errcode='22023',message='family_invite_limit'; end if;
  code:=replace(gen_random_uuid()::text||gen_random_uuid()::text,'-','');
  insert into vip_family_private.invites(space_id,token_hash,role) values(space,sha256(convert_to(code,'UTF8')),role_new) returning id into item;
  return jsonb_build_object('id',item,'code',code,'role',role_new);
 elsif p_action='revoke_invite' then
  delete from vip_family_private.invites where space_id=space and id=(p_payload->>'id')::uuid;
 elsif p_action in ('member_role','remove_member','transfer_owner') then
  target_user:=(p_payload->>'user_id')::uuid;
  if target_user is null or actor=target_user or not exists(select 1 from vip_family_private.members where space_id=space and user_id=target_user and role<>'owner') then raise exception using errcode='22023',message='family_invalid_member'; end if;
  if p_action='remove_member' then
   delete from vip_family_private.members where space_id=space and user_id=target_user;
  elsif p_action='transfer_owner' then
   update vip_family_private.members set role='editor' where space_id=space and user_id=actor;
   update vip_family_private.members set role='owner' where space_id=space and user_id=target_user;
   -- Outstanding invitation codes are invalidated on transfer.
   delete from vip_family_private.invites where space_id=space and consumed_at is null;
  else
   role_new:=p_payload->>'role';
   if role_new is null or role_new not in ('editor','viewer') then raise exception using errcode='22023',message='family_invalid_role'; end if;
   update vip_family_private.members set role=role_new where space_id=space and user_id=target_user;
  end if;
 elsif p_action='resource_save' then
  item:=(p_payload->>'id')::uuid; k:=p_payload->>'kind'; n:=btrim(p_payload->>'name'); amt:=(p_payload->>'amount_minor')::bigint; ver:=(p_payload->>'version')::int;
  if item is null or k is null or k not in ('account','budget','goal','project') or n is null or char_length(n) not between 1 and 80 or amt is null or amt not between -100000000000 and 100000000000 or (k<>'account' and amt<=0) or ver is null or ver<0 then raise exception using errcode='22023',message='family_invalid_fields'; end if;
  select * into resource from vip_family_private.resources where space_id=space and id=item;
  if ver=0 then
   if found then
    if resource.kind=k and resource.name=n and resource.amount_minor=amt then return jsonb_build_object('id',item); end if;
    raise exception using errcode='40001',message='family_conflict';
   end if;
   if (select count(*) from vip_family_private.resources where space_id=space)>=200 then raise exception using errcode='22023',message='family_resource_limit'; end if;
   insert into vip_family_private.resources(id,space_id,kind,name,amount_minor) values(item,space,k,n,amt);
  else
   if not found or resource.version<>ver or resource.kind<>k or resource.archived or (k='account' and resource.amount_minor<>amt) then raise exception using errcode='40001',message='family_conflict'; end if;
   update vip_family_private.resources set name=n,amount_minor=amt,version=version+1 where space_id=space and id=item;
  end if;
  return jsonb_build_object('id',item);
 elsif p_action='resource_archive' then
  item:=(p_payload->>'id')::uuid; ver:=(p_payload->>'version')::int;
  update vip_family_private.resources set archived=true,version=version+1 where space_id=space and id=item and version=ver and not archived;
  if not found then raise exception using errcode='40001',message='family_conflict'; end if;
 elsif p_action='entry_add' then
  item:=(p_payload->>'id')::uuid; k:=p_payload->>'kind'; n:=btrim(p_payload->>'title'); amt:=(p_payload->>'amount_minor')::bigint; day:=(p_payload->>'date')::date;
  account:=(p_payload->>'account_id')::uuid; budget:=(p_payload->>'budget_id')::uuid; goal:=(p_payload->>'goal_id')::uuid; project:=(p_payload->>'project_id')::uuid;
  if item is null or k is null or k not in ('income','expense','saving') or n is null or char_length(n) not between 1 and 160 or amt is null or amt not between 1 and 100000000000 or day is null or day<date '2000-01-01' or day>current_date+1 or account is null or not (
    (k='expense' and goal is null) or (k='income' and budget is null and project is null and goal is null) or (k='saving' and budget is null and project is null and goal is not null)
   ) then raise exception using errcode='22023',message='family_invalid_fields'; end if;
  select * into existing from vip_family_private.entries where space_id=space and id=item;
  if found then
   if existing.created_by=actor and existing.kind=k and existing.amount_minor=amt and existing.title=n and existing.occurred_date=day and existing.account_id=account and existing.budget_id is not distinct from budget and existing.goal_id is not distinct from goal and existing.project_id is not distinct from project then return jsonb_build_object('id',item); end if;
   raise exception using errcode='40001',message='family_conflict';
  end if;
  if not exists(select 1 from vip_family_private.resources where space_id=space and id=account and kind='account' and not archived)
   or (budget is not null and not exists(select 1 from vip_family_private.resources where space_id=space and id=budget and kind='budget' and not archived))
   or (goal is not null and not exists(select 1 from vip_family_private.resources where space_id=space and id=goal and kind='goal' and not archived))
   or (project is not null and not exists(select 1 from vip_family_private.resources where space_id=space and id=project and kind='project' and not archived)) then raise exception using errcode='22023',message='family_invalid_resource'; end if;
  if (select count(*) from vip_family_private.entries where space_id=space)>=50000 then raise exception using errcode='22023',message='family_entry_limit'; end if;
  insert into vip_family_private.entries(id,space_id,account_id,budget_id,goal_id,project_id,kind,amount_minor,title,occurred_date,created_by,actor_name) values(item,space,account,budget,goal,project,k,amt,n,day,actor,member_name);
  return jsonb_build_object('id',item);
 elsif p_action='entry_reverse' then
  item:=(p_payload->>'id')::uuid;
  select * into existing from vip_family_private.entries where space_id=space and id=item;
  if not found or (member_role<>'owner' and existing.created_by<>actor) then raise exception using errcode='42501',message='family_access_denied'; end if;
  update vip_family_private.entries set reversed_at=now(),reversed_by=actor where space_id=space and id=item and reversed_at is null;
 end if;
 return '{}'::jsonb;
end;
$$;
revoke all on function vip_family_private.dispatch(text,jsonb) from public,anon,authenticated;
grant execute on function vip_family_private.dispatch(text,jsonb) to authenticated;
create function public.vip_family(p_action text,p_payload jsonb)
returns jsonb language sql security invoker set search_path = '' as $$
 select vip_family_private.dispatch(p_action,p_payload)
$$;
revoke all on function public.vip_family(text,jsonb) from public,anon,authenticated;
grant execute on function public.vip_family(text,jsonb) to authenticated;
