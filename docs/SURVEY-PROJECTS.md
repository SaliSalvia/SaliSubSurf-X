# Survey projects and field notebook

## Purpose

The Android app now keeps each successful region-validation + Sentinel-2 catalog run as a durable local survey project. This turns the app from a one-session analysis screen into a workspace for several named surveys.

The library does not replace the FastAPI backend or the scientific pipeline. It stores the server responses and query parameters that already exist; it does not calculate new satellite, terrain or subsurface findings.

## What is saved

A survey record contains:
- a stable project ID, editable title, creation/update timestamps and area label;
- the exact polygon in WGS84 latitude/longitude;
- Sentinel-2 catalog date range and maximum cloud-cover filter;
- the server validation response;
- matched catalog products, pagination metadata, warnings and provenance;
- terrain metrics and their source/caveats when the terrain request completes;
- human-entered field observations, stored separately from automated analysis.

A project is created after the server validates the region and returns the initial catalog response. Later terrain results and additional catalog pages update the saved project.

## Field observations

Each field observation records a date, method, outcome, operator/source, notes and optionally a WGS84 point. Available methods are visual inspection, GPR, ERT, magnetometer and other. Outcomes are recorded as consistent with the indicator, not consistent with the indicator, or inconclusive/not assessed.

These entries are not automatically verified and are not treated as model output. A field observation does not by itself establish the existence, identity or depth of a buried object. Ground methods must be selected and interpreted by qualified operators under the applicable permits and safety rules.

## Storage and limits

- Data is stored in the Android app-private files directory in `survey-projects.json`; no project is automatically uploaded to the API.
- Writes serialize to a temporary file and replace the library atomically when the filesystem supports it.
- Library limit: 300 projects and 40 MB.
- Individual JSON archive import limit: 10 MB.
- Per-project limits: 500 catalog products and 300 field observations.
- Project titles are limited to 100 characters; field-note text is limited to 2,000 characters.
- Import validates the archive schema version, project identifier, dates, numeric bounds, polygon geometry, server-validation flag and field-observation values before accepting it.

The JSON file is not separately encrypted by this feature. It is in app-private storage, but users should treat notes and coordinates as sensitive and use Android device security. Android's system backup behavior is governed by the app's backup policy and device settings; this is not an end-to-end encrypted cloud vault.

## Transfer formats

### SaliSurf-X JSON archive

Use **Survey projects → Survey archive** to export one self-contained project. Import with **Import JSON** on another installation. The archive has a schema version so future releases can add migrations safely. Re-importing the same project ID updates the existing copy.

### GeoJSON

Use **GeoJSON** to export the polygon as a closed WGS84 Polygon feature. Properties contain project metadata, analysis dates, scene counts, source names, terrain score where available, and field observations. A scientific-scope property is included so the file is not mistaken for a subsurface detection result.

GeoJSON is intended for QGIS and other GIS tools. Raster outputs from deep analysis remain available through the existing backend job-artifact endpoints; this initial mobile library does not duplicate or embed those large raster files.

## Failure behavior

- If the local project library cannot be read, the app reports the error and does not silently overwrite the damaged file.
- If a new project cannot be saved, the analysis result remains visible, but it is not shown as a saved project and a message explains the storage failure.
- Invalid, oversized or unsupported imports are rejected before the library is changed.
- Deleting a project removes its local project record; it does not delete Copernicus data or backend artifacts.

## Next steps

The next useful stages are a time-series view across saved projects for the same region, side-by-side presentation of surface indicators and human field observations, and an optional read-only sharing mechanism on a self-hosted backend. Do not fit or train a predictive model on field observations until enough spatially independent, quality-controlled ground truth exists.
