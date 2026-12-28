<div align="center">

<img src="docs/images/wordmark_banner.png" alt="SaliSurf-X" width="720">

# SaliSurf-X
### Evidence-aware geospatial workspace

**Sentinel-2 satellite data and elevation models for surface-anomaly analysis — with data provenance and scientific limitations recorded.**

![Android](https://img.shields.io/badge/Android-Kotlin%20%7C%20Compose-3DDC84?logo=android&logoColor=white)
![Backend](https://img.shields.io/badge/Backend-FastAPI-009688?logo=fastapi&logoColor=white)
![Data](https://img.shields.io/badge/Data-Sentinel--2%20L2A-2F6F9F)
![GIS](https://img.shields.io/badge/GIS-GeoJSON%20%7C%20GeoTIFF-6A8F3D)

Full Persian version: [docs/README.fa.md](docs/README.fa.md) · [فارسی کامل](docs/README.fa.md)

</div>

---

## 1. Overview

SaliSurf-X is an Android-first system for drawing survey boundaries, collecting geospatial data and analyzing surface indices derived from satellite imagery and digital elevation models. It is the continuation of the earlier SubsurfaceExplorer and Sal-Subsurf generations, focused on precise boundary capture, data filtering, multi-temporal processing and reviewable outputs in GIS tools.

> **Important scientific limitation:** satellite imagery alone cannot prove the location, material or depth of buried objects, tunnels or cavities. SaliSurf-X is not a subsurface scanner. Outputs are surface indicators and supporting evidence for further investigation — not definitive detection of buried targets.

## 2. Key Features

### Android app and map
- Survey boundary drawing on an interactive map with polygon geometry
- Add, remove, restore and clear boundary points
- Live area calculation and geometry validation
- Draft preservation across Activity or process recreation
- Survey project management, field notes and results archive
- Import/export of versioned archives with structure and geometry validation

### Sentinel-2 data
- Product metadata search on the Copernicus Data Space Ecosystem (Sentinel-2 L2A)
- Filters for acquisition date range and cloud-cover percentage
- Catalog pagination with filters preserved across requests
- Multi-temporal processing of real pixels via the Copernicus Process API
- SCL cloud masking and documented spectral-index computation

### Deep processing and terrain analysis
- Multi-band stacks for multiple dates
- Spectral indices and robust multi-temporal statistics: Median, MAD, persistence, Theil–Sen trend
- Unsupervised models: Robust PCA or a NumPy Autoencoder
- Calibrated CPF-lite statistical engine: robust background detrending, covariance whitening, empirical null scaling, phase-random surrogates and a conformal add-1 p-value (`fusion_mode="cpf"`, the default); anomalies are reported only when p ≤ alpha
- Native 10 m tiling: analysis on the native Sentinel-2 grid (tiles ≤ 512 px with a 24 px halo and global stitching) instead of downsampling to a 512 grid
- Transparent evidence fusion into a surface-anomaly score
- DEM analysis: elevation, slope, roughness and gradient-direction indices

### Output and reviewability
- GeoJSON output with WGS84 coordinates
- Analytical GeoTIFF and PNG overlays from the deep pipeline
- Boundary, metadata, provenance and field notes transferable to QGIS and other GIS tools
- Web console for reviewing deep-processing runs

## 3. Architecture and Tech Stack

~~~text
Android App (Kotlin / Jetpack Compose / MapLibre)
                    |
                    | HTTPS / REST
                    v
             FastAPI Backend
                    |
          +---------+----------+
          |                    |
          v                    v
 Copernicus Data Space     Open DEM Tiles
 Sentinel-2 L2A            Terrain / Elevation
          |                    |
          +---------+----------+
                    |
                    v
       Temporal & Terrain Analysis
                    |
                    v
 GeoJSON / GeoTIFF / PNG / Provenance
~~~

| Layer | Technology |
| --- | --- |
| App | Kotlin, Jetpack Compose, Material 3 |
| Map | MapLibre Native |
| Backend | Python, FastAPI |
| Satellite data | Copernicus Data Space Ecosystem, Sentinel-2 L2A |
| Elevation data | AWS Terrain Tiles / Terrarium |
| Analysis | NumPy, multi-band processing, robust statistics |
| Data exchange | GeoJSON, GeoTIFF, JSON |
| Delivery | GitHub Actions, APK + backend tests |

## 4. Backend Setup

~~~bash
cd backend
python -m venv .venv
# activate the virtual environment
python -m pip install -e ".[dev]"
uvicorn subsurface_api.main:app --reload
~~~

Interactive API documentation is served at `http://127.0.0.1:8000/docs` while running locally.

## 5. Android Build

Open the `android/` folder in Android Studio and install the SDK and JDK required by the project's Gradle and CI settings. For a command-line build:

~~~bash
cd android
./gradlew assembleDebug
~~~

The repository contains workflows for the Android build and backend tests. For official releases, the app version and release tag must be synchronized according to the repository instructions.

## 6. Calibration, Self-Test and Security

- Built-in `selftest`: an end-to-end run on deterministic synthetic data with no account required — `POST /api/v1/deep/selftest`.
- Measured calibration contract: strong seasonal drift with no anomaly drove the false-positive region from ~69% (legacy) to ~3% (CPF); a planted anomaly plus drift achieved recall 1.00 with ~7.5% false positives. The full mathematics and method are described in the [v1.3.0 update report](docs/UPDATE-REPORT-v1.3.0.md).
- Optional `X-API-Key` gate compared in constant time (`hmac.compare_digest`) and configurable CORS (`CORS_ORIGINS`) with method and header restrictions.
- Every selftest artifact (report, GeoJSON, API response) is marked `synthetic: true` so it can never be mistaken for real data.

## 7. Scientific Limitations

- Catalog search, Sentinel-2 surface processing and DEM analysis are the documented capabilities.
- Surface analysis is not radar penetration or subsurface imaging.
- Final interpretation must accompany a field visit, independent data and expert opinion.
- Accuracy depends on input data quality, cloud cover, acquisition timing and site conditions.
- An anomaly score alone does not indicate the presence of a specific object or structure.

## 8. Documentation

| Document | Contents |
| --- | --- |
| [Deep Processing](docs/DEEP-PROCESSING.md) | Deep-analysis pipeline |
| [Survey Projects](docs/SURVEY-PROJECTS.md) | Survey projects and field notebook |
| [Persian Quick Start](docs/QUICKSTART-FA.md) | راهنمای شروع سریع فارسی |
| [Interactive presentation](presentation/index.html) | ارائه تعاملی پروژه |
| [v1.3.0 Update Report](docs/UPDATE-REPORT-v1.3.0.md) | Calibration and scientific integrity |

## 9. Contributing

Bug reports should include the app version, Android version, backend revision and steps to reproduce. Pull requests that change analysis behavior should document the statistical effect of the change.

## 10. License

Check the license files in this repository for the code, data and accompanying assets. Licenses for external-service data are governed by those providers.

## خلاصه فارسی

**SaliSurf-X** ایستگاه کاری زمین‌مکانی آگاه از شواهد است: تحلیل داده‌های ماهواره‌ای Sentinel-2 و مدل‌های ارتفاعی برای بررسی ناهنجاری‌های سطحی، با ثبت منشأ داده و محدودیت‌های علمی. ترسیم محدوده پیمایش روی نقشه، پردازش چندزمانه پیکسل‌های واقعی، آمار مقاوم، موتور آماری کالیبره CPF-lite با p-value کانفورمال و تحلیل DEM در خط لوله پردازش عمیق انجام می‌شود؛ خروجی‌ها با GeoJSON/GeoTIFF و منشأ داده به QGIS منتقل می‌شوند. توجه: تصاویر ماهواره‌ای به‌تنهایی محل، جنس یا عمق اشیای مدفون را اثبات نمی‌کنند. نسخه کامل فارسی: [docs/README.fa.md](docs/README.fa.md)

---

<div align="center">

**SaliSurf-X — geospatial analysis with clear data provenance and defensible claims.**

[مشاهده مخزن](https://github.com/SaliSalvia/SaliSubSurf-X)

</div>
