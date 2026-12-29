# VPN engine and lifecycle contract

Candidate: sing-box/libbox. Decision is provisional until exact upstream version, license obligations, Android integration API, ABI support and protocol/transport matrix are reviewed and recorded. Do not copy unofficial binaries or claim support from marketing lists. Pin source/version and verify integrity. If license or API is incompatible, document blocker and choose another maintained engine.

## Adapter
VpnEngine.prepare(config), start(sessionId, fd), stop(sessionId), close(). Events: Starting, Ready, Stopped, Failed(code). Adapter owns engine-specific JSON and redacts all logs. Config validator rejects unsupported protocol/transport/TLS combinations before service start.

## Android lifecycle
Use VpnService.prepare and ActivityResult API. Start service only after permission; foreground notification and service type/permissions per target SDK. VpnService.Builder configures addresses, routes, DNS, MTU and allowed/disallowed apps only after design review. Protect engine outbound sockets to avoid routing loops. Establish TUN, pass file descriptor per verified engine API, close on stop/failure/revoke. Handle onRevoke, process death, cancellation, notification stop and network changes. No reconnect loop in MVP.

## Verification
Unit-test state reducer and fake engine; integration test actual adapter with pinned engine. Device: connect/disconnect, revoke, repeated start, process kill, no traffic leak and DNS behavior. Validate actual outbound IP through user-approved endpoint; never claim connection from UI state alone. No kill switch claim unless independently tested.

## Service-aware verification
Run optional, user-initiated service reachability checks through the active VPN only, using separately configured approved HTTPS endpoints for Gemini Web/App, API and AI Studio. No API key, account cookie or personal prompt in probes. Record reachability separately from authenticated/model success; DNS/TLS/timeout/HTTP errors remain distinct. Do not infer native app compatibility solely from a browser probe. If no approved endpoint or active tunnel exists, mark unknown, not failed. Do not bypass provider regional or access restrictions.
