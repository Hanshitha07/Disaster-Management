# ASTRA — Adaptive Situational Tracking & Rescue Assistance

**Tagline:** *Every Signal Matters. Every Life Counts.*

ASTRA is a native Android (Kotlin + Jetpack Compose) disaster-response and emergency coordination platform connecting citizens in distress with verified rescue teams, verified safe shelters, real-time Copernicus satellite intelligence, and multi-device Cloud Firestore synchronization.

## Architecture Overview
- **Authentication:** Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) + Firebase Auth.
- **Real-Time Database:** Cloud Firestore using provisioned database `ai-studio-android-astra-8b6313e2-38a0-4018-b642-49e052519195` (`R.string.firestore_database_id`), strictly enforced by `firestore.rules`.
- **Offline Queue:** Room database (`AstraLocalDatabase`) stores local SOS drafts/queues during connectivity loss and syncs once online and signed in.
- **Bandwidth-Adaptive UI:** `NetworkMonitor` dynamically shifts between `OFFLINE`, `LOW_BANDWIDTH` (tile-free vector map, compact SOS, SMS `smsto:` fallback), `MEDIUM_BANDWIDTH`, and `HIGH_BANDWIDTH` (full OpenStreetMap raster tiles + satellite quicklook previews).
- **Location Services:** `FusedLocationProviderClient` captures live GPS coordinates and accuracy (`±m`), with explicit citizen/team opt-in for foreground live sharing.
- **ASTRA Earth Intelligence:** Live `POST https://stac.dataspace.copernicus.eu/v1/search` queries for Sentinel-2 L2A (Optical) and Sentinel-1 GRD (SAR) observations, supporting Mode A (Optical), Mode B (SAR), and Mode C (Optical + SAR Fusion) with honest `INSUFFICIENT_DATA` / cloud / temporal-mismatch warnings.
- **Gemini AI Assistance:** Firebase AI Logic (`Firebase.ai` with `configureAppCheck` initialized in `MainActivity`) provides tactical SOS summarization and citizen photo hazard analysis when online.
- **Multilingual UI:** Instant English (`en`), Telugu (`te`), and Hindi (`hi`) switching preserving in-progress SOS wizard state.
- **Reporting:** Android `PdfDocument` + `FileProvider` exports 9 live Firestore operational reports.

## Two-Phone Testing Guide
1. **Admin Setup (`killihanshitha7@gmail.com`):** Sign in with Google on Phone 2 (or Admin device) -> open **Admin Governance** -> create a Jurisdiction bounding box covering your test coordinates.
2. **Rescue Team Approval (Phone 2):** Sign in with Google -> choose **RESCUE TEAM** -> submit team registration -> approve the team from Admin Governance and assign it to the Jurisdiction.
3. **Citizen SOS (Phone 1):** Sign in with Google (or prepare offline & sync) -> choose **CITIZEN** -> tap **SEND EMERGENCY SOS** -> complete steps A–G (with live GPS) -> transmit.
4. **Live Two-Way Sync:** Phone 2 immediately receives the prioritized SOS in its **Inbox**, can **Accept**, **Dispatch** (confirming dispatch checkbox), update en-route/arrived stages, chat live via **Case Chat**, run **Copernicus Earth Intelligence**, and close the case while Phone 1 observes all 12 stages live.

## Optional `.env` Credentials
Firebase Auth, Firestore, App Check, and Gemini AI require **no** manual API keys. Optional enhancements documented in `.env.example`:
- `COPERNICUS_CLIENT_ID` / `COPERNICUS_CLIENT_SECRET`: Required only for protected GeoTIFF/pixel downloads (public STAC discovery works out of the box).
- `MAPS_API_KEY`: Optional Google Maps key (OpenStreetMap + Haversine routing fallback works out of the box).
- `SMS_GATEWAY_URL`: Optional SMS webhook (native `smsto:` intent works out of the box).

## Web PWA
The separate React/Vite PWA is in [`web/`](./web/README.md). From that directory, copy `.env.example` to `.env`, configure Firebase and backend credentials, then run `npm ci` and `npm run build`.
