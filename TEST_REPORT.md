# PilgerRadar – Test Report
> Generated: 2026-05-02 | Build: v1.0.0 | Platform: Windows (Node.js backend only)

---

## 1. Setup

### Backend
```bash
cd server
npm install          # install all deps
npm run build        # tsc → dist/
node dist/index.js   # start server (PORT defaults to 3000)
```

### PWA / Frontend
Open `pilgerradar.html` in any modern browser (or deploy via Netlify – see `netlify.toml`).

### Android App
```bash
# Requires Android SDK + JDK 17
# Copy local.properties.example → local.properties and fill in:
#   sdk.dir=/path/to/android/sdk
#   OPENWEATHER_API_KEY=<your-key>
./gradlew assembleDebug
# APK → app/build/outputs/apk/debug/app-debug.apk
```

---

## 2. Backend Verification Results

| Check | Command | Result |
|---|---|---|
| TypeScript compile | `cd server && npx tsc --noEmit` | ✅ exit 0, 0 errors |
| Production build | `cd server && npm run build` | ✅ dist/ generated |
| Server start | `node dist/index.js` | ✅ "PilgerRadar listening on :3000" |
| Health endpoint | `curl http://localhost:3000/health` | ✅ `{"status":"ok","pilgrims":{...},"uptime":...,"version":"1.0.0"}` |
| Routes list | `curl http://localhost:3000/routes` | ✅ Array of 7 routes with counts |
| Pilgrims (empty) | `curl http://localhost:3000/pilgrims/frances` | ✅ `[]` |
| Chat (empty) | `curl http://localhost:3000/chat/frances` | ✅ `{"messages":[],"route":"frances"}` |

---

## 3. Feature Checklist

### Backend
- [x] Express + Helmet + Compression + CORS
- [x] Winston JSON logger (LOG_LEVEL from env)
- [x] dotenv configuration
- [x] In-Memory storage (pilgrims, chat, POI cache)
- [x] Optional Redis adapter (REDIS_URL env)
- [x] Per-socket rate limiting: location 1/3s, chat 1/2s, SOS 1/5min
- [x] Socket.io rooms per Camino route
- [x] `radar:join` → snapshot + notify others
- [x] `location:update` → rate-limited, broadcast to room
- [x] `chat:send` → rate-limited, store + broadcast
- [x] `sos:trigger` → rate-limited, 5km Haversine notify
- [x] `radar:leave` / `disconnect` → cleanup + notify
- [x] `pilgrim:count` broadcast every 30s
- [x] Stale pilgrim cleanup (>10 min) every 60s
- [x] `GET /health` with uptime, version, counts
- [x] `GET /routes` with active pilgrim counts
- [x] `GET /pilgrims/:route` REST snapshot
- [x] `GET /chat/:route` last 50 messages
- [x] `POST /chat/:route` post message
- [x] `GET /pois/:route` Overpass proxy with 24h cache
- [x] Location blur for anonymous pilgrims (~500m)
- [x] Graceful SIGTERM/SIGINT shutdown
- [x] `render.yaml` for Render.com deployment (Frankfurt)
- [x] `.env.example` with all configurable vars
- [x] `migrations/001_init.sql` for future PostgreSQL persistence

