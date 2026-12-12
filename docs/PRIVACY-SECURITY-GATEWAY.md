# JARVIS Privacy & Security Gateway

Status date: 2026-12-12  
Branch: `feature/jarvis-local-agent-2026-12-08`

## Security objective

Keep Android-local data local by default. Cloud AI receives the user's prompt and conversation history needed to answer, but optional phone context must not cross the device boundary implicitly.

## Implemented in this branch

- Added `PrivacySecurityGateway` at the provider boundary in `AssistantClient`.
- Local/offline providers bypass the cloud gateway and continue to use Android-local routing.
- For cloud providers, notification context, memory context, task records and kept-context blocks are removed by default.
- Screen text and image attachments cross the cloud boundary only when the turn is marked as an explicit user attachment; screen text also requires the existing Screen Context setting to be enabled.
- Ordinary user prompt and conversation history remain available to the selected cloud provider; this is required for normal cloud chat and should be treated as data shared with that provider.
- Relay requests now target the adapter's documented `/v1/assistant` route.
- Relay use now requires a configured bearer token of at least 32 characters. The adapter independently validates its secret before forwarding.
- The existing staging adapter uses a private Cloudflare Service Binding to `jarvis-ai-connection-staging`; screenshots remain opt-in and the documented staging configuration keeps vision disabled by default.

## Data-flow rules

| Data | Default handling |
|---|---|
| Torch, brightness, volume, DND, local time, Reminder/To-do | Android local; no cloud request |
| Screen Read Accessibility tree | Local processing; no cloud request |
| Screen text for cloud chat | Only on explicit attachment and when Screen Context setting is on |
| Image/screenshot | Only on explicit attachment; adapter vision separately requires explicit staging opt-in |
| Notifications | Stripped before cloud provider dispatch |
| Smart Vault / memory context | Stripped before cloud provider dispatch |
| Trusted task records | Stripped before cloud provider dispatch |
| Kept chat context | Stripped before cloud provider dispatch until a separate sharing control exists |
| User prompt and chat history | Sent to the selected cloud provider for cloud chat |

## Relay security

- HTTPS only; redirects remain disabled in Android.
- Bearer token required by the Android relay client and verified by the staging adapter.
- Adapter request size, screenshot size, and composed prompt size are bounded.
- Adapter forwards to the existing staging Worker through a private Service Binding.
- Do not put the provider API key in the APK.
- Do not deploy this adapter to Production or enable paid Workers AI vision as part of this change.

## Important limitations / remaining work

- This gateway is a conservative provider-boundary filter, not a full Android privacy dashboard. Per-category user controls and a visible per-request data-sharing preview still need UI work.
- Conversation history necessarily contains text previously sent by the user in that chat; it is not scrubbed by this gateway.
- Explicitly attached content is intentionally shareable with the selected provider. Users should not attach passwords, OTPs, financial credentials or private documents unless they understand the provider's data policy.
- The Cloudflare staging adapter's live Android-device authentication/response contract still requires a real phone test. CI does not prove live account configuration.
- Provider retention/training policies vary. TLS protects transport, not provider-side retention.
- No claim of zero risk or leak-proof operation is made.

## Verification

- Previous Screen Read formatter change: Build JARVIS APK run #368 and JARVIS Local Native Tests run #211 both succeeded (commit `81b51ec2a3546365b768633bac9ad04fc83b83e6`).
- Gateway and relay-client changes in the current working branch are awaiting fresh CI verification.
- No APK installation, Production deployment, Production secret change, or merge is performed by this documentation/code change.
