# Subscription ingestion MVP

Status: design only; no executable parser or Android build yet.

## Pipeline
1. User supplies HTTPS URL explicitly; no background fetching by default.
2. Fetch with timeouts, response size cap (2 MiB), no credential logging, and redirect limit. Reject local/private destinations after DNS resolution and on every redirect to reduce SSRF risk. Avoid sending credentials across origins.
3. Accept UTF-8 plaintext lines or strict Base64-encoded subscription payload; reject malformed input and cap decoded size.
4. Parse each supported scheme independently: vless, vmess, trojan, ss. VMess may use Base64 JSON; Shadowsocks has legacy and SIP002 variants. Unsupported or malformed lines are counted, not logged with secrets.
5. Normalize host (IDN ASCII/lowercase), validate port 1..65535, validate required protocol fields. Preserve transport/TLS parameters; do not silently downgrade encryption.
6. Deduplicate using a canonical representation of all connection-affecting fields including credentials and transport security, excluding display label. Use keyed hashing for local identity; never expose credential-bearing fingerprints in logs. Keep first display label deterministically.
7. Refresh transaction: parse first, then reconcile subscription-owned entries. Preserve manual entries and user favorites when canonical identity matches. Failed fetch must not erase prior entries.

## Acceptance cases
- duplicate URI with different fragment yields one entry
- same host/port with different credential remains distinct
- same credential with different TLS/transport remains distinct
- malformed Base64 and invalid port rejected
- refresh failure preserves previous data
- private-address redirect rejected
- secret-free error messages

## Implementation order
Build Android module and wrapper first; add pure Kotlin parser tests, then repository integration. No network or device test has been performed for this document.
