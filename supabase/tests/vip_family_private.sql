begin;
-- Fake isolated QA actors only. All data rolls back, even on a failed assertion.
insert into auth.users(id,email,aud,role,created_at,updated_at)
values ('10000000-0000-4000-8000-000000000001','qa-family-owner@invalid.example','authenticated','authenticated',now(),now()),
('10000000-0000-4000-8000-000000000002','qa-family-editor@invalid.example','authenticated','authenticated',now(),now()),
('10000000-0000-4000-8000-000000000003','qa-family-viewer@invalid.example','authenticated','authenticated',now(),now()),
('10000000-0000-4000-8000-000000000004','qa-family-other@invalid.example','authenticated','authenticated',now(),now());
set local role authenticated;
do $$
declare
 owner uuid:='10000000-0000-4000-8000-000000000001'; editor uuid:='10000000-0000-4000-8000-000000000002'; viewer uuid:='10000000-0000-4000-8000-000000000003'; outsider uuid:='10000000-0000-4000-8000-000000000004';
 f uuid:='20000000-0000-4000-8000-000000000001'; f2 uuid:='20000000-0000-4000-8000-000000000002';
 a uuid:='30000000-0000-4000-8000-000000000001'; b uuid:='30000000-0000-4000-8000-000000000002'; g uuid:='30000000-0000-4000-8000-000000000003'; p uuid:='30000000-0000-4000-8000-000000000004'; a2 uuid:='30000000-0000-4000-8000-000000000005';
 e uuid:='40000000-0000-4000-8000-000000000001'; s uuid:='40000000-0000-4000-8000-000000000002';
 token text; token2 text; snap jsonb; rec jsonb; payload jsonb;
