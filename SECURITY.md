# Security Policy

## Reporting a vulnerability

Please open a private GitHub security advisory on this repository (Security → Report a
vulnerability) instead of a public issue. You can expect an initial response within 7 days.

## Scope

* The Android app stores its API base URL, appearance preference, and Sentinel-2 search preferences
  in `SharedPreferences`. It performs no analytics or tracking and requests only the `INTERNET`
  permission.
* The backend exposes region validation, catalog metadata, terrain analysis, and resource-intensive
  deep-processing endpoints. `DEEP_API_KEY` is optional; when set, it protects the deep job,
  result, file, analyze, and self-test routes via `X-API-Key`. The capabilities route and the
  catalog/terrain endpoints do not use that key. Do not expose the service directly to the public
  internet without an authenticating/rate-limiting reverse proxy; use TLS and apply request-size,
  concurrency, and per-client rate limits.
* Release signing material must live only in GitHub Secrets (or your own secure storage). The
  repository never contains keystores; `.gitignore` blocks `*.keystore`, `*.jks`, and `*.b64`.
* The Android build/test job has read-only GitHub token permissions. Only the tag-only release
  job receives `contents: write`; pull-request builds never receive release-write permission.
* Gradle Wrapper distributions are verified with an official SHA-256 checksum, and CI runs
  Gradle's Wrapper JAR validation action before executing the build.

## Operational notes

* Request ids are opaque correlation tokens only; they never contain credentials, and the
  request log records method/path/status/duration — not headers or bodies.
* The container image runs as an unprivileged user (uid 10001) and writes only to its
  artifact directory.
* Release builds disable HTTP logging in the Android client.

## Known limitations

* The Android client allows cleartext HTTP for self-hosted LAN development because Android's
  network security configuration cannot whitelist arbitrary private IP ranges. This is a
  development convenience, not a production recommendation. Public deployments must use HTTPS;
  protect the API at the reverse proxy and set the `https://` base URL in app Settings.
* The container uses an unprivileged user, but that is not an API access-control boundary.
  Persistent artifact storage, service concurrency, memory limits, request timeouts, and upstream
  Copernicus quotas must be configured for the chosen host.
