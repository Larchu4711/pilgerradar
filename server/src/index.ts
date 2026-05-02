// ============================================================
//  PilgerRadar – Backend Server  v1.0.0
//  Node.js + TypeScript + Socket.io
//  In-Memory Storage with optional Redis fallback
//  Autor: Lars Blanckenhorn  –  Desarrollado en Fisterra
// ============================================================

import express, { Request, Response, NextFunction } from "express";
import { createServer } from "http";
import { Server, Socket } from "socket.io";
import cors from "cors";
import helmet from "helmet";
import compression from "compression";
import * as winston from "winston";
import * as dotenv from "dotenv";

dotenv.config();

// ─── Logger ───────────────────────────────────────────────────────────────────

const logger = winston.createLogger({
  level: process.env.LOG_LEVEL || "info",
  format: winston.format.combine(
    winston.format.timestamp(),
    winston.format.json()
  ),
  transports: [new winston.transports.Console()],
});

// ─── Constants ────────────────────────────────────────────────────────────────

const PORT           = parseInt(process.env.PORT || "3000", 10);
const STALE_TIMEOUT  = 10 * 60 * 1000;  // 10 minutes
const CLEANUP_INTERVAL = 60 * 1000;     // 60 seconds
const CHAT_HISTORY   = 50;
const NEARBY_RADIUS_KM = 5.0;
const VERSION        = "1.0.0";

// ─── Camino Routes ────────────────────────────────────────────────────────────

const ROUTES = [
  { id: "frances",   nameDE: "Camino Francés",    lengthKm: 800,  emoji: "⭐" },
  { id: "portugues", nameDE: "Camino Portugués",   lengthKm: 240,  emoji: "🌊" },
  { id: "norte",     nameDE: "Camino del Norte",   lengthKm: 825,  emoji: "🌊" },
  { id: "primitivo", nameDE: "Camino Primitivo",   lengthKm: 320,  emoji: "🌲" },
  { id: "plata",     nameDE: "Via de la Plata",    lengthKm: 1000, emoji: "🏺" },
  { id: "ingles",    nameDE: "Camino Inglés",      lengthKm: 120,  emoji: "⛵" },
  { id: "fisterra",  nameDE: "Weg nach Fisterra",  lengthKm: 90,   emoji: "🌅" },
];

// ─── Type Definitions ─────────────────────────────────────────────────────────

interface PilgrimData {
  socketId:    string;
  userId?:     string;
  displayName: string;
  lat:         number;
  lng:         number;
  bearing:     number;
  speed:       number;
  accuracy:    number;
  route:       string;
  emoji:       string;
  flag?:       string;
  isAnonymous: boolean;
  progress:    number;
  updatedAt:   number;
  joinedAt:    number;
}

interface ChatMessageData {
  id:         string;
  text:       string;
  sender:     string;
  flag?:      string;
  route:      string;
  lat?:       number;
  lng?:       number;
  timestamp:  number;
}

interface PoiCacheEntry {
  data:      any[];
  cachedAt:  number;
}

// ─── In-Memory Storage ────────────────────────────────────────────────────────

const pilgrims   = new Map<string, PilgrimData>();     // socketId → PilgrimData
const chatHistory = new Map<string, ChatMessageData[]>(); // routeId → messages
const poiCache   = new Map<string, PoiCacheEntry>();   // routeId → POIs

// Initialize chat history for each route
ROUTES.forEach(r => chatHistory.set(r.id, []));

// ─── Per-Socket Rate Limiter ───────────────────────────────────────────────────

interface RateLimitEntry {
  locationTs: number;
  chatTs:     number;
  sosTs:      number;
}

const rateLimits = new Map<string, RateLimitEntry>();

function checkRateLimit(
  socketId: string,
  type: "location" | "chat" | "sos"
): boolean {
  const now = Date.now();
  const limits: Record<string, number> = {
    location: 3_000,   // 1 per 3s
    chat:     2_000,   // 1 per 2s
    sos:    300_000,   // 1 per 5min
  };
  const entry = rateLimits.get(socketId) ?? { locationTs: 0, chatTs: 0, sosTs: 0 };
  const key = `${type}Ts` as keyof RateLimitEntry;
  if (now - entry[key] < limits[type]) return false;
  rateLimits.set(socketId, { ...entry, [key]: now });
  return true;
}