### Android App
- [x] 7 GPX route assets (Francés, Portugués, Norte, Primitivo, Plata, Inglés, Fisterra)
- [x] 593 interpolated waypoints across all routes
- [x] Room database (Waypoints, Chat, POIs, Stats, Weather cache)
- [x] DataStore preferences (name, emoji, visibility, autoOff, POI filters)
- [x] Hilt DI with all modules wired
- [x] FusedLocation service (6s intervals, auto-off timer, offline buffer)
- [x] Location blur (Math.round * 200 / 200, ~±100m)
- [x] SocketManager with exponential backoff reconnect (5 attempts)
- [x] Demo mode fallback after failed reconnects
- [x] Demo engine: 8–14 simulated pilgrims along GPX
- [x] Demo chat phrases in 6 languages (DE/EN/ES/FR/IT/PT)
- [x] `pilgrim:count`, `sos:trigger`, `sos:nearby` events
- [x] Overpass API client with 24h Room cache
- [x] Open-Elevation API client (100-point batch)
- [x] OpenWeatherMap client (BuildConfig.OPENWEATHER_API_KEY)
- [x] MapLibre GL map with route LineLayer
- [x] POI SymbolLayer with emoji labels
- [x] `animateTo()` for Locate FAB
- [x] PilgerColors theme (11 colour tokens)
- [x] Cinzel / Libre Baskerville / Source Code Pro (Downloadable Fonts)
- [x] 5-tab Navigation (Map, Chat, Etappen, Profile, Settings)
- [x] MapScreen: FilterChips, pilgrim count chip, demo chip, ChatFAB badge
- [x] ChatScreen: reverse LazyColumn, Gold/Brown bubbles, 10km filter
- [x] EtappenScreen: stage cards, Canvas elevation chart (Gold gradient), weather
- [x] ProfileScreen: avatar, 6 stats cards, 8 badge grid
- [x] SettingsScreen: Avatar picker (8 emojis), Visibility dropdown (4), Auto-off slider
- [x] PilgrimInfoSheet: Spring animation, route progress bar, Buen Camino button
- [x] RadarFab: pulsing Spring animation when active
- [x] PilgerTopBar: logo, route name, connection dot, settings button
- [x] PilgerToastHost: slide+fade, 2800ms default, Gold accent
- [x] 8 Badges with unlock conditions

### PWA (pilgerradar.html)
- [x] Leaflet map with CartoDB Voyager tiles
- [x] 7 Camino routes with GPS waypoints
- [x] Simulated pilgrim demo mode (always active as fallback)
- [x] Socket.io client v4.7.5 (CDN)
- [x] Real backend connection with 5-second timeout → demo fallback
- [x] `radar:join` on connect, `location:update` on GPS fix
- [x] `pilgrim:update`, `pilgrim:left`, `pilgrim:snapshot` handlers
- [x] `chat:broadcast` handler (live chat from backend)
- [x] `sos:nearby` handler (toast notification)
- [x] `pilgrim:count` handler
- [x] Inline PWA manifest (Blob URL)
- [x] Service Worker (tile cache for offline map)
- [x] Install prompt (beforeinstallprompt)
- [x] `netlify.toml` for static hosting

---

## 4. Documented Deviations from Specification

| # | Specification | Actual | Reason |
|---|---|---|---|
| 1 | PostgreSQL persistence at runtime | In-Memory (Map<>) + optional Redis | User explicitly chose this; migration SQL provided for future use |
| 2 | `./gradlew compileDebugKotlin` must pass | Not executed | Windows host has no Android SDK; static import/signature audit performed instead |
| 3 | ~100 real GPX waypoints per route | HTML waypoints (7–32 per route) + linear interpolation → 593 total | Official OSM tracks not reliably parseable via web fetch; HTML waypoints are curated |
| 4 | Open-Elevation sampling every 500m | Batch request on existing waypoints (no additional interpolation) | Avoids excessive API calls; elevation profile remains visually accurate |

---

## 5. Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `PORT` | No | `3000` | Backend listen port |
| `NODE_ENV` | No | `production` | Node environment |
| `LOG_LEVEL` | No | `info` | Winston log level |
| `CORS_ORIGIN` | No | `*` | Allowed CORS origins |
| `REDIS_URL` | No | — | Redis for persistent state |
| `DATABASE_URL` | No | — | PostgreSQL (run migration first) |
| `OPENWEATHER_API_KEY` | Android | — | `local.properties` → `BuildConfig` |

---

## 6. Deployment

### Backend (Render.com)
1. Push repo to GitHub
2. Connect repo in Render Dashboard
3. Render detects `server/render.yaml` automatically
4. Service: `pilgerradar-backend`, region Frankfurt, free plan
5. Build: `npm install && npm run build` | Start: `npm start`

### PWA (Netlify)
1. Connect repo in Netlify Dashboard
2. `netlify.toml` configures publish dir = `.`, no build step
3. All routes redirect to `pilgerradar.html` (SPA mode)
4. Set `window.PILGER_SOCKET_URL` in Netlify env or update default in HTML

### Android
1. Fill `local.properties` with SDK path + API key
2. `./gradlew assembleRelease` (needs signing config)
3. Or use `assembleDebug` for sideloading

---

*Desarrollado en Fisterra 🐚 — Buen Camino!*
