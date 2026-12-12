# Pixdroid

Native Android studio for AI image editing, built with Kotlin, Jetpack Compose and
Material 3 Expressive. Pixdroid talks directly to the VModel `vmodel/v-editor` model
using **your own** API key. There is no proxy server, no bundled key and no account
sign-up inside the app.

> **Status:** debug APK builds successfully and the JVM unit suite passes. Live
> generation has **not** been verified end-to-end because no real VModel API key was
> available during development. See [Verification](#verification) for the exact
> boundary between tested and untested behaviour.

## Features

### Workflows
- **Single** - one image and one prompt.
- **Reference** - subject image plus a style reference image, with identity and
  composition preservation switches.
- **Batch** - up to 500 images with **one common prompt**, drag reorder, removal,
  per-batch task estimate, credit estimate and Smart Pairing savings.
- **Enhance** - on-device resampling or VModel AI enhancement with an explicit
  preservation prompt. The local path is never called AI detail.

### Smart Pairing 2.0
- Pairs two compatible images (orientation + aspect proximity) into one provider task.
- Composes them without cropping or stretching; unused canvas area is padded.
- Records exact panel and photo rectangles in a manifest.
- Wraps the user's one prompt in a panel-aware instruction (`LEFT`/`RIGHT` or
  `TOP`/`BOTTOM`).
- Splits the returned canvas back into independent panels and validates each panel
  with perceptual hashing plus mean pixel difference.
- Never discards an image: an odd image, or an incompatible one, becomes its own task.
- Failed-panel handling is configurable (auto retry, ask, never). A panel that looks
  unchanged is flagged for review rather than silently accepted.
- A 4K result is reported at the dimensions actually returned and saved. Pixdroid does
  not claim native 4K detail per panel from a single 4K canvas.

### Queue and resilience
- Persistent Room-backed queue with real stages (prepare, pair, upload, submit, poll,
  download, validate, split, save).
- Configurable concurrency: 8 provider tasks, 2 uploads, 2 downloads, 1 local worker by
  default.
- Pause / resume / stop-all, per-task retry, completed-task cleanup.
- Process-death recovery: interrupted work is requeued; a submitted provider task id is
  preserved so retry resumes polling instead of paying twice.
- Foreground `dataSync` service with progress and completion notifications.

### Gallery and storage
- Results saved through MediaStore to:
  - `Pictures/Pixdroid/Results/YYYY-MM-DD/`
  - `Pictures/Pixdroid/Enhanced/`
  - exports via MediaStore Downloads
- Grid and masonry galleries, search, filter, sort, multi-select, favourites,
  collections, share, metadata viewer, pinch-to-zoom, compare slider.
- ZIP export with configurable limit (up to 500 images), compression and an optional
  `pixdroid-export.json` metadata file.
- No image binaries are stored in Room; uploads and downloads stream to disk.

### Settings
42 destinations, including appearance (system/light/dark/AMOLED, dynamic colour,
accent, density, text scale, motion, haptics), generation defaults, batch and pairing
rules, reference and enhancement options, storage, gallery, exports, notifications,
background behaviour, network timeouts/polling/retries, privacy, credits, advanced
model heuristics, developer options, statistics, profile, presets, preference
import/export, help and about.

Every exposed control is wired to persisted state; there are no decorative switches.

### Security
- API key encrypted with AES-GCM under a non-exportable Android Keystore key.
- Key masked in every UI surface and never written to logs, exports or backups.
- Optional app lock with a PBKDF2 PIN and biometric unlock.
- Developer options can require authentication before the key can be viewed or
  changed.
- Preference export contains settings only and forces the app lock off on import, so a
  document cannot lock you out without a PIN.

## Build

Requirements: JDK 17, Android SDK with platform 37, Android Studio or command line.

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release builds
are minified and currently signed with the debug key so the repository can produce an
installable artifact; replace the signing config before publishing.

`local.properties` must point at your SDK (`sdk.dir=...`). It is git-ignored.

## API setup