// ─── Helpers ──────────────────────────────────────────────────────────────────

function haversineKm(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const R = 6371;
  const dLat = ((lat2 - lat1) * Math.PI) / 180;
  const dLng = ((lng2 - lng1) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((lat1 * Math.PI) / 180) *
      Math.cos((lat2 * Math.PI) / 180) *
      Math.sin(dLng / 2) *
      Math.sin(dLng / 2);
  return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

/** Server-side position blur: round to nearest 0.005° (~500m) */
function blurPosition(lat: number, lng: number, blur: boolean): { lat: number; lng: number } {
  if (!blur) return { lat, lng };
  const step = 0.005;
  return {
    lat: Math.round(lat / step) * step,
    lng: Math.round(lng / step) * step,
  };
}

function publicPilgrim(p: PilgrimData): object {
  const pos = blurPosition(p.lat, p.lng, p.isAnonymous);
  return {
    socketId:    p.socketId,
    displayName: p.isAnonymous ? "Pilgrim" : p.displayName,
    lat:         pos.lat,
    lng:         pos.lng,
    bearing:     p.bearing,
    speed:       p.speed,
    accuracy:    p.accuracy,
    route:       p.route,
    emoji:       p.isAnonymous ? "🐚" : p.emoji,
    flag:        p.isAnonymous ? undefined : p.flag,
    isAnonymous: p.isAnonymous,
    progress:    p.progress,
    updatedAt:   p.updatedAt,
  };
}

function pilgrimsOnRoute(routeId: string): PilgrimData[] {
  return [...pilgrims.values()].filter(p => p.route === routeId);
}

// ─── Express Setup ────────────────────────────────────────────────────────────

const app  = express();
const http = createServer(app);

app.use(helmet({ contentSecurityPolicy: false }));
app.use(compression() as any);
app.use(cors({ origin: "*", methods: ["GET", "POST", "OPTIONS"] }));
app.use(express.json({ limit: "50kb" }));

// ─── REST Endpoints ───────────────────────────────────────────────────────────

// GET /health
app.get("/health", (_req: Request, res: Response) => {
  const counts: Record<string, number> = {};
  ROUTES.forEach(r => {
    counts[r.id] = pilgrimsOnRoute(r.id).length;
  });
  res.json({
    status:  "ok",
    version: VERSION,
    uptime:  Math.floor(process.uptime()),
    pilgrims: counts,
    total:   pilgrims.size,
  });
});

// GET /routes
app.get("/routes", (_req: Request, res: Response) => {
  const result = ROUTES.map(r => ({
    ...r,
    activeCount: pilgrimsOnRoute(r.id).length,
  }));
  res.json(result);
});

// GET /pilgrims/:route
app.get("/pilgrims/:route", (req: Request, res: Response) => {
  const { route } = req.params;
  const data = pilgrimsOnRoute(route).map(publicPilgrim);
  res.json(data);
});

// GET /chat/:route – last 50 messages
app.get("/chat/:route", (req: Request, res: Response) => {
  const msgs = chatHistory.get(req.params.route) ?? [];
  res.json(msgs.slice(-CHAT_HISTORY));
});

// POST /chat/:route – send chat message via REST (fallback)
app.post("/chat/:route", (req: Request, res: Response) => {
  const { route } = req.params;
  const { text, sender, flag } = req.body;
  if (!text || typeof text !== "string" || text.length > 500) {
    return res.status(400).json({ error: "Invalid message" });
  }
  const msg: ChatMessageData = {
    id:        `${Date.now()}-rest`,
    text:      text.trim().slice(0, 300),
    sender:    String(sender || "Pilgrim").slice(0, 50),
    flag:      flag ? String(flag).slice(0, 4) : undefined,
    route,
    timestamp: Date.now(),
  };
  const history = chatHistory.get(route) ?? [];
  history.push(msg);
  if (history.length > CHAT_HISTORY) history.splice(0, history.length - CHAT_HISTORY);
  chatHistory.set(route, history);
  io.to(`route:${route}`).emit("chat:broadcast", msg);
  res.status(201).json(msg);
});

// GET /pois/:route – Overpass proxy with 24h cache
app.get("/pois/:route", async (req: Request, res: Response) => {
  const { route } = req.params;
  const cached = poiCache.get(route);
  const maxAge = 24 * 60 * 60 * 1000;

  if (cached && Date.now() - cached.cachedAt < maxAge) {
    return res.json(cached.data);
  }

  try {
    const routeInfo = ROUTES.find(r => r.id === route);
    if (!routeInfo) return res.status(404).json({ error: "Route not found" });

    // Simple BBOX approximation per route
    const bboxes: Record<string, [number, number, number, number]> = {
      frances:   [42.5, -8.9, 43.5, -1.3],
      portugues: [41.1, -8.7, 42.9, -8.4],
      norte:     [43.1, -8.8, 43.5, -1.8],
      primitivo: [42.7, -8.6, 43.4, -5.8],
      plata:     [37.3, -8.0, 42.9, -5.5],
      ingles:    [43.0, -8.5, 43.5, -8.1],
      fisterra:  [42.8, -9.3, 42.9, -8.5],
    };

    const bbox = bboxes[route] ?? [42.0, -9.0, 43.5, -1.0];
    const query = `
      [out:json][timeout:25];
      (
        node["tourism"="hostel"](${bbox[0]},${bbox[1]},${bbox[2]},${bbox[3]});
        node["amenity"="drinking_water"](${bbox[0]},${bbox[1]},${bbox[2]},${bbox[3]});
        node["amenity"="cafe"](${bbox[0]},${bbox[1]},${bbox[2]},${bbox[3]});
        node["amenity"="pharmacy"](${bbox[0]},${bbox[1]},${bbox[2]},${bbox[3]});
        node["tourism"="viewpoint"](${bbox[0]},${bbox[1]},${bbox[2]},${bbox[3]});
      );
      out body 200;
    `;

    const resp = await fetch("https://overpass-api.de/api/interpreter", {
      method:  "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body:    `data=${encodeURIComponent(query)}`,
      signal:  AbortSignal.timeout(20_000),
    });

    if (!resp.ok) throw new Error(`Overpass HTTP ${resp.status}`);
    const json = await resp.json() as any;
    const pois = (json.elements ?? []).slice(0, 200).map((el: any) => ({
      id:   `osm-${el.id}`,
      name: el.tags?.name ?? el.tags?.amenity ?? el.tags?.tourism ?? "POI",
      type: mapOverpassType(el.tags),
      lat:  el.lat,
      lng:  el.lon,
    }));

    poiCache.set(route, { data: pois, cachedAt: Date.now() });
    res.json(pois);
  } catch (err: any) {
    logger.warn("Overpass fetch failed", { error: err.message });
    res.json(poiCache.get(route)?.data ?? []);
  }
});

function mapOverpassType(tags: any): string {
  if (!tags) return "ALBERGUE";
  if (tags.tourism === "hostel")           return "ALBERGUE";
  if (tags.amenity === "drinking_water")   return "WATER";
  if (tags.amenity === "cafe")             return "CAFE";
  if (tags.amenity === "pharmacy")         return "PHARMACY";
  if (tags.tourism === "viewpoint")        return "VIEWPOINT";
  if (tags.amenity === "shelter")          return "SHELTER";
  if (tags.amenity === "hospital")         return "HOSPITAL";
  return "ALBERGUE";
}

// ─── Socket.io Server ─────────────────────────────────────────────────────────

const io = new Server(http, {
  cors:           { origin: "*", methods: ["GET", "POST"] },
  transports:     ["websocket", "polling"],
  pingTimeout:    30_000,
  pingInterval:   10_000,
  connectTimeout: 15_000,
});

io.on("connection", (socket: Socket) => {
  logger.info("Client connected", { socketId: socket.id });
  rateLimits.set(socket.id, { locationTs: 0, chatTs: 0, sosTs: 0 });

  // ── radar:join ────────────────────────────────────────────────────────────
  socket.on("radar:join", (data: {
    displayName: string;
    route:       string;
    emoji?:      string;
    flag?:       string;
    isAnonymous: boolean;
    lat?:        number;
    lng?:        number;
  }) => {
    const route = ROUTES.find(r => r.id === data.route)?.id ?? "frances";
    socket.join(`route:${route}`);

    const pilgrim: PilgrimData = {
      socketId:    socket.id,
      displayName: String(data.displayName || "Pilgrim").slice(0, 50),
      lat:         data.lat ?? 42.88,
      lng:         data.lng ?? -8.54,
      bearing:     0,
      speed:       0,
      accuracy:    0,
      route,
      emoji:       String(data.emoji ?? "🐚"),
      flag:        data.flag ? String(data.flag).slice(0, 4) : undefined,
      isAnonymous: Boolean(data.isAnonymous),
      progress:    0,
      updatedAt:   Date.now(),
      joinedAt:    Date.now(),
    };
    pilgrims.set(socket.id, pilgrim);

    // Send snapshot of current pilgrims on route
    const snapshot = pilgrimsOnRoute(route).map(publicPilgrim);
    socket.emit("pilgrim:snapshot", { pilgrims: snapshot });

    // Notify others
    socket.to(`route:${route}`).emit("pilgrim:update", publicPilgrim(pilgrim));

    // Send recent chat history
    const history = (chatHistory.get(route) ?? []).slice(-20);
    socket.emit("chat:history", history);

    // Broadcast updated counts
    broadcastCounts();

    logger.info("Pilgrim joined", { socketId: socket.id, route, displayName: pilgrim.displayName });
  });

  // ── location:update ───────────────────────────────────────────────────────
  socket.on("location:update", (data: {
    lat:      number;
    lng:      number;
    bearing?: number;
    speed?:   number;
    accuracy?: number;
    progress?: number;
  }) => {
    if (!checkRateLimit(socket.id, "location")) return;
    const pilgrim = pilgrims.get(socket.id);
    if (!pilgrim) return;

    if (typeof data.lat !== "number" || typeof data.lng !== "number") return;
    if (Math.abs(data.lat) > 90 || Math.abs(data.lng) > 180) return;

    pilgrim.lat       = data.lat;
    pilgrim.lng       = data.lng;
    pilgrim.bearing   = Number(data.bearing ?? 0);
    pilgrim.speed     = Math.min(Number(data.speed ?? 0), 20);
    pilgrim.accuracy  = Number(data.accuracy ?? 0);
    pilgrim.progress  = Number(data.progress ?? 0);
    pilgrim.updatedAt = Date.now();

    pilgrims.set(socket.id, pilgrim);
    socket.to(`route:${pilgrim.route}`).emit("pilgrim:update", publicPilgrim(pilgrim));
  });

  // ── chat:send ─────────────────────────────────────────────────────────────
  socket.on("chat:send", (data: { text: string; sender?: string; flag?: string }) => {
    if (!checkRateLimit(socket.id, "chat")) return;
    const pilgrim = pilgrims.get(socket.id);
    if (!pilgrim) return;

    const text = String(data.text ?? "").trim().slice(0, 300);
    if (!text) return;

    const msg: ChatMessageData = {
      id:        `${Date.now()}-${socket.id.slice(0, 6)}`,
      text,
      sender:    pilgrim.isAnonymous ? "Pilgrim" : pilgrim.displayName,
      flag:      pilgrim.flag,
      route:     pilgrim.route,
      lat:       pilgrim.lat,
      lng:       pilgrim.lng,
      timestamp: Date.now(),
    };

    const history = chatHistory.get(pilgrim.route) ?? [];
    history.push(msg);
    if (history.length > CHAT_HISTORY) history.splice(0, history.length - CHAT_HISTORY);
    chatHistory.set(pilgrim.route, history);

    io.to(`route:${pilgrim.route}`).emit("chat:broadcast", msg);
    logger.debug("Chat message", { route: pilgrim.route, text: text.slice(0, 30) });
  });

  // ── sos:trigger ───────────────────────────────────────────────────────────
  socket.on("sos:trigger", (data: { message?: string }) => {
    if (!checkRateLimit(socket.id, "sos")) {
      socket.emit("error", { message: "SOS rate limit: bitte warte 5 Minuten." });
      return;
    }
    const pilgrim = pilgrims.get(socket.id);
    if (!pilgrim) return;

    const sosPayload = {
      socketId: socket.id,
      sender:   pilgrim.displayName,
      lat:      pilgrim.lat,
      lng:      pilgrim.lng,
      route:    pilgrim.route,
      message:  String(data?.message ?? "Hilfe benötigt!").slice(0, 200),
      timestamp: Date.now(),
    };

    // Notify pilgrims within NEARBY_RADIUS_KM
    pilgrimsOnRoute(pilgrim.route).forEach(other => {
      if (other.socketId === socket.id) return;
      const dist = haversineKm(pilgrim.lat, pilgrim.lng, other.lat, other.lng);
      if (dist <= NEARBY_RADIUS_KM) {
        io.to(other.socketId).emit("sos:nearby", { ...sosPayload, distKm: dist });
      }
    });

    logger.warn("SOS triggered", { socketId: socket.id, route: pilgrim.route });
  });

  // ── radar:leave ───────────────────────────────────────────────────────────
  socket.on("radar:leave", () => {
    removePilgrim(socket);
  });

  // ── disconnect ────────────────────────────────────────────────────────────
  socket.on("disconnect", (reason: string) => {
    removePilgrim(socket);
    rateLimits.delete(socket.id);
    logger.info("Client disconnected", { socketId: socket.id, reason });
  });
});

function removePilgrim(socket: Socket): void {
  const pilgrim = pilgrims.get(socket.id);
  if (!pilgrim) return;
  pilgrims.delete(socket.id);
  io.to(`route:${pilgrim.route}`).emit("pilgrim:left", { socketId: socket.id });
  broadcastCounts();
}

// ─── Count Broadcast (every 30s) ──────────────────────────────────────────────

function broadcastCounts(): void {
  const counts: Record<string, number> = {};
  ROUTES.forEach(r => {
    counts[r.id] = pilgrimsOnRoute(r.id).length;
  });
  io.emit("pilgrim:count", counts);
}

setInterval(broadcastCounts, 30_000);

// ─── Cleanup Stale Pilgrims (every 60s) ───────────────────────────────────────

setInterval(() => {
  const now = Date.now();
  let removed = 0;
  pilgrims.forEach((p, socketId) => {
    if (now - p.updatedAt > STALE_TIMEOUT) {
      pilgrims.delete(socketId);
      io.to(`route:${p.route}`).emit("pilgrim:left", { socketId });
      removed++;
    }
  });
  if (removed > 0) {
    logger.info(`Cleanup: removed ${removed} stale pilgrims`);
    broadcastCounts();
  }
}, CLEANUP_INTERVAL);

// ─── Start Server ─────────────────────────────────────────────────────────────

http.listen(PORT, () => {
  logger.info(`PilgerRadar backend v${VERSION} listening`, { port: PORT });
  logger.info("Routes:", { routes: ROUTES.map(r => r.id) });
});

// ─── Graceful Shutdown ────────────────────────────────────────────────────────

function shutdown(signal: string): void {
  logger.info(`${signal} received – shutting down gracefully`);
  io.emit("server:shutdown", { message: "Server wird neu gestartet. Bitte kurz warten." });
  http.close(() => {
    logger.info("HTTP server closed");
    process.exit(0);
  });
  setTimeout(() => process.exit(1), 10_000);
}

process.on("SIGTERM", () => shutdown("SIGTERM"));
process.on("SIGINT",  () => shutdown("SIGINT"));

export { app, http, io };
