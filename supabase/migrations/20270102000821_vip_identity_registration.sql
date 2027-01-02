-- Server-only registration throttle; no account or credential data is kept here.
CREATE SCHEMA IF NOT EXISTS vip_identity_private;
REVOKE ALL ON SCHEMA vip_identity_private FROM PUBLIC, anon, authenticated;
GRANT USAGE ON SCHEMA vip_identity_private TO service_role;

CREATE TABLE IF NOT EXISTS vip_identity_private.registration_limit (
  singleton boolean PRIMARY KEY DEFAULT true CHECK (singleton),
  day_bucket bigint NOT NULL DEFAULT -1,
  daily_count integer NOT NULL DEFAULT 0 CHECK (daily_count BETWEEN 0 AND 250),
  hour_bucket bigint NOT NULL DEFAULT -1,
  client_counts jsonb NOT NULL DEFAULT '{}'::jsonb CHECK (jsonb_typeof(client_counts) = 'object')
);
ALTER TABLE vip_identity_private.registration_limit ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON vip_identity_private.registration_limit FROM PUBLIC,anon,authenticated;
GRANT SELECT, INSERT, UPDATE ON vip_identity_private.registration_limit TO service_role;
INSERT INTO vip_identity_private.registration_limit (singleton) VALUES (true) ON CONFLICT DO NOTHING;

-- One bounded, transaction-locked row. Global daily bound remains enforceable if an
-- untrusted forwarding header is forged. Per-client hash contains no cleartext IP.
CREATE OR REPLACE FUNCTION public.vip_identity_registration_limit(p_client_hash text)
RETURNS boolean
LANGUAGE plpgsql SECURITY INVOKER
SET search_path = ''
AS $$
DECLARE
  now_seconds bigint := floor(extract(epoch FROM clock_timestamp()))::bigint;
  current_day bigint := now_seconds / 86400;
  current_hour bigint := now_seconds / 3600;
  row_state vip_identity_private.registration_limit%ROWTYPE;
  hour_count int;
BEGIN
  IF p_client_hash IS NULL OR p_client_hash !~ '^[a-f0-9]{64}$' THEN
    RETURN false;
  END IF;
  SELECT * INTO STRICT row_state FROM vip_identity_private.registration_limit WHERE singleton = true FOR UPDATE;
  IF row_state.day_bucket <> current_day THEN
    row_state.daily_count := 0;
  END IF;
  IF row_state.hour_bucket <> current_hour OR row_state.day_bucket <> current_day THEN
    row_state.client_counts := '{}'::jsonb;
  END IF;
  hour_count := coalesce((row_state.client_counts ->> p_client_hash)::int, 0);
  IF row_state.daily_count >= 250 OR hour_count >= 12 THEN
    RETURN false;
  END IF;
  UPDATE vip_identity_private.registration_limit
  SET day_bucket = current_day,
      daily_count = row_state.daily_count + 1,
      hour_bucket = current_hour,
      client_counts = jsonb_set(row_state.client_counts,ARRAY[p_client_hash],to_jsonb(hour_count + 1),true)
  WHERE singleton = true;
  RETURN true;
END;
$$;
REVOKE ALL ON FUNCTION public.vip_identity_registration_limit(text) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.vip_identity_registration_limit(text) TO service_role;