begin
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.vip_family('create',jsonb_build_object('space_id',f,'name','QA Family','currency','RUB','nickname','Owner'));
 perform public.vip_family('resource_save',jsonb_build_object('space_id',f,'id',a,'kind','account','name','Shared','amount_minor',1000000,'version',0));
 perform public.vip_family('resource_save',jsonb_build_object('space_id',f,'id',b,'kind','budget','name','Groceries','amount_minor',500000,'version',0));
 perform public.vip_family('resource_save',jsonb_build_object('space_id',f,'id',g,'kind','goal','name','Trip','amount_minor',200000,'version',0));
 perform public.vip_family('resource_save',jsonb_build_object('space_id',f,'id',p,'kind','project','name','Wedding','amount_minor',800000,'version',0));
 token:=public.vip_family('invite',jsonb_build_object('space_id',f,'role','editor'))->>'code';
 token2:=public.vip_family('invite',jsonb_build_object('space_id',f,'role','viewer'))->>'code';
 perform set_config('request.jwt.claim.sub',editor::text,true);
 perform public.vip_family('join',jsonb_build_object('code',token,'nickname','Editor'));
 payload:=jsonb_build_object('space_id',f,'id',e,'kind','expense','title','Groceries','amount_minor',300000,'date',current_date,'account_id',a,'budget_id',b,'project_id',p);
 perform public.vip_family('entry_add',payload);
 perform public.vip_family('entry_add',payload); -- network retry exactly once
 perform public.vip_family('entry_add',jsonb_build_object('space_id',f,'id',s,'kind','saving','title','Trip saving','amount_minor',100000,'date',current_date,'account_id',a,'goal_id',g));
 snap:=public.vip_family('snapshot',jsonb_build_object('space_id',f));
 if (snap->>'expense_minor')::bigint<>300000 or (snap->>'saving_minor')::bigint<>100000 or (snap->>'entries_count')::int<>2 then raise exception 'incorrect ledger %',snap; end if;
 select value into rec from jsonb_array_elements(snap->'resources') where value->>'id'=a::text;
 if (rec->>'used_minor')::bigint<>600000 then raise exception 'incorrect account %',rec; end if;
 select value into rec from jsonb_array_elements(snap->'resources') where value->>'id'=b::text;
 if (rec->>'used_minor')::bigint<>300000 then raise exception 'incorrect budget %',rec; end if;
 select value into rec from jsonb_array_elements(snap->'resources') where value->>'id'=g::text;
 if (rec->>'used_minor')::bigint<>100000 then raise exception 'incorrect goal %',rec; end if;
 select value into rec from jsonb_array_elements(snap->'resources') where value->>'id'=p::text;
 if (rec->>'used_minor')::bigint<>300000 then raise exception 'incorrect project %',rec; end if;
 begin
  perform public.vip_family('invite',jsonb_build_object('space_id',f,'role','editor')); raise exception 'editor invited';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',viewer::text,true);
 perform public.vip_family('join',jsonb_build_object('code',token2,'nickname','Viewer'));
 snap:=public.vip_family('snapshot',jsonb_build_object('space_id',f));
 if snap->>'role'<>'viewer' or jsonb_array_length(snap->'invites')<>0 then raise exception 'viewer role incorrect'; end if;
 begin
  perform public.vip_family('entry_add',payload); raise exception 'viewer wrote';
 exception when insufficient_privilege then null; end;
 begin
  perform public.vip_family('resource_archive',jsonb_build_object('space_id',f,'id',a,'version',1)); raise exception 'viewer archived';
 exception when insufficient_privilege then null; end;
 begin
  perform 1 from vip_family_private.entries; raise exception 'direct table read allowed';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',outsider::text,true);
 if public.vip_family('list','{}'::jsonb)<>'[]'::jsonb then raise exception 'outsider found families'; end if;
 begin
  perform public.vip_family('snapshot',jsonb_build_object('space_id',f)); raise exception 'outsider read';
 exception when insufficient_privilege then null; end;
 begin
  perform public.vip_family('join',jsonb_build_object('code',token,'nickname','Outsider')); raise exception 'consumed invite reused';
 exception when invalid_parameter_value then null; end;
 perform public.vip_family('create',jsonb_build_object('space_id',f2,'name','Other','currency','RUB','nickname','Other','space_type','business'));
 if public.vip_family('snapshot',jsonb_build_object('space_id',f2))->>'space_type'<>'business' then raise exception 'business type wrong'; end if; perform public.vip_family('resource_save',jsonb_build_object('space_id',f2,'id',a2,'kind','account','name','Other account','amount_minor',200000,'version',0));
 perform set_config('request.jwt.claim.sub',editor::text,true);
 begin
  perform public.vip_family('entry_add',payload||jsonb_build_object('id',gen_random_uuid(),'account_id',a2)); raise exception 'cross-family linked';
 exception when invalid_parameter_value then null; end;
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.vip_family('member_role',jsonb_build_object('space_id',f,'user_id',editor,'role','viewer'));
 perform set_config('request.jwt.claim.sub',editor::text,true);
 begin
  perform public.vip_family('entry_reverse',jsonb_build_object('space_id',f,'id',e)); raise exception 'downgraded editor reversed';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.vip_family('entry_reverse',jsonb_build_object('space_id',f,'id',e));
 snap:=public.vip_family('snapshot',jsonb_build_object('space_id',f));
 if (snap->>'expense_minor')::bigint<>0 then raise exception 'reversal failed'; end if;
 perform public.vip_family('remove_member',jsonb_build_object('space_id',f,'user_id',viewer));
 perform set_config('request.jwt.claim.sub',viewer::text,true);
 begin
  perform public.vip_family('snapshot',jsonb_build_object('space_id',f)); raise exception 'revoked member read';
 exception when insufficient_privilege then null; end;
 perform set_config('request.jwt.claim.sub',owner::text,true);
 perform public.vip_family('transfer_owner',jsonb_build_object('space_id',f,'user_id',editor));
 perform set_config('request.jwt.claim.sub',editor::text,true);
 if public.vip_family('snapshot',jsonb_build_object('space_id',f))->>'role'<>'owner' then raise exception 'ownership transfer failed'; end if;
end $$;
reset role;
select 'family security/account/budget/goal/project/idempotency/revocation tests passed' as result;
rollback;
