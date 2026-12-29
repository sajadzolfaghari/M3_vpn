# Security and privacy

No telemetry, accounts, ads or backend. User-controlled subscription URLs and optional speed endpoint only. Network security config denies cleartext by default; HTTPS for subscription/speed. Protocol-specific encrypted transport depends on user config; clearly warn or reject insecure combinations according to engine policy, never silently change.

Secrets encrypted at rest; Android Keystore non-exportable key. AES-GCM random nonce per encryption; HMAC identity key separate. Never log URLs, UUIDs, passwords, config or raw exception. Disable backup until encrypted restore design verified. Screenshot protection optional, not default. Debug logs sanitized.

Subscription fetch: HTTPS, bounded response, timeout, redirect cap, no cross-origin credentials, DNS/IP private range rejection including IPv4/IPv6, recheck every hop and actual socket address; test proxy/DNS rebinding. Speed endpoint requires explicit consent. No WebView for untrusted subscription content.

Threat boundaries: rooted device, malicious provider, malicious subscription, network interception, key invalidation. Do not promise anonymity, no-log guarantees beyond app behavior, kill switch, or leak protection until tested. Security tests: log scan, plaintext scan, private address tests, malformed parser fuzz, backup/restore and key invalidation.
