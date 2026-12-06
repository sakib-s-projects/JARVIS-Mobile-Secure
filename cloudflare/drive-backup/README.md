# JARVIS Google Drive Backup Worker (staging source)

This is an isolated, **not deployed** staging implementation. It does not change the existing AI Worker, Relay Worker, Production, or Main branch.

## Design
- Google identity is verified using the configured Web OAuth Client ID.
- The user explicitly starts a separate Google OAuth consent flow for `drive.file`.
- OAuth state is one-time, hashed in D1, and expires after 10 minutes.
- Refresh tokens are encrypted at rest using a dedicated 32-byte AES-GCM key. Never reuse the JARVIS provider/session/admin encryption keys.
- Android must encrypt the backup envelope locally before PUT. The Worker rejects plaintext or unrecognized backup envelopes.
- The encrypted envelope is staged in R2. The Cloudflare Cron runs at `0 20 * * *` UTC = 02:00 Bangladesh time and uploads the latest synced envelope to the user's Google Drive.
- GET returns the encrypted envelope; Android must decrypt it and show a restore preview before any restore. This Worker never performs an Android restore.
- Phone need not be online at 02:00 if its latest encrypted backup has already synced to R2. Offline unsynced changes are not included.

## Required staging bindings/secrets
D1 binding `DB`, R2 binding `BACKUPS`, and secrets `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `TOKEN_ENCRYPTION_KEY`. The latter must be a unique 32-byte base64url key. Configure `GOOGLE_REDIRECT_URI` to exactly match the Google OAuth client redirect URI.

## Important integration gap
This backend requires an Android-side envelope producer using authenticated Google ID tokens and client-side AES-GCM encryption, plus a UI for OAuth consent, sync status, and restore preview/confirmation. Those Android changes are not yet implemented. Existing local JSON backup is not encrypted and must not be uploaded as-is.

## Deployment
Not deployed. Provisioning D1/R2, adding secrets, OAuth redirect URI changes, and deploying even staging require separate approval. No resources or secrets are changed by this source commit.
