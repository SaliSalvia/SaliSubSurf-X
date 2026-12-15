# Android stability improvements

## Region-draft restoration

The Android app already kept map state in an `AppViewModel`, which protects the draft across ordinary activity recreation such as rotation. The missing case was **system process recreation**: an Android process can be killed while its activity is in the background, and a plain in-memory `StateFlow` does not survive that event.

Release 1.6.4 adds a small `RegionDraftStore` backed by `SavedStateHandle`. It stores each coordinate as a `Double.toString()` round-trip string in the saved-state bundle, avoiding a Parcelable requirement and preserving coordinate precision. Invalid, non-finite, or out-of-range values are ignored during restoration, and the supported maximum of ten vertices is enforced on both save and restore.

The Explore/Trace mode now uses `rememberSaveable`, so a restored sketch does not unexpectedly return to the wrong interaction mode after a configuration change.

## Sentinel-2 catalog controls and paging

The prototype family also exposed a selectable 30/90/180-day acquisition window, a maximum scene-cloud slider, and a paged catalog browser. Release 1.6.4 brings these into the mother app without adopting the prototype's separate STAC API contract:

- Search preferences are stored in the existing SharedPreferences store and validated (only 30, 90 or 180 days; cloud threshold clamped to 0–100%).
- The next collection run snapshots those preferences into its catalog request.
- The FastAPI catalog endpoint accepts a bounded OData `skip` offset and returns `next_skip` when more rows exist.
- The Results card can load additional products while preserving the first query's polygon, dates and cloud threshold; duplicate product IDs are suppressed and pagination errors do not discard results.

## Features from the family already present in the mother repository

The following improvements from earlier family repositories were checked against the current mother source and were already incorporated; they were not copied a second time:

- Lockable map tracing, lock-aware camera controls, retry and actionable network errors.
- Startup backend health probe and online/offline settings status.
- Map-style failure banner and retry path.
- Bounded Retrofit/OkHttp client cache and release-safe request logging.
- Native-resolution Sentinel-2 tiling, CPF-lite calibration, provenance-rich GeoTIFF/GeoJSON/PNG outputs.
- Runflare root Dockerfile and deployment helper scripts.
- SaliSurf-X brand artwork, launcher identity, splash screen, and visual-system improvements.

## Deliberately not transplanted

The earlier `S-Subsurf` prototype uses a separate Android package structure and a different, smaller API contract. Its hand-written shared HTTP helper is not copied into the current Retrofit-based client, which already centralizes HTTP transport, timeouts, JSON serialization, and connection reuse. Its dependency-version proposals are also not copied wholesale; upgrades are handled separately so the scientific engine and Android release build are not destabilized by unrelated version jumps.

## Verification

The `RegionDraftStoreTest` suite covers precision-preserving round trips, malformed saved-state data, coordinate bounds, the ten-vertex limit, and clearing. `CatalogSearchPreferencesTest` covers the allowed acquisition windows and cloud-threshold bounds; `test_catalog_pagination.py` covers OData offsets and end-of-results behavior. GitHub Actions remains the authoritative build/test gate for Android and the Python backend suite.
