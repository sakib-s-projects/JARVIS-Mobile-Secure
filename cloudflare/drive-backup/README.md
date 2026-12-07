# JARVIS Google Drive Backup Worker (staging source)

This isolated Worker is intended for staging only. It does not change the existing AI Worker, Relay Worker, Production, Main branch, or Integration branch.

## Storage design (no R2)
- Encrypted backup envelopes are uploaded directly from the Worker to the user's Google Drive during the authenticated PUT request.
- The Worker does not persist backup file contents in Cloudflare storage. It only keeps Google OAuth/session metadata in D1.
- D1 stores Google subject/email, an AES-GCM-encrypted Google refresh token, one-time hashed OAuth state plus encrypted PKCE verifier, hashed JARVIS sessions, and timestamps.
- Google Drive file access uses the narrow `drive.file` scope and an appProperties marker. The backup file is named `jarvis-backup.enc`.
- GET downloads the encrypted envelope directly from Google Drive. Android decrypts it and shows a restore preview before any restore.
- The client encrypts backups locally (AES-256-GCM, PBKDF2-HMAC-SHA256, 310000 iterations). The Worker rejects plaintext or malformed envelopes and caps transfer size at 25 MiB.
- No R2 bucket, R2 binding, R2 subscription, Cron Trigger, or intermediate cloud file copy is required.
- Google Drive quota and Google's current API policies still apply. This implementation does not guarantee unlimited or zero-cost Google account storage; it uses the user's own Drive quota.

## Security
- Google ID tokens are checked for audience, issuer, verified email, subject, issued-at, and expiry.
- Opaque JARVIS session tokens are SHA-256 checked in D1 and are never sent to Google's tokeninfo endpoint.
- OAuth uses PKCE S256, one-time hashed state with 10-minute expiry, and server-side authorization-code exchange. After initial Google sign-in, the app starts Drive consent with its Keystore-protected JARVIS session. The Worker resolves the already verified Google subject/email and sends the email as `login_hint`, so the Drive consent page stays on the same account without a second sign-in or account picker. Google still requires explicit approval of the narrow Drive scope.
- Refresh tokens and PKCE verifiers are encrypted at rest using a dedicated 32-byte AES-GCM key. Never reuse JARVIS provider/session/admin keys.
- Disconnect revokes the Google refresh-token grant, clears the stored encrypted refresh token, and invalidates all JARVIS Drive sessions. The existing encrypted backup in Drive is intentionally retained.
- Android uses HTTPS-only transport with redirects disabled, Android Keystore-protected Google identity and session storage, and explicit restore confirmation. The ID token itself is never persisted; the same-account Drive consent uses the revocable JARVIS session.

## Required staging bindings/secrets
D1 binding `DB`; plain-text variables `GOOGLE_CLIENT_ID` and `GOOGLE_REDIRECT_URI`; secrets `GOOGLE_CLIENT_SECRET` and `TOKEN_ENCRYPTION_KEY`. The encryption key must be a unique 32-byte base64url value. Configure `GOOGLE_REDIRECT_URI` to exactly match the Google OAuth Web Client's authorized redirect URI.

## Google OAuth client types
- The **Web application OAuth Client ID** is the server client ID passed to Android Credential Manager as `serverClientId`, and is also configured on the Cloudflare Worker for ID-token audience validation and authorization-code exchange.
- The separate **Android OAuth Client ID** is registered against the Android package name (`com.orbit.assistant`) and the SHA-1 signing-certificate fingerprint(s). It is not substituted for the Web Client ID in `GoogleDriveIdentityAuth`.
- The app's package ID is confirmed in `app/build.gradle`. Before real-device sign-in, verify the Android OAuth client in Google Cloud has the SHA-1 fingerprint for the exact APK signing certificate being installed (debug, GitHub release, or Play signing certificates can differ). Do not delete either OAuth client.

## Android behavior
- WorkManager creates an encrypted full snapshot and uploads it directly to Google Drive through the Worker. It requires network connectivity and explicit user opt-in for automatic backup.
- Automatic backup remains opt-in and runs every 24 hours while the phone is online; it does not depend on a Cloudflare cron.
- If the phone is offline, the pending WorkManager job retries when connectivity returns. There is no cloud-side copy of unsynced phone changes.
- Local JSON export/import remains available and unchanged; local JSON files are not encrypted and must not be uploaded as-is.

## Deployment
Staging only. D1 has been provisioned separately; Worker deployment and secrets require staging configuration. No production resources or Main branch files are changed by this source.
