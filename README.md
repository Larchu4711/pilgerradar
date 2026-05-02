# 🐚 PilgerRadar – Android App

Echtzeit-Standortfreigabe für Pilger auf dem Jakobsweg.

---

## Projektstruktur

```
PilgerRadar/
├── app/                          ← Android App (Kotlin / Jetpack Compose)
│   └── src/main/java/com/pilgerradar/
│       ├── data/model/           ← Datenmodelle (PilgerLocation, etc.)
│       ├── network/              ← SocketManager (Socket.io Client)
│       ├── service/              ← LocationTrackingService (Foreground)
│       ├── viewmodel/            ← RadarViewModel
│       ├── ui/
│       │   ├── screens/          ← MapScreen, ChatScreen, Settings, ...
│       │   ├── navigation/       ← NavGraph
│       │   └── theme/            ← Pilger-Farbschema (Gold / Grün)
│       └── di/                   ← Hilt-Module
│
└── server/                       ← Node.js Backend (TypeScript)
    └── src/index.ts              ← Socket.io Server + REST Health-Check
```

---

## Android App einrichten

### Voraussetzungen
- Android Studio Hedgehog (2023.1.1) oder neuer
- JDK 17
- Android SDK 35 (Android 15)
- Gerät / Emulator mit Android 8.0+ (API 26+)

### Schritte

1. **Projekt in Android Studio öffnen**
   ```
   File → Open → PilgerRadar/
   ```

2. **Server-URL setzen** in `app/build.gradle.kts`:
   ```kotlin
   // Emulator → localhost:
   buildConfigField("String", "SOCKET_URL", "\"http://10.0.2.2:3000\"")
   
   // Echtes Gerät im selben WLAN:
   buildConfigField("String", "SOCKET_URL", "\"http://192.168.x.x:3000\"")
   ```

3. **Sync & Build**
   ```
   Gradle → Sync Project with Gradle Files
   Run → Run 'app'
   ```

---

## Backend starten

```bash
cd server/
npm install
npm run dev        # Development mit Hot-Reload
```

### Produktion (Hostinger VPS)
```bash
npm run build
npm start
# → läuft auf Port 3000

# Mit PM2:
pm2 start dist/index.js --name pilgerradar
```

### Health Check
```
GET http://localhost:3000/health
→ { "status": "ok", "pilgrims": { "frances": 3, "portugues": 1 } }

GET http://localhost:3000/pilgrims/frances
→ [ { socketId, lat, lng, displayName, ... }, ... ]
```

---

## Kernkonzepte

### Location Flow
```
GPS (FusedLocationProvider)
  → LocationTrackingService (Foreground Service)
    → SocketManager.sendLocationUpdate()
      → Socket.io Server
        → broadcast an alle Pilger auf der Route
          → PilgerLocation-Pins auf der Karte
```

### Privacy
- `blur: true` → Koordinaten auf ~500m gerundet (3 Dezimalstellen)
- `isAnonymous: true` → kein Name übertragen
- Auto-Cleanup: Pilger ohne Update >10 Min. werden serverseitig entfernt
- Kein persistenter Standort-Log

### Routen
Alle Routen als separate Socket.io-Rooms:
- `frances` · `portugues` · `norte` · `primitivo` · `plata` · `ingles` · `fisterra`

---

## Nächste Schritte

- [ ] MapLibre GeoJSON Symbol Layer für Pilgerpins
- [ ] MBTiles Offline-Karten-Download
- [ ] GPX-Routen-Overlay auf Karte
- [ ] POI-Integration (Albergues, Cafés, Brunnen)
- [ ] Room DB für Offline-Wegpunkte
- [ ] FCM Push Notifications
- [ ] SOS-Button + Notfall-Benachrichtigung
- [ ] Etappenplaner mit Höhenprofil
- [ ] Google Play Release

---

## Buen Camino! 🐚

Entwickelt in Fisterra, Galicien – am Ende der Welt.
