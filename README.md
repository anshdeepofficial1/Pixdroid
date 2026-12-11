# Pixdroid

Native Android AI image editing studio. Implementation in progress; no APK or verified generation available yet.

## Architecture
Kotlin, Jetpack Compose Material 3 Expressive, Room, DataStore, OkHttp streaming, WorkManager, MediaStore, Android Keystore. Local guest profile first; no mandatory cloud image storage.

## Acceptance criteria
- Single, Batch (one common prompt for all inputs), Reference and enhancement workspaces.
- VModel vmodel/v-editor direct integration using verified provider contract; configurable masked API key under protected developer settings. Never commit credentials to this public repository.
- Pair compatible images without cropping/stretching; record panel coordinates; adapt common prompt to explicitly edit both panels; split and validate independently. Retry failed panels only with approval for additional credits. Do not promise native 4K detail per panel from one 4K canvas.
- Stream files to disk, save individual outputs in Pictures/Pixdroid/Results, recover persistent tasks and show actual progress. No simulated generation.
- Global and per-mode defaults: quality, megapixels, steps, format, face/pose preservation, pairing, concurrency, retries, storage, downloads, notifications, appearance, privacy, presets, diagnostics and profile. Enforce provider and Android limits.
- Gallery, collections, history, viewer, ZIP exports, local statistics and optional account metadata sync.
- Verify real API contract and paired-image results before claiming production readiness. Build and test debug APK with Android CI.
