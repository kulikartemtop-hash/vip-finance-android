begin;
insert into auth.users(id,email,aud,role,created_at,updated_at) values
('71000000-0000-4000-8000-000000000001','backup-test-one@invalid.example','authenticated','authenticated',now(),now()),
('71000000-0000-4000-8000-000000000002','backup-test-two@invalid.example','authenticated','authenticated',now(),now());
set local role authenticated;
do $$
declare
    a uuid:='71000000-0000-4000-8000-000000000001';
    b uuid:='71000000-0000-4000-8000-000000000002';
    r jsonb;
    env jsonb:='{"format":"VIP Finance cloud backup","version":1,"cipher":"AES-256-GCM","iterations":600000,"salt":"AAAAAAAAAAAAAAAAAAAAAA==","iv":"AAAAAAAAAAAAAAAA","data":"AAAAAAAAAAAAAAAAAAAAAAA="}'::jsonb;
begin
    perform set_config('request.jwt.claim.sub',a::text,true);
    r:=public.vip_personal_backup('status');
    if r->>'revision'<>'0' or r->>'available'<>'false' then raise exception 'not empty %',r; end if;
    r:=public.vip_personal_backup('put',jsonb_build_object('expected_revision',0,'envelope',env));
    if r->>'revision'<>'1' or r->>'available'<>'true' or r ? 'envelope' then raise exception 'put response %',r; end if;
    r:=public.vip_personal_backup('get');
    if r->'envelope'<>env then raise exception 'read mismatch'; end if;
    begin
        perform public.vip_personal_backup('put',jsonb_build_object('expected_revision',0,'envelope',env));
        raise exception 'stale overwrite';
    exception when serialization_failure then null; end;
    begin
        perform public.vip_personal_backup('put',jsonb_build_object('expected_revision',1,'envelope',env||'{"plaintext":"test"}'::jsonb));
        raise exception 'accepted plaintext';
    exception when invalid_parameter_value then null; end;
    perform set_config('request.jwt.claim.sub',b::text,true);
    r:=public.vip_personal_backup('get');
    if r->>'revision'<>'0' or r->>'available'<>'false' or r->'envelope'<>'null'::jsonb then raise exception 'other user read %',r; end if;
    if exists(select 1 from vip_personal_private.backups where user_id=a) then raise exception 'RLS read leak'; end if;
    begin
        perform public.vip_personal_backup('get',jsonb_build_object('user_id',a));
        raise exception 'account override';
    exception when invalid_parameter_value then null; end;
    begin
        insert into vip_personal_private.backups(user_id,revision,envelope) values(a,2,env);
        raise exception 'RLS insert leak';
    exception when insufficient_privilege then null; end;
    update vip_personal_private.backups set envelope=null where user_id=a;
    if found then raise exception 'RLS update leak'; end if;
    perform public.vip_personal_backup('put',jsonb_build_object('expected_revision',0,'envelope',env));
    perform set_config('request.jwt.claim.sub',a::text,true);
    r:=public.vip_personal_backup('delete',jsonb_build_object('expected_revision',1));
    if r->>'revision'<>'2' or r->>'available'<>'false' then raise exception 'delete response %',r; end if;
    begin
        perform public.vip_personal_backup('put',jsonb_build_object('expected_revision',1,'envelope',env));
        raise exception 'stale resurrection';
    exception when serialization_failure then null; end;
    r:=public.vip_personal_backup('put',jsonb_build_object('expected_revision',2,'envelope',env));
    if r->>'revision'<>'3' then raise exception 'reupload revision'; end if;
    perform set_config('request.jwt.claim.sub',b::text,true);
    r:=public.vip_personal_backup('get');
    if r->>'revision'<>'1' or r->'envelope'<>env then raise exception 'B altered'; end if;
end $$;
reset role;
set local role anon;
do $$ begin
  begin
    perform public.vip_personal_backup('get');
    raise exception 'anon read';
  exception when insufficient_privilege then null; end;
end $$;
reset role;
select 'personal backup CAS/RLS/anonymous/invalid-payload isolation passed' as result;
rollback;
