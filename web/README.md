# ASTRA — Resilient Situational Awareness & Disaster Response PWA

ASTRA is a mobile-first, offline-resilient Progressive Web Application (PWA) built for low-bandwidth disaster response, connecting citizens (including elderly, rural, and low-literacy users) with verified rescue teams in real time via Firebase.

## Environment Variables

Copy `.env.example` to `.env` and fill in your values:

| Variable | Required | Scope | Purpose |
| --- | --- | --- | --- |
| `VITE_FIREBASE_API_KEY` | Yes | Frontend | Firebase Web App API Key |
| `VITE_FIREBASE_AUTH_DOMAIN` | Yes | Frontend | Firebase Auth domain |
| `VITE_FIREBASE_PROJECT_ID` | Yes | Frontend | Firebase Project ID |
| `VITE_FIREBASE_STORAGE_BUCKET` | Yes | Frontend | Firebase Cloud Storage bucket |
| `VITE_FIREBASE_MESSAGING_SENDER_ID` | Yes | Frontend | Firebase Messaging sender ID |
| `VITE_FIREBASE_APP_ID` | Yes | Frontend | Firebase Web App ID |
| `VITE_FIREBASE_MEASUREMENT_ID` | Optional | Frontend | Firebase Analytics ID |
| `VITE_DEFAULT_HELPLINE_NUMBER` | Yes | Frontend | Default helpline phone number (`112`) for offline `sms:` SOS fallback |
| `VITE_OSRM_BASE_URL` | Optional | Frontend | Defaults to `https://router.project-osrm.org` |
| `VITE_FIREBASE_VAPID_KEY` | Optional | Frontend | Web Push VAPID key for Firebase Cloud Messaging |
| `GEMINI_API_KEY` | Yes | **Backend Only** | Server-side Gemini API key (NEVER prefixed with `VITE_`) |
| `GEMINI_MODEL` | Optional | **Backend Only** | Defaults to `gemini-3.5-flash-lite` |
| `TEAM_ACCESS_CODE` | Yes | **Backend Only** | Server-side rescue team access code validated via `/api/verify-team-code` |
| `FIREBASE_ADMIN_PROJECT_ID` | Yes | **Backend Only** | Firebase project used by the trusted rescue-account provisioning endpoint |
| `GOOGLE_APPLICATION_CREDENTIALS` | Yes | **Backend Only** | Path to service-account credentials; never commit the credential file |
| `COPERNICUS_CLIENT_ID` | Optional | **Backend Only** | Optional Copernicus Data Space OAuth client ID |
| `COPERNICUS_CLIENT_SECRET` | Optional | **Backend Only** | Optional Copernicus Data Space OAuth client secret |

## Firebase Console Prerequisites

In your Firebase project (`astra-2245a`):
1. **Authentication → Sign-in method**: Enable **Anonymous** and **Email/Password**.
2. **Cloud Firestore**: Create database, then deploy `firestore.rules` and `firestore.indexes.json`.
3. **Cloud Storage**: Enable Storage, then deploy `storage.rules`.
4. Configure server-side Firebase Admin credentials and `TEAM_ACCESS_CODE`. Rescue accounts and new teams are provisioned by the backend; team members joining existing teams start as field responders.

## Running & Deploying Over HTTPS

Use Node.js `24.12.0` or newer for the backend server.

### Development
```bash
npm install
npm run dev
```

### Production Build + Backend Server
```bash
npm run build
npm start
```

### Exposing Over HTTPS for Two-Phone Mobile Testing
Mobile browsers require HTTPS for Geolocation, Microphone, Camera/Torch, Wake Lock, and PWA Installation:
- **Option A (Cloudflare Tunnel)**: `cloudflared tunnel --url http://localhost:5173`
- **Option B (ngrok)**: `ngrok http 5173`
- **Option C (AI Studio / Cloud Run)**: Deploy `npm run build` + `npm start` with `GEMINI_API_KEY` and `TEAM_ACCESS_CODE` set as server environment secrets.

## Two-Phone End-to-End Test Script

1. **Phone 2 (Rescue Team)**:
   - Open the HTTPS URL → pick language → tap **RESCUE TEAM** → **Register Team**.
   - Enter your `TEAM_ACCESS_CODE`, team details, tap the map near your location, set radius (`15 km`), and submit.
2. **Phone 1 (Citizen)**:
   - Open the HTTPS URL → pick **తెలుగు** (or **English** / **हिन्दी** / **தமிழ்** / Gemini-translated script) → tap **CITIZEN** → **Save & Enter App**.
   - Test **Read aloud** and **Speak answer** voice controls.
   - Tap **SOS — NEED HELP**, complete the 4 steps, verify GPS accuracy, and tap **SEND SOS NOW**.
3. **Real-Time Two-Way Sync (Stages 3 & 4)**:
   - On **Phone 2**, verify the new SOS banner + alert sound/vibration fires within seconds, sorted by Priority Score.
   - Open the SOS → tap **Accept SOS** → check **Rescue team sent** (with ETA) → verify **Phone 1** updates live (`Accepted` → `Help on the Way` + ETA + `"Team is X km away"`).
   - Send a quick-reply message from Phone 2 and confirm Phone 1 receives it live.
   - Move with Phone 1 (>20 m) and watch the citizen marker move on Phone 2's map.
4. **Offline Queue Distinction (Stage 2)**:
   - Put Phone 1 in Airplane Mode → network badge switches to **Offline Mode**.
   - Submit an SOS → verify it appears under **Queued Offline — Waiting for Signal** (`NOT SENT YET • QUEUED`), distinct from submitted reports, and test **Send as SMS instead**.
   - Turn Airplane Mode off → verify auto-sync moves it into **Your Submitted SOS Reports** and delivers it to Phone 2.
5. **Community, Satellite & Reports (Stages 5–7)**:
   - On Phone 2, add a Safe Place + Danger Zone and send a Broadcast Alert → verify Phone 1 receives the translated alert & Safe Place.
   - On Phone 1, submit a Missing Person report (with compressed photo on GOOD network) → update status to `SEARCHING` / `FOUND_ALIVE` on Phone 2 and verify live status on Phone 1.
   - On Phone 2, open **Satellite Fusion** → **Fetch Real Scenes & Fuse** and **Scan Silent Zones (OSM)**.
   - Open **Reports** → generate **Gemini SitRep**, export CSV, and test **Print / PDF**.
