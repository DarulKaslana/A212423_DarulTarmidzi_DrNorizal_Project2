# A212423_DarulTarmidzi_DrNorizal_Project2 — LaluanUKM

**TM2213 Mobile Programming — Project 2: Advanced Data, APIs, & Sensor Integration**

- **Student:** Muhammad Darul Tarmidzi bin Zukefley (`A212423`)
- **Programme:** Computer Science (FTSM, UKM)
- **Instructor:** Dr. Norizal
- **App Name:** LaluanUKM
- **SDG Theme:** **SDG 11 — Sustainable Cities and Communities**
- **e-Portfolio:** [https://darulkaslana.github.io/](https://darulkaslana.github.io/)

---

## Project Description

**LaluanUKM** is a Jetpack Compose Android application designed for Universiti Kebangsaan Malaysia (UKM) Bangi commuters to encourage sustainable, low-carbon campus travel aligned with **SDG 11 (Sustainable Cities and Communities)**.

Building on Project 1, Project 2 upgrades LaluanUKM into an **8-screen**, fully connected, offline-persistent, and hardware-aware mobile application integrating all four required technical pillars: **Room Database**, **Firebase Firestore**, **Retrofit REST API**, and **On-Device Hardware Sensors (GPS & Accelerometer)**.

---

## Feature List (8 Screens & 4 Technical Pillars)

### Four Technical Pillars
1. **Local Persistence (Room Database + KSP):**
   - [`TicketEntity`](app/src/main/java/com/example/a212423/data/TicketEntity.kt), [`TicketDao`](app/src/main/java/com/example/a212423/data/TicketDao.kt), [`AppDatabase`](app/src/main/java/com/example/a212423/data/AppDatabase.kt), and [`OfflineTicketRepository`](app/src/main/java/com/example/a212423/data/TicketRepository.kt).
   - Permanently saves transit passes and cumulative CO₂ savings offline in SQLite via Room (`laluan_ukm_room_db`).
2. **Cloud Integration (Firebase Firestore + Anonymous Auth):**
   - [`FirebaseService`](app/src/main/java/com/example/a212423/data/FirebaseService.kt) and prototype [`firestore.rules`](firestore.rules).
   - Real-time community feed (`community_transit_posts`) with `addSnapshotListener`, pass sharing, live bus crowd level reporting (`Low Crowd`, `Moderate`, `Crowded`), and owner delete support.
3. **Data from the Internet (Retrofit REST API — Open-Meteo):**
   - [`TransitApiService.kt`](app/src/main/java/com/example/a212423/data/TransitApiService.kt).
   - Fetches live UKM Bangi temperature, humidity, wind speed, rain probability, and Air Quality (US AQI, PM2.5, PM10) from the free public **Open-Meteo Weather & Air Quality APIs** (no API key required) using the user's GPS coordinates, and generates smart SDG 11 commute recommendations.
4. **Hardware Sensors (GPS Location & Accelerometer):**
   - [`SensorScreen.kt`](app/src/main/java/com/example/a212423/ui/screens/SensorScreen.kt) and [`CampusStop.kt`](app/src/main/java/com/example/a212423/data/CampusStop.kt).
   - Uses Google Play Services **`FusedLocationProviderClient`** (with runtime location permissions) to detect live device GPS coordinates, rank nearby UKM campus bus stops using the Haversine formula, and auto-populate the Trip Planner.
   - Uses Android **`SensorManager` (`Sensor.TYPE_ACCELEROMETER`)** with Compose `DisposableEffect` lifecycle cleanup to read live X/Y/Z telemetry and detect commuter motion state (`Stationary`, `Walking`, `On Moving Bus`).

### 8 Navigation Screens
1. **Home Dashboard (`HOME`):** SDG 11 overview, cumulative Room CO₂ saved, live Open-Meteo weather/AQI pill, quick navigation hub, saved Room passes, and Bas UKM route cards.
2. **Trip Planner Form (`PLANNER`):** Passenger, origin/destination (auto-fillable from GPS), transit mode selector, distance, student discount, and Room DB save action.
3. **Fare & CO₂ Calculator (`CALCULATOR`):** Real-time student fare breakdown and SDG 11 carbon emission savings.
4. **Campus Route Details (`ROUTE_DETAIL`):** Bas UKM Route T01 details, driver/bus info, frequency, and full stop itinerary.
5. **Saved Passes (`SUMMARY`):** Offline Room Database ticket history with delete, Android share intent, and one-tap **Share to Cloud Feed**.
6. **Live Weather & Air Quality (`LIVE_API`):** Real-time Open-Meteo weather metrics, US AQI / PM2.5 / PM10 readings, and SDG 11 commute advice.
7. **GPS & Motion Sensors (`GPS_SENSOR`):** Live hardware GPS check-in, nearest UKM bus stops list, and live Accelerometer motion detector.
8. **Community Cloud Feed (`CLOUD_FEED`):** Real-time Firebase Firestore feed of shared UKM eco-commutes and total community CO₂ saved.

---

## Setup Instructions

### 1. Clone & Open in Android Studio
```bash
git clone https://github.com/DarulKaslana/A212423_DarulTarmidzi_DrNorizal_Project2.git
```
Open the project folder in **Android Studio** (Arctic Fox / Otter or newer with JDK 11+), let Gradle sync, and click **Run**.

### 2. Enable Live Firebase Firestore (Optional — App Builds & Runs Even Before This Step)
The app safely detects whether `app/google-services.json` is present. To connect your live Cloud Firestore database:
1. Go to the [Firebase Console](https://console.firebase.google.com/) and create a new project (e.g., `laluan-ukm-a212423`).
2. Add an **Android app** with package name `com.example.a212423`, download **`google-services.json`**, and place it in:
   ```
   app/google-services.json
   ```
3. In Firebase Console:
   - Enable **Authentication → Sign-in method → Anonymous**.
   - Enable **Firestore Database → Create database** (Standard / Production mode), then paste the prototype rules from [`firestore.rules`](firestore.rules) into the **Rules** tab and publish.
4. Sync Gradle and run the app — `app/build.gradle.kts` automatically activates the `com.google.gms.google-services` plugin once `app/google-services.json` is present.

---

## Tech Stack
- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3
- **Architecture:** MVVM (`ViewModel` + `StateFlow`), Navigation Compose, Repository Pattern
- **Local Persistence:** Room Database (`2.8.5`) with KSP
- **Cloud Database:** Firebase Cloud Firestore & Firebase Anonymous Auth
- **Networking:** Retrofit 2 (`2.11.0`) + Gson Converter + Open-Meteo REST APIs
- **Sensors:** Google Play Services `FusedLocationProviderClient` (GPS) + Android `SensorManager` (Accelerometer)
