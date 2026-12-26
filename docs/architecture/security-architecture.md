# Security architecture (Phase 2 state)

- **Authentication:** email-or-phone + password (Argon2id). Phone numbers are stored as E.164; Iranian mobile numbers are normalized, other countries are accepted in international format.
- **Sessions:** short-lived JWT access tokens + rotating, hashed refresh tokens (ADR 0007). Users can list and revoke their own sessions.
- **Authorization:** URL rules (admin area), roles in the token, and object-level checks in services. Strangers get 404, not 403, for other sellers' organizations.
- **Abuse controls:** Redis fixed-window rate limits on login (per identifier and per IP), registration, and OTP/reset requests. One-time codes: 6 digits, 10 minutes, 5 attempts, single use, stored hashed.
- **Anti-enumeration:** identical error for unknown user / wrong password (with a dummy hash comparison); password-reset requests always return 202. Registration reveals duplicates (unavoidable).
- **Audit:** security-relevant events are written to `audit_log` in their own transaction so rejected operations are still recorded.
- **Admin safeguards:** admins cannot modify themselves; only SUPER_ADMIN can change ADMIN/SUPER_ADMIN accounts or roles.
- **Secrets:** JWT keys come from environment variables; startup fails without them outside local/test. Ephemeral keys exist only in local/test profiles.

## Required environment (staging / production)
`JWT_ACTIVE_KID`, `MAHRA_SECURITY_JWT_KEYS_0_KID`, `MAHRA_SECURITY_JWT_KEYS_0_PRIVATE_KEY` (PKCS8 PEM), `MAHRA_SECURITY_JWT_KEYS_0_PUBLIC_KEY` (X.509 PEM); optional `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD` to create the first SUPER_ADMIN (remove after first login).
Generate a key pair: `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem && openssl rsa -in private.pem -pubout -out public.pem` (private.pem is already PKCS8 with this command).

## Known gaps
Real SMS/email providers (deployed profiles fail loudly instead of faking delivery); seller business documents and subscriptions; email-change/phone-change flows; account deletion and data export.
