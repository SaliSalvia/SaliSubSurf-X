<div align="center">

# SaliSurf-X
### Evidence-Aware Geospatial Workspace

**Sentinel-2 satellite analysis and DEM processing for surface-anomaly investigation — with data provenance and scientific limits recorded on every output.**

![Android](https://img.shields.io/badge/Android-Kotlin%20%7C%20Compose-3DDC84?logo=android&logoColor=white)
![Backend](https://img.shields.io/badge/Backend-FastAPI-009688?logo=fastapi&logoColor=white)
![Data](https://img.shields.io/badge/Data-Sentinel--2%20L2A-2F6F9F)
![GIS](https://img.shields.io/badge/GIS-GeoJSON%20%7C%20GeoTIFF-6A8F3D)
[![Release](https://img.shields.io/github/v/release/SaliSalvia/SaliSubSurf-X?label=Release&color=2da44e)](https://github.com/SaliSalvia/SaliSubSurf-X/releases)

</div>

---

## What is this?

**SaliSurf-X** is an Android-first geospatial workstation: draw survey boundaries on an interactive map, collect Sentinel-2 L2A imagery, and run calibrated multi-temporal surface-index and terrain analysis through a FastAPI backend. Every output (GeoJSON / GeoTIFF / PNG) carries its provenance and statistical limits so the result can be audited in QGIS or any GIS tool.

> **Scientific boundary:** satellite imagery alone cannot prove the location, material or depth of buried objects. SaliSurf-X is **not** a subsurface scanner. Outputs are surface indicators and supporting evidence for further investigation — never a definitive detection claim.

## Key capabilities

- **Survey & mapping (Android, Kotlin/Compose, MapLibre):** polygon drawing with live area computation and geometry validation, field notes, versioned project archives with import/export
- **Sentinel-2 data:** Copernicus Data Space catalog search (date range, cloud coverage), pixel-accurate multi-temporal processing, SCL cloud masking
- **Deep analysis (Python/NumPy):** robust multi-temporal statistics (Median, MAD, Theil–Sen), Robust PCA / autoencoder fusion, calibrated CPF-lite engine — detrending, covariance whitening, empirical null scaling, random-phase surrogates and add-1 conformal p-values
- **Native 10 m tiling:** analysis on the Sentinel-2 native grid (≤512-pixel tiles with 24-pixel halo and global stitching)
- **DEM terrain analysis:** elevation, slope, roughness, gradient-direction indicators
- **Outputs:** WGS84 GeoJSON, GeoTIFF, PNG overlays + provenance — importable into QGIS
- **Self-verification:** end-to-end selftest on deterministic synthetic data (`POST /api/v1/deep/selftest`) with `synthetic:true` marking; measured calibration contract reduced false positives from ~69% (legacy) to ~3% (CPF)

## Architecture

```text
Android App (Kotlin / Jetpack Compose / MapLibre)
        |  HTTPS / REST
        v
   FastAPI Backend
        |                |
Copernicus Data Space  Open DEM Tiles
(Sentinel-2 L2A)       (Terrain / Elevation)
        |                |
        +----------------+
        v
  Temporal & Terrain Analysis
        v
GeoJSON / GeoTIFF / PNG / Provenance
```

## Quick start (backend)

```bash
cd backend
python -m venv .venv && source .venv/bin/activate
python -m pip install -e ".[dev]"
uvicorn subsurface_api.main:app --reload
# API docs: http://127.0.0.1:8000/docs
```

## Quick start (Android)

Open `android/` in Android Studio, then:

```bash
cd android && ./gradlew assembleDebug
```

The repository ships with Android build and backend test workflows (GitHub Actions). Release versions must follow the repo's version/tag coordination rules.

## Limitations

- Catalog search, Sentinel-2 surface processing and DEM analysis are documented, supported capabilities
- Surface analysis is not radar penetration or subsurface imaging
- Final interpretation requires field visits, independent data and expert judgment
- Output accuracy depends on input data quality, cloud coverage, imaging time and terrain

## License

MIT — see the repository's LICENSE file. External data services are governed by their own providers' terms.

---

<div dir="rtl">

# SaliSurf-X
### ایستگاه کاری زمین‌مکانی آگاه از شواهد

**تحلیل داده‌های ماهواره‌ای Sentinel-2 و مدل‌های ارتفاعی برای بررسی ناهنجاری‌های سطحی، با ثبت منشأ داده و محدودیت‌های علمی در هر خروجی.**

## معرفی

**SaliSurf-X** یک سامانه Android-first برای ترسیم محدوده‌های پیمایش، گردآوری داده‌های مکانی و تحلیل شاخص‌های سطحی حاصل از تصاویر ماهواره‌ای و مدل‌های رقومی ارتفاع است. این پروژه ادامه نسل‌های قبلی SubsurfaceExplorer و Sal-Subsurf است.

> **محدودیت علمی مهم:** تصاویر ماهواره‌ای به‌تنهایی محل، جنس یا عمق اشیای مدفون را اثبات نمی‌کنند. SaliSurf-X اسکنر زیرسطحی نیست. خروجی‌ها شاخص‌های سطحی و شواهد کمکی برای بررسی بیشتر هستند، نه تشخیص قطعی هدف مدفون.

## قابلیت‌های کلیدی

- **نقشه و پیمایش:** ترسیم محدوده چندضلعی با محاسبه زنده مساحت و اعتبارسنجی هندسه، یادداشت‌های میدانی، آرشیوهای نسخه‌بندی‌شده با درون‌ریزی/برون‌بری
- **داده Sentinel-2:** جست‌وجوی کاتالوگ Copernicus با فیلتر زمان و پوشش ابر، پردازش چندزمانه پیکسل‌های واقعی، ماسک‌گذاری ابر SCL
- **پردازش عمیق:** آمار مقاوم چندزمانه (Median، MAD، Theil–Sen)، Robust PCA / Autoencoder، موتور کالیبره CPF-lite با روندزدایی مقاوم، سفیدسازی کوواریانس، سوروگایت فاز-تصادفی و p-value کانفورمال
- **کاشی‌کاری بومی ۱۰ متر** روی گرید native سنتینل-۲ با تایل‌های ≤۵۱۲ پیکسل و هاله ۲۴ پیکسل
- **تحلیل DEM:** ارتفاع، شیب، ناهمواری و شاخص‌های جهت گرادیان
- **خروجی:** GeoJSON با WGS84، GeoTIFF، PNG و منشأ داده — قابل انتقال به QGIS
- **خودآزمون:** selftest انتها-به-انتها روی داده ترکیبی قطعی با علامت `synthetic:true`؛ کالیبراسیون اندازه‌گیری‌شده مثبت‌کاذب را از ~۶۹٪ به ~۳٪ کاهش داده است

## معماری و اجرا

```text
Android (Kotlin/Compose/MapLibre)  →  FastAPI  →  Copernicus + DEM  →  تحلیل چندزمانه  →  GeoJSON/GeoTIFF/PNG
```

بک‌اند:

```bash
cd backend
python -m venv .venv && source .venv/bin/activate
python -m pip install -e ".[dev]"
uvicorn subsurface_api.main:app --reload
```

اندروید:

```bash
cd android && ./gradlew assembleDebug
```

مستندات بیشتر: [پردازش عمیق](docs/DEEP-PROCESSING.md) · [پروژه‌های پیمایش](docs/SURVEY-PROJECTS.md) · [شروع سریع فارسی](docs/QUICKSTART-FA.md) · [گزارش v1.3.0](docs/UPDATE-REPORT-v1.3.0.md)

## مجوز

MIT — فایل LICENSE مخزن. مجوز داده‌های سرویس‌های بیرونی تابع شرایط همان ارائه‌دهنده است.

---

**SaliSurf-X — تحلیل مکانی با منشأ داده روشن و ادعاهای قابل دفاع.** · [SaliSalvia](https://github.com/SaliSalvia)

</div>
