# Latency, speed and ranking

Latency: engine-compatible probe preferred; TCP connect latency is only reachability, not VPN latency. Record median of up to 3 successful attempts, timeout 3 seconds, bounded concurrency 4, explicit user action, cancellation and timestamp. Distinguish timeout, DNS error, unsupported and success. Never call ICMP or TCP probe end-to-end VPN latency.

Speed: optional P2; only user-triggered, through active tunnel, HTTPS endpoint explicitly approved by user and configurable, no hardcoded third-party traffic. One download, max 5 MiB or 5 seconds, whichever first, no upload test in MVP. Show approximate throughput, endpoint and timestamp. Do not run without consent. Endpoint ownership/privacy and availability must be verified; if unavailable, mark blocked and omit recommendation speed component.

Ranking: eligible = valid supported config; sort favorites first only if user selected favorite filter; default rank successful recent latency ascending, then deterministic server ID. Unknown/stale measurements below measured; failures last, but remain selectable. Stale after 24h. Recommended badge is relative to measured set, not guarantee. Do not auto-connect. Tests for ties, stale, failures, cancellation and no endpoint.
