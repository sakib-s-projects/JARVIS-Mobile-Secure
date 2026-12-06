# JARVIS Google Drive Backup Worker (staging source)

This is an isolated, **not deployed** staging implementation. It does not change the existing AI Worker, Relay Worker, Production, or Main branch.

## Design
- Google identity is verified using the configured Web OAuth Client ID. After explicit sign-in, the Worker can issue a random 256-bit JARVIS session token; only its SHA-256 hash is stored in D1, it expires after 30 days, and it can be renewed or revoked.
- Android keeps that session token encrypted with an Android Keystore AES-GCM key. The short-lived Google ID token is used only for initial identity verification and is not persisted.
- The user explicitly starts a separate Google OAuth consent flow for `drive.file`.
- OAuth uses PKCE S256. State is one-time, hashed in D1, expires after 10 minutes, and its verifier is encrypted at rest with the dedicated 32-byte AES-GCM key.
- Refresh tokens are encrypted at rest using that dedicated 32-byte AES-GCM key. Never reuse the JARVIS provider/session/admin encryption keys.
- Opaque 43-character JARVIS session tokens are SHA-256 checked directly against D1 and are never sent to Google's tokeninfo endpoint.
- Disconnect explicitly revokes the Google refresh-token grant and invalidates every JARVIS Drive session. It removes the pending encrypted R2 object; if R2 is temporarily unavailable, a durable D1 cleanup marker causes the daily cron to retry. The existing backup file in Google Drive is intentionally retained.
- Android must encrypt the backup envelope locally before PUT. The Worker rejects plaintext or unrecognized backup envelopes. The encrypted envelope is capped at 25 MiB; the Android client rejects plaintext snapshots larger than 18 MiB before running PBKDF2/encryption. Local file export retains its existing larger limit.
- The encrypted envelope is staged in R2. The Cloudflare Cron runs at `0 20 * * *` UTC = 02:00 Bangladesh time and uploads the latest synced envelope to the user's Google Drive.
- GET returns the encrypted envelope; Android must decrypt it and show a restore preview before any restore. This Worker never performs an Android restore.
- Android WorkManager runs one initial upload and then an opt-in 24-hour periodic encrypted snapshot. It requires network connectivity and a battery that is not low; transient failures use exponential retry. The user must explicitly allow JARVIS to retain the passphrase encrypted with Android Keystore. This is disabled by default and can be turned off independently.
- Phone need not be online at 02:00 if its latest encrypted backup has already synced to R2. Offline unsynced changes are not included.

## Required staging bindings/secrets
D1 binding `DB`, R2 binding `BACKUPS`, and secrets `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `TOKEN_ENCRYPTION_KEY`. The latter must be a unique 32-byte base64url key. Configure `GOOGLE_REDIRECT_URI` to exactly match the Google OAuth client redirect URI.

## Android integration status
- Implemented in the feature branch: Google Credential Manager ID-token request, HTTPS-only Worker transport with redirects disabled, hashed/revocable 30-day session exchange, Android Keystore-protected session storage, client-side encrypted full snapshot generation, and decrypt/validate restore preparation.
- Settings now has explicit Connect Google Drive, Finish Drive setup, encrypted Backup and restore-preview controls, opt-in daily automatic backup, automatic-backup disable, and Drive disconnect controls. Restore still uses the existing confirmation step before any local data changes.
- WorkManager creates a fresh encrypted full snapshot on the phone and syncs it to R2; the Worker cron copies the latest synced envelope to Drive at 02:00 Bangladesh time. The phone must have synced since its last changes for those changes to be included.
- Drive disconnect revokes the Google grant and invalidates all JARVIS Drive sessions; it keeps the existing encrypted Drive file. Turning off automatic backup deletes only the locally stored encrypted passphrase and scheduled work, without disconnecting Drive.
- Existing local JSON export/import remains available and unchanged; local JSON files are not encrypted and must not be uploaded as-is.

## Deployment
Not deployed. Provisioning D1/R2, adding secrets, OAuth redirect URI changes, and deploying even staging require separate approval. No resources or secrets are changed by this source commit.
