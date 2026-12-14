# SaliSurf family consolidation

`SaliSubSurf-X` is the canonical source repository. The family repositories are historical generations or supporting presentation assets, not separate production engines. The Termux deploy, Runflare deploy and signing helpers now default to this canonical repository.

| Family repository | Role / generation | Consolidation result |
|---|---|---|
| `SaliSubSurf-X` | Mother repository; Android 1.6.3 / Backend 1.3.1 before this branch | Retained as canonical |
| `SaliSurfX` | SaliSurf-X 1.6.0 identity/artwork generation | Brand assets and app identity already present in mother |
| `SaliSurf-X` | SaliSurf-X 1.5.0 product/UI generation | Operational UX and CI improvements already present in mother |
| `Sal-Subsurf` | SubsurfaceExplorer 1.4.x; calibrated engine and operational hardening | Deep engine and operational changes already present in mother |
| `SaliSubSurf` | 1.4.0 UI refresh | Superseded by the later SaliSurf-X UI |
| `Sali-Subsurf-pre` | 1.1.0 bootstrap/pre-release | Superseded; deployment and signing helpers already exist in mother |
| `S-Subsurf` | 0.1.0 prototype plus Android stability PR | Process-restorable drafts, persistent acquisition/cloud filters and catalog pagination adapted into 1.6.4; overlapping transport code not copied |
| `salisurf-x-presentation` | Static interactive project presentation | Migrated into `presentation/` by the one-time import workflow in this branch |

## Canonical release direction

- Android app: `android/app/build.gradle.kts`.
- Backend API version: `backend/subsurface_api/__init__.py`.
- Deep-processing implementation and scientific scope: `backend/subsurface_api/deep/` and `docs/DEEP-PROCESSING.md`.
- Public-facing static presentation: `presentation/index.html`.
- Catalog API contract: offset-based `skip` / `next_skip` paging over Copernicus OData, bounded to 100,000 rows and page sizes of 25 or fewer.

Before deleting historical repositories, verify that the presentation files and their local assets are present in this repository, that GitHub Pages is enabled and the site is published if desired, that the Runflare service is connected to this canonical repository, and that no external deployment or automation still depends on an old repository.
