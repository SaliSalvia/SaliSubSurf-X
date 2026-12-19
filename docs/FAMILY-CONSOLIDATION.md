# SaliSurf family consolidation

`SaliSubSurf-X` is the canonical source repository. The family repositories are historical generations or supporting presentation assets, not separate production engines. The Termux deploy, Runflare deploy and signing helpers now default to this canonical repository.

| Family repository | Role / generation | Consolidation result |
|---|---|---|
| `SaliSubSurf-X` | Canonical mother repository; Android 1.7.0 / Backend 1.3.2 after survey-library integration | Retained as canonical |
| `SaliSurfX` | SaliSurf-X 1.6.0 identity/artwork generation | Brand assets and app identity already present in mother |
| `SaliSurf-X` | SaliSurf-X 1.5.0 product/UI generation | Operational UX and CI improvements already present in mother |
| `Sal-Subsurf` | SubsurfaceExplorer 1.4.x; calibrated engine and operational hardening | Deep engine and operational changes already present in mother |
| `SaliSubSurf` | 1.4.0 UI refresh | Superseded by the later SaliSurf-X UI |
| `Sali-Subsurf-pre` | 1.1.0 bootstrap/pre-release | Superseded; deployment and signing helpers already exist in mother |
| `S-Subsurf` | 0.1.0 prototype plus Android stability PR | Process-restorable drafts, persistent acquisition/cloud filters and catalog pagination adapted into 1.6.4; overlapping transport code not copied |
| `salisurf-x-presentation` | Static interactive project presentation | Migrated into `presentation/` by the one-time import workflow in this branch |

## Cross-repository capability audit

The mother repository was compared against the other accessible project families. Only domain-relevant engineering patterns were adapted; unrelated applications were not copied into the geospatial codebase.

| Source family | Useful pattern identified | Decision for SaliSubSurf-X |
|---|---|---|
| `Sali-Science` / Axiom Jury | Durable project/version records, explicit review and controlled import/export | Adapted as a local survey library with versioned JSON archives, strict import validation and human-entered observations. The Axiom Jury UI and AI-review pipeline were not copied. |
| `SalviaCoTrader` | Explicitly labelled evidence and provenance records | The existing backend provenance model remains authoritative; a separate field-notebook record was added without blending human observations into machine-derived measurements. |
| `Salvia-Books` | Structured report composition and export workflow | No book-generation or image-generation APIs were imported. The mother app retains its deterministic report/export path; a richer project report remains a separate future item. |
| `SaliLocalo` | On-device processing and local-first storage | No llama.cpp/Whisper native runtime was added: it would increase APK size, thermal load and maintenance without improving geospatial analysis. Project records use a lightweight local store instead. |
| `SalviaBrowxer`, `SalviaVPN`, `SalviaBMail` | Browser/media, network tunnel and email automation systems | Kept as separate products. Their code and dependencies do not belong in the geospatial mother app. |

The result is a focused GIS product, not an account-wide monorepo. The unrelated Android and AI products should not be deleted merely because SaliSubSurf-X is the canonical repository for the SubSurf family.

## Canonical release direction

- Android app: `android/app/build.gradle.kts` (current line 1.7.0 / versionCode 14).
- Backend package/API version: `backend/subsurface_api/__init__.py` and `backend/pyproject.toml` (1.3.2).
- Deep-processing implementation and scientific scope: `backend/subsurface_api/deep/` and `docs/DEEP-PROCESSING.md`.
- Public-facing static presentation: `presentation/index.html`.
- Catalog API contract: offset-based `skip` / `next_skip` paging over Copernicus OData, bounded to 100,000 rows and page sizes of 25 or fewer.

Official Android Releases are now tag-only: push an annotated `vX.Y.Z` tag that exactly matches the app's `versionName`. Main-branch pushes create CI artifacts only. The Termux deploy helper is fast-forward-only and will not rewrite canonical history.

Before deleting historical repositories, verify that the presentation files and their local assets are present in this repository, that GitHub Pages is enabled and the site is published if desired, that the Runflare service is connected to this canonical repository, and that no external deployment or automation still depends on an old repository.
