# VIP Finance opaque account registration

This standalone service allows a household/business participant to register and later sign in on another device using a generated account ID and password without a real email address or third-party SMTP. The Android app must not submit personal ledger data here.

## Contract
- POST `/functions/v1/vip-register` with `apikey: <project publishable key>`, `Content-Type: application/json`, and body `{"password":"…","registrationToken":"<random UUID v4>"}`. Keep the same registration token while retrying the same password if the response is lost.
- 201 JSON `{"accountId":"<32 lowercase hexadecimal characters>"}`. Show the entire ID to the user (optional grouping); preserve it for login. No Auth tokens, provider errors, or service credentials are returned.
- Password: ≥12 Unicode code points, ≤72 UTF-8 bytes, not whitespace-only, no ASCII controls. Do not silently trim or alter the password.
- Login uses Supabase's normal `POST /auth/v1/token?grant_type=password` with `apikey` and body `{"email":"<accountId>@vip-finance.invalid","password":"…"}`. The user-visible identity is the account ID, never the artificial alias.
- Response statuses: 400 invalid request, 401 wrong/missing public API key, 429 throttled (retry later), 503 unavailable. All errors are generic by design.
- There is no email recovery: store the ID and password offline or in a password manager; losing either can make account data inaccessible. This is separate from any device-encrypted backup and encryption passphrase.

## Deployment and security
1. Apply `supabase/migrations/20270102000400_vip_identity_registration.sql` to the isolated VIP Finance project. The migration creates a private, bounded throttle row protected by RLS; only service_role has access to the RPC. It allows up to 12 attempts per client bucket/hour and 250 total/day. The forwarded IP bucket is a keyed digest and not treated as verified identity. The independent total cap also bounds spoofed buckets. UTC fixed-window limits can reset at boundary; monitor quotas on a free project.
2. Deploy function `vip-register` with files `index.ts` and `handler.ts`, `verify_jwt=false` (registration is before Auth; the handler explicitly validates the project's publishable API key). That public key is not a trusted user identity. Other endpoints still require normal authenticated session/role checks.
3. Supabase supplies project URL, public keys and the server-only admin key in Edge Runtime environment. Do not copy the admin key into Android, GitHub actions, log output, or any response. Admin Auth is only used to create the pseudonymous, confirmed account. Duplicate registration verifies the original password using Auth and best-effort revokes temporary proof sessions. Retry ID generation uses HMAC scoped to registration, so service-key rotation can invalidate only an unfinished retry, not an already-issued ID.
4. Supabase Auth manages password hashes and sessions. User metadata is not used to authorize family/business membership, access, or backups. Do not enable public access to private family/backup tables.
5. The account ID is a login identifier, not a second factor. A high-entropy password is recommended. There is intentionally no password reset via the synthetic address.

## Tests
Run `node --test supabase/functions/vip-register/handler_test.ts` with Node ≥22 for platform-neutral request/validation/idempotency/quota tests. Run `supabase/tests/vip_identity_registration.sql` on an isolated project with PostgreSQL admin. The SQL test uses a transaction and rolls back all rate-counter changes.
