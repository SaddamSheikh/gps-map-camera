# GPS Map Camera

<p align="center">
  <img src="app/src/main/res/drawable/gps_map_camera_logo.jpg" alt="GPS Map Camera Logo" width="120" />
</p>

A native Android application built with **Kotlin** and **Jetpack Compose (Material 3)** that replicates the classic GPS Map Camera photo stamp using **100% free open-source mapping and geocoding services** (zero paid API keys or Google Cloud billing required), with full manual editing for every field and visual property.

---

## Features

- **Photo Picker & EXIF Auto-Read:** Select any photo via Android's `PickVisualMedia` without broad storage permissions. Automatically reads existing EXIF GPS coordinates and `DateTimeOriginal` (falling back to the current time).
- **Interactive Satellite Map Picker:**
  - Powered by **OSMdroid** with **Esri World Imagery** satellite tiles, plus **Hybrid (Satellite + Labels)** and **Standard Street (OSM)** tile layers.
  - Built-in **Nominatim Forward Geocoding** search bar to jump to any city, village, or landmark.
  - Smooth pan/zoom under a centered red pin with automatic reverse geocoding, offline Plus Code generation, and country flag detection.
- **Full "Edit Everything" Control Panel:**
  - Edit Header Title, Country Flag / 2-letter ISO code (`IN` → `🇮🇳`), Plus Code, Full Address, Latitude & Longitude (with optional address lock), Date/Time/Timezone (Material 3 `DatePicker` & `TimePicker` + raw text override), Note line, and Top-Right Branding Badge.
  - Customize Map Thumbnail zoom, attribution (`Google` / `Satellite` / `Custom` / `Hidden`), Stamp Scale (`70%`–`130%`), Card Opacity (`0%`–`100%`), Corner Radius, and Top/Bottom placement.
- **Saved Locations:** Save frequently used locations with custom nicknames and tap any saved entry to immediately apply its stamp details and satellite map thumbnail.
- **High-Resolution Export:** Renders the stamp onto a full-resolution `Bitmap` via `android.graphics.Canvas` and `StaticLayout` (matching the live Compose preview 1:1), saves the JPEG to `Pictures/GPSMapCamera`, and writes the final GPS coordinates and timestamp into EXIF tags.

---

## Screenshots

| Photo Stamp Preview | Interactive Satellite Map | Edit Stamp Details |
| :---: | :---: | :---: |
| <img src="screenshots/1_preview.png" width="240" /> | <img src="screenshots/2_satellite_map.png" width="240" /> | <img src="screenshots/3_edit_stamp.png" width="240" /> |

---

## Tech Stack (Zero API Keys)

- **UI:** Kotlin, Jetpack Compose, Material 3, MVVM (`StateFlow`)
- **Maps:** `org.osmdroid:osmdroid-android` + Esri World Imagery & OSM Mapnik
- **Geocoding:** OpenStreetMap Nominatim (`/search` & `/reverse`) via OkHttp
- **Plus Codes (Offline):** `com.google.openlocationcode:openlocationcode`
- **Image & EXIF:** `android.graphics.Canvas`, `StaticLayout`, `androidx.exifinterface:exifinterface`, `MediaStore`

---

## Download & Build

- **APK:** Download the latest signed `app-release.apk` from the [Releases](https://github.com/SaddamSheikh/gps-map-camera/releases) page.
- **Build from source:**
  ```bash
  ./gradlew assembleRelease
  ```
