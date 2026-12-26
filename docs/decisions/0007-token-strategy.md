# ADR 0007: Token strategy
Status: accepted
Access tokens: RS256 JWTs, 15 minutes, claims sub/roles/iss/exp/jti. Several keys may be configured; the active kid signs, all keys verify (rotation: add key, switch active kid, remove the old key after one access-token TTL).
Refresh tokens: 256-bit random, stored only as SHA-256 hashes, rotated on every use, grouped in a family per login session. Presenting an already-used token revokes the whole family (theft detection).
Trade-off: role changes and suspensions affect access tokens only after they expire (max 15 minutes); refresh always re-reads the user, so suspension takes effect at the next refresh and revokes all refresh tokens immediately.
