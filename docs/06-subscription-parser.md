# Subscription parser contract

Existing subscription-ingestion.md remains the pipeline source. This document adds implementation boundaries.

Input: HTTPS subscription URL or pasted config. Max encoded and decoded payload 2 MiB, max 5000 lines, explicit timeout and cancellation. Accept plaintext URI lines or strict standard/url-safe Base64 after bounded decode; reject ambiguity. Never follow cross-origin credential forwarding. Validate DNS/private address on each redirect and actual connection target; implementation must account for DNS rebinding and proxy behavior.

NormalizedConfig: protocol, host, port, credential (secret), transport, tls, extras. Preserve unknown parameters only if engine supports and semantics are unambiguous; otherwise return UnsupportedFeature. Never downgrade TLS. Canonicalization uses protocol + host + port + credential + transport + TLS + connection-affecting extras, excluding label. HMAC fingerprint; deterministic first label.

VLESS: UUID, transport/security parameters. VMess: Base64 JSON, required fields and version validation. Trojan: password, TLS/SNI/transport. Shadowsocks: SIP002 and legacy URI; validate method and plugin support. Exact supported combinations come from engine matrix. Unknown or invalid lines counted separately; no raw values in errors.

Tests: duplicate label, distinct credential, distinct TLS, IPv6/IDN, invalid port, malformed base64, unknown parameters, empty input, 2 MiB boundary, cancellation, redirect private address, failed refresh preserving data. Fixtures synthetic only; no real subscription secrets.
