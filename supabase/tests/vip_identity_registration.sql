-- Run only against the dedicated project's migrated schema. All changes roll back.
BEGIN;
DO $$
BEGIN
 IF has_function_privilege('anon','public.vip_identity_registration_limit(text)','EXECUTE') OR
    has_function_privilege('authenticated','public.vip_identity_registration_limit(text)','EXECUTE') OR
    NOT has_function_privilege('service_role','public.vip_identity_registration_limit(text)','EXECUTE') THEN
   RAISE EXCEPTION 'Registration RPC privileges incorrect';
 END IF;
 IF has_table_privilege('anon','vip_identity_private.registration_limit','SELECT') OR
    has_table_privilege('authenticated','vip_identity_private.registration_limit','UPDATE') THEN
   RAISE EXCEPTION 'Private limiter table is client accessible';
 END IF;
END $$;
UPDATE vip_identity_private.registration_limit
 SET day_bucket=-1, daily_count=0, hour_bucket=-1, client_counts='{}';
SET LOCAL ROLE service_role;
DO $$
DECLARE i int;
BEGIN
 IF public.vip_identity_registration_limit('invalid') THEN RAISE EXCEPTION 'invalid hash accepted'; END IF;
 FOR i IN 1..12 LOOP
   IF NOT public.vip_identity_registration_limit(repeat('a',64)) THEN RAISE EXCEPTION 'unexpected per-client denial'; END IF;
 END LOOP;
 IF public.vip_identity_registration_limit(repeat('a',64)) THEN RAISE EXCEPTION 'per-client limit failed'; END IF;
 FOR i IN 1..238 LOOP
   IF NOT public.vip_identity_registration_limit(lpad(to_hex(i),64,'0')) THEN RAISE EXCEPTION 'global limit premature'; END IF;
 END LOOP;
 IF public.vip_identity_registration_limit(repeat('b',64)) THEN RAISE EXCEPTION 'global limit failed'; END IF;
 END;
$$;
RESET ROLE;
ROLLBACK;
