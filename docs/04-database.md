# Local persistence contract

Room is proposed for structured data; DataStore for selectedServerId and UI preferences. Raw configs and subscription URLs encrypted with Android Keystore-backed AES-GCM; store nonce alongside ciphertext. No backup of encrypted database or secrets until restore behavior is tested; disable backup for MVP.

## Entities
Server(id UUID, displayName, protocol, host, port, encryptedConfig, fingerprint, favorite, createdAt, updatedAt).
Subscription(id UUID, displayName, encryptedUrl, lastSuccessAt, lastErrorCode, createdAt, updatedAt).
ServerSubscription(serverId, subscriptionId) composite key; many-to-many supports manual and multiple subscriptions.
Measurement(serverId, kind, value, measuredAt, status) optional bounded history; MVP may keep latest only.
Fingerprint is keyed HMAC over canonical connection-affecting fields; never expose or log. Key rotation/migration deferred but invalidation must surface recoverable error; do not overwrite existing data silently.

## Operations
Import parse and validate outside transaction; transaction upsert server, preserve favorite, reconcile membership only after successful complete parse. Delete orphan only if no manual ownership and no remaining subscription; manual ownership must be modeled explicitly (isManual). Remove selected ID if server deleted. Keep previous data on network or parse failure. Define explicit behavior for valid empty subscription: confirmation before removing membership.

## Tests
CRUD, restart, selection deletion, shared membership, favorites, rollback, key invalidation and no plaintext in logs. Migration schema export enabled before release; destructive migration forbidden.