1. Create an API key in your VModel account.
2. Open Pixdroid ? **Settings ? Advanced ? Developer options ? Authentication ?
   API configuration**.
3. Paste the key, save it encrypted, then use **Test connection** to read your balance.

Endpoints used (verified against the public docs and the provider's web client):

| Purpose | Request |
| --- | --- |
| Credits | `POST /api/users/v1/account/credits/left` |
| Upload handshake | `GET /api/common/v1/upload/{ext}` then `PUT put_url` (raw bytes) |
| Create task | `POST /api/tasks/v1/create` with `{version, input}` |
| Poll task | `GET /api/tasks/v1/get/{task_id}` |

Inputs sent to `vmodel/v-editor`: `input_image`, optional `ref_image`, `prompt`,
`aspect_ratio`, `megapixels` (0.5-4), `steps`, `result_resolution` (1K/2K/4K),
`file_format`, `disable_safety_checker`.

Output URLs only receive the Bearer token when the host is `vmodel.ai` or a
subdomain, so a tampered URL cannot exfiltrate the key.

## Architecture

- Kotlin 2.4, AGP 9.4, Compose BOM 2026.09, Material 3 1.5, Navigation Compose.
- Manual dependency container (`AppContainer`) instead of Hilt.
- Room for tasks, batches, results, collections, statistics, profile and presets.
- DataStore (JSON) for the complete settings document with section resets and
  import/export.
- OkHttp streaming with host-restricted credentials, retry/backoff and progress
  request bodies.
- Coil for decoding; images are streamed, not held in the database.
- Pure `PairPlanner` object for pairing geometry so it can be tested on the JVM.

```
app/src/main/java/com/pixdroid/app/
  core/        model, settings, security, network, storage, Room
  engine/      pairing, prompts, validation, enhancement, generation, queue
  ui/          theme, components, screens, navigation, view model
```

## Verification

Tested in this repository:

- `:app:testDebugUnitTest` - 27 JVM tests covering pairing geometry (including odd
  images, strict/relative compatibility, orientation, canvas budget), prompt
  composition (single, reference, horizontal/vertical pairs, enhancement), settings
  JSON round-trip/forward compatibility/credential exclusion, provider task response
  parsing, and the 42-destination navigation catalog.
- `:app:assembleDebug` - successful debug APK.

Not verified:

- **Live VModel generation.** The upload handshake returns 403 without a valid token,
  and no key was available. Request/response shapes are implemented from the verified
  contract, but a real key is required before claiming end-to-end success.
- Physical-device behaviour for Xiaomi/MIUI, memory pressure with 500 images, and
  long-running foreground service restrictions.
- Real paired-panel validation accuracy on provider outputs. Thresholds are
  heuristics; uncertain panels are surfaced for review.

## Known limitations
- On-device enhancement is high-quality resampling with light sharpening, capped at
  31 MP / 8192 px per side. It is **not** AI super-resolution.
- Smart Pairing may be affected by provider watermarks, safety filters or unexpected
  canvas handling. Splitting relies on the manifest geometry actually returned.
- The provider may change its private upload handshake. The client keeps all network
  errors retryable only when appropriate and surfaces the provider message.
- Debug builds install as `com.pixdroid.app.debug`; release builds use
  `com.pixdroid.app`.

## License

No license file is included. Treat the source as proprietary until a license is added.


### In-app updates and release signing

Settings → Updates & about checks the repository's latest GitHub release. It downloads only the matching release APK, validates package name, version code and the installed signing certificate, then opens Android's installer. It never requests an uninstall or deletes local data.

For consistent upgrades, configure GitHub Actions secrets `PIX_RELEASE_KEYSTORE_B64`, `PIX_RELEASE_STORE_PASSWORD`, `PIX_RELEASE_KEY_ALIAS` and `PIX_RELEASE_KEY_PASSWORD` using the **same** private signing key for every release. Keep a secure offline backup. The existing CI debug-signed preview fallback is not guaranteed to support upgrades; a new signing key cannot replace an earlier signing certificate without a supported signing lineage.
