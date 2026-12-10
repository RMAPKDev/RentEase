# Stage 0 architecture

## Boundaries

- `domain/model` defines serializable rental records; `domain/repository` declares the Property, Tenant, Lease, Charge, Invoice, Payment, Proof, Report, Notification, Auth, and File contracts.
- `data/local` stores records in a Room cache partitioned by authenticated account ID and exposes local `Flow`s only for the active account. Sync cursors are partitioned the same way. Writes create a client mutation UUID and remain pending while offline; soft deletes are represented by `deleted_at`.
- `data/remote` calls Supabase Auth, PostgREST, and private Storage with the publishable/anon key plus the current user's access token. The app has no service-role credential.
- `data/sync` pushes pending mutations, pulls timestamp deltas in pages, retains local edits when the server version is unchanged, and applies the server version on a conflict. `RentalSyncCoordinator.conflicts` exposes user-facing conflict messages to the later UI layer.
- Android BuildConfig values are read only from root `.env.local`; that file is ignored. Supabase session tokens are encrypted with an Android Keystore AES-GCM key before local persistence.

## Sync contract

Room is the UI's source of truth; remote reads do not replace the local repository API. Each row has a UUID and a new `client_mutation_id` per local mutation. Postgres records accepted mutation IDs, updates `updated_at` on the server, and rejects duplicate mutation IDs. Updates compare the cached server `updated_at`; if the server has advanced, the server payload replaces that pending local copy and a `SyncConflict` event is emitted. Soft-delete mutations sync like other row updates.

The delta cursor intentionally re-reads a one-second overlap to avoid dropping rows that share a timestamp. Replays are safe because each row is keyed by its UUID. Failed HTTP requests and malformed server responses remain errors; callers must surface them rather than marking the cache synchronized.

## Identity and file security

Google Credential Manager is expected to provide a Google ID token; `SupabaseAuthRepository` exchanges it with Supabase Auth and keeps Supabase access/refresh tokens in the Android Keystore-backed session store. The account setup guide covers the OAuth client IDs and callback. No Google client secret is packaged in Android.

The `rental-proofs` bucket is private. A tenant can submit only a pending proof associated with their own membership, and Storage object paths must match that proof. Uploads are restricted to JPEG, PNG, or PDF and 10 MiB. Owners can review proofs and download files only through authenticated Storage access.

## Stage boundary

This is the backend foundation, not a feature-complete rental app. The current Compose screen is a scaffold; sign-in UI, Credential Manager UI, lease workflows, background WorkManager scheduling, invoice generation, push delivery, and deployed project/device verification remain later work. The `daily-jobs` and `push` functions explicitly return `501` until those services are implemented. The authenticated `keep-alive` function is a health check, not a mechanism to evade Supabase inactivity pausing.
