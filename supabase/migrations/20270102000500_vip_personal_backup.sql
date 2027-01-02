-- One encrypted personal backup per VIP identity. Never stores plaintext or family data.
create schema vip_personal_private;
revoke all on schema vip_personal_private from public, anon, authenticated;
grant usage on schema vip_personal_private to authenticated;

create table vip_personal_private.backups (
    user_id uuid primary key references auth.users(id) on delete cascade,
    revision bigint not null check (revision between 1 and 9007199254740991),
    envelope jsonb,
    updated_at timestamptz not null default now(),
    check (envelope is null or (jsonb_typeof(envelope) = 'object' and octet_length(envelope::text) <= 2797000))
);
alter table vip_personal_private.backups enable row level security;
revoke all on table vip_personal_private.backups from public, anon, authenticated;
grant select,insert,update on table vip_personal_private.backups to authenticated;
create policy vip_backup_read on vip_personal_private.backups for select to authenticated
using ((select auth.uid()) = user_id);
create policy vip_backup_insert on vip_personal_private.backups for insert to authenticated
with check ((select auth.uid()) = user_id);
create policy vip_backup_update on vip_personal_private.backups for update to authenticated
using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

create function public.vip_personal_backup(p_action text, p_payload jsonb default '{}'::jsonb)
returns jsonb language plpgsql security invoker set search_path = '' as $$
declare
    actor uuid := auth.uid();
    expected bigint;
    incoming jsonb;
    record_now vip_personal_private.backups%rowtype;
    answer jsonb;
begin
    if actor is null then raise exception using errcode='42501',message='backup_auth_required'; end if;
    if p_payload is null or jsonb_typeof(p_payload)<>'object' or octet_length(p_payload::text)>2797300 then raise exception using errcode='22023',message='backup_invalid_payload'; end if;
    if p_action in ('status','get') then
        if p_payload <> '{}'::jsonb then raise exception using errcode='22023',message='backup_invalid_payload'; end if;
        select * into record_now from vip_personal_private.backups where user_id=actor;
    elsif p_action in ('put','delete') then
        if not (p_payload ? 'expected_revision') or jsonb_typeof(p_payload->'expected_revision')<>'number' or (p_payload->>'expected_revision') !~ '^[0-9]{1,16}$' then
            raise exception using errcode='22023',message='backup_invalid_revision';
        end if;
        expected := (p_payload->>'expected_revision')::bigint;
        if expected>9007199254740990 then raise exception using errcode='22023',message='backup_invalid_revision'; end if;
        if p_action='put' then
            if (p_payload-'expected_revision'-'envelope') <> '{}'::jsonb then raise exception using errcode='22023',message='backup_invalid_payload'; end if;
            incoming := p_payload->'envelope';
            if incoming is null or jsonb_typeof(incoming)<>'object'
                or (incoming - 'format' - 'version' - 'cipher' - 'iterations' - 'salt' - 'iv' - 'data') <> '{}'::jsonb
                or incoming->>'format' is distinct from 'VIP Finance cloud backup'
                or incoming->'version' is distinct from '1'::jsonb
                or incoming->>'cipher' is distinct from 'AES-256-GCM'
                or incoming->'iterations' is distinct from '600000'::jsonb
                or jsonb_typeof(incoming->'salt') is distinct from 'string'
                or jsonb_typeof(incoming->'iv') is distinct from 'string'
                or jsonb_typeof(incoming->'data') is distinct from 'string'
                or octet_length(incoming::text)>2797000
                or (incoming->>'salt') !~ '^[A-Za-z0-9+/]{22}==$'
                or (incoming->>'iv') !~ '^[A-Za-z0-9+/]{16}$'
                or length(incoming->>'data') not between 24 and 2796224
                or length(incoming->>'data') % 4 <> 0
                or (incoming->>'data') !~ '^[A-Za-z0-9+/]+={0,2}$'
                then raise exception using errcode='22023',message='backup_invalid_envelope'; end if;
            if octet_length(decode(incoming->>'data','base64'))>2097168 or octet_length(decode(incoming->>'data','base64'))<17 then
                raise exception using errcode='22023',message='backup_invalid_envelope'; end if;
        else
            if (p_payload-'expected_revision') <> '{}'::jsonb then raise exception using errcode='22023',message='backup_invalid_payload'; end if;
            incoming := null;
        end if;

        -- The primary key + compare-and-swap prevent concurrent phones from silently
        -- replacing/deleting a newly uploaded backup. A delete keeps a revision tombstone.
        if expected=0 then
            insert into vip_personal_private.backups(user_id,revision,envelope)
                values(actor,1,incoming) on conflict(user_id) do nothing returning * into record_now;
        else
            update vip_personal_private.backups set revision=revision+1,envelope=incoming,updated_at=clock_timestamp()
                where user_id=actor and revision=expected returning * into record_now;
        end if;
        if not found then raise exception using errcode='40001',message='backup_conflict'; end if;
    else
        raise exception using errcode='22023',message='backup_invalid_action';
    end if;
    answer := jsonb_build_object('revision',coalesce(record_now.revision,0),
        'available',record_now.envelope is not null,
        'updated_at',record_now.updated_at);
    if p_action='get' then answer:=answer||jsonb_build_object('envelope',record_now.envelope); end if;
    return answer;
end;
$$;
revoke all on function public.vip_personal_backup(text,jsonb) from public,anon,authenticated;
grant execute on function public.vip_personal_backup(text,jsonb) to authenticated;
