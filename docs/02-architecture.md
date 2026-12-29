# Architecture contract

Single Android app module for MVP, Kotlin, Compose, MVVM, Room, DataStore, Coroutines/Flow. No DI framework required initially; use explicit application graph. Pin versions in version catalog after compatibility validation.

## Layers
app/src/main/java/<namespace>/
- data/local: Room entities, DAO, database
- data/repository: implementations, mappers
- data/security: Keystore encryption and keyed fingerprint
- domain/model: Server, Subscription, ConnectionState, Measurement
- domain/repository: interfaces
- domain/usecase: CRUD, import, refresh, connect, disconnect, probe, rank
- parser: pure Kotlin protocol parsers and normalization
- engine: VpnEngine interface and adapter
- service: VpnService lifecycle, notification, state ownership
- presentation/home, servers, subscription, settings: ViewModel + Compose
- di: application graph

Dependencies point inward. UI never receives raw credentials. Repository owns transactions. Engine adapter is the only layer allowed to translate normalized config to engine JSON.

## State
ConnectionState = Idle, Preparing, Connecting(serverId), Connected(serverId, since), Disconnecting, Error(code). Single active session; mutex/serialized command queue; stale callback ignored by session token. Persist selection, not a claim of connected state. Service is source of truth while alive.

## Errors
Stable codes: InvalidInput, UnsupportedFeature, NetworkUnavailable, Timeout, PermissionDenied, EngineUnavailable, EngineFailure, StorageFailure, KeyInvalidated, Cancelled. Persian user text mapped in UI; no raw exception or secret-bearing URI.

## Testing
Pure unit tests for parser, ranking, reducer; repository tests for transactions; instrumentation for Room and service lifecycle; device tests for tunnel. Fakes must not be presented as real VPN tests.
