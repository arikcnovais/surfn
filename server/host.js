#!/usr/bin/env bun
/* SURFN 2000 — self-host server + room signalling.
 *
 *   bun server/host.js                     # http://127.0.0.1:8080
 *   HOST=0.0.0.0 PORT=9000 bun server/host.js
 *   SURFN_PASSWORD=segredo bun server/host.js   # HTTP basic-auth gate
 *
 * The server is still a static host for the game. It also answers /ws with a
 * tiny room/signalling service: room codes, optional passwords, map settings,
 * and relaying WebRTC offers/answers/ICE. Game traffic itself goes peer-to-peer
 * over a DataChannel; the server never sees positions or scores.
 */
import { join, normalize } from 'node:path';
import { MAP_ORDER } from '../js/surf/maps.js';

const ROOT = normalize(join(import.meta.dir, '..'));
const HOST = process.env.HOST || '127.0.0.1';
const PORT = Number(process.env.PORT) || 8080;
const PASSWORD = process.env.SURFN_PASSWORD || '';
const REALM = 'SURFN 2000';
const MAX_PLAYERS = 4;
const ROOM_TTL = 2 * 60 * 60 * 1000;
const MAP_IDS = new Set(MAP_ORDER);

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.gif': 'image/gif',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.mp3': 'audio/mpeg',
  '.ogg': 'audio/ogg',
  '.wav': 'audio/wav',
  '.woff2': 'font/woff2',
  '.woff': 'font/woff',
  '.txt': 'text/plain; charset=utf-8',
  '.md': 'text/markdown; charset=utf-8',
};

function authOk(req) {
  if (!PASSWORD) return true;
  const header = req.headers.get('authorization') || '';
  if (!header.startsWith('Basic ')) return false;
  try {
    const raw = atob(header.slice(6));
    const pass = raw.slice(raw.indexOf(':') + 1);
    return pass === PASSWORD;
  } catch { return false; }
}

function resolvePath(pathname) {
  let rel = decodeURIComponent(pathname);
  if (rel === '/' || rel === '') rel = '/index.html';
  const clean = normalize(rel).replace(/^(\.\.(\/|\\|$))+/, '');
  if (clean.includes('\0')) return null;
  const abs = normalize(join(ROOT, clean));
  if (!abs.startsWith(ROOT)) return null;
  return abs;
}

/* ------------------------------------------------------------------ rooms */
let nextId = 1;
const rooms = new Map();

function id() {
  return (nextId++).toString(36) + Math.random().toString(36).slice(2, 7);
}

function code() {
  const alphabet = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  for (let attempt = 0; attempt < 80; attempt++) {
    let out = '';
    for (let i = 0; i < 5; i++) out += alphabet[Math.floor(Math.random() * alphabet.length)];
    if (!rooms.has(out)) return out;
  }
  return 'R' + Date.now().toString(36).slice(-4).toUpperCase();
}

function roomPayload(room, selfId) {
  return {
    type: 'room',
    selfId,
    code: room.code,
    hostId: room.hostId,
    max: MAX_PLAYERS,
    hasPassword: !!room.password,
    map: room.map,
    duration: room.duration,
    players: [...room.clients.values()].map(ws => ({
      id: ws.data.id, name: ws.data.name || 'Jogador', host: ws.data.id === room.hostId,
    })),
  };
}

function send(ws, message) {
  try {
    if (ws && ws.readyState === 1) ws.send(JSON.stringify(message));
  } catch { /* socket died between checks */ }
}

function broadcast(room, message) {
  if (!room) return;
  for (const ws of room.clients.values()) send(ws, message);
}

function roomBroadcast(room) {
  if (!room) return;
  for (const ws of room.clients.values()) send(ws, roomPayload(room, ws.data.id));
}

function leave(ws) {
  const roomCode = ws.data.room;
  if (!roomCode) return;
  const room = rooms.get(roomCode);
  ws.data.room = null;
  if (!room) return;
  const wasHost = ws.data.id === room.hostId;
  room.clients.delete(ws.data.id);
  if (wasHost) {
    for (const other of room.clients.values()) {
      other.data.room = null;
      send(other, { type: 'closed', reason: 'O host saiu da sala.' });
    }
    rooms.delete(roomCode);
    return;
  }
  if (room.clients.size === 0) {
    rooms.delete(roomCode);
    return;
  }
  broadcast(room, { type: 'peer-left', id: ws.data.id, name: ws.data.name || '' });
  roomBroadcast(room);
}

function validMap(map) {
  return typeof map === 'string' && MAP_IDS.has(map) ? map : 'fy_pool_day';
}

function clampDuration(n) {
  return Math.max(60, Math.min(600, Math.round(Number(n) || 180)));
}

function handle(ws, raw) {
  const now = Date.now();
  ws.data.last ||= 0;
  ws.data.budget ||= 80;
  if (now - ws.data.last > 1000) { ws.data.last = now; ws.data.budget = 80; }
  if (--ws.data.budget < 0) return;
  if (typeof raw !== 'string' || raw.length > 65536) return;
  let msg;
  try { msg = JSON.parse(raw); } catch { return; }
  if (!msg || typeof msg.type !== 'string') return;

  if (msg.type === 'create') {
    leave(ws);
    ws.data.name = String(msg.name || 'Host').slice(0, 20);
    const room = {
      code: code(),
      hostId: ws.data.id,
      password: String(msg.password || '').slice(0, 40),
      map: validMap(msg.map),
      duration: clampDuration(msg.duration),
      clients: new Map([[ws.data.id, ws]]),
      created: now,
    };
    rooms.set(room.code, room);
    ws.data.room = room.code;
    send(ws, roomPayload(room, ws.data.id));
    return;
  }

  if (msg.type === 'join') {
    const room = rooms.get(String(msg.code || '').toUpperCase().trim());
    if (!room) return send(ws, { type: 'error', error: 'Sala não encontrada.' });
    if (room.password && String(msg.password || '') !== room.password) {
      return send(ws, { type: 'error', error: 'Senha incorreta.' });
    }
    if (room.clients.size >= MAX_PLAYERS) {
      return send(ws, { type: 'error', error: 'Sala cheia.' });
    }
    leave(ws);
    ws.data.name = String(msg.name || 'Jogador').slice(0, 20);
    room.clients.set(ws.data.id, ws);
    ws.data.room = room.code;
    send(ws, roomPayload(room, ws.data.id));
    broadcast(room, { type: 'peer-joined', id: ws.data.id, name: ws.data.name });
    roomBroadcast(room);
    return;
  }

  const room = ws.data.room ? rooms.get(ws.data.room) : null;
  if (!room) return;

  if (msg.type === 'signal') {
    const target = room.clients.get(String(msg.to || ''));
    if (!target) return;
    send(target, {
      type: 'signal', from: ws.data.id, data: msg.data,
      // cap SDP/candidate payloads
    });
    return;
  }

  if (msg.type === 'settings') {
    if (ws.data.id !== room.hostId) return;
    room.map = validMap(msg.map);
    room.duration = clampDuration(msg.duration);
    roomBroadcast(room);
    return;
  }

  if (msg.type === 'start') {
    if (ws.data.id !== room.hostId) return;
    if (room.clients.size < 2) {
      return send(ws, { type: 'error', error: 'Esperando outro jogador.' });
    }
    broadcast(room, {
      type: 'start',
      map: room.map,
      duration: room.duration,
      players: [...room.clients.values()].map(w => ({
        id: w.data.id, name: w.data.name || 'Jogador', host: w.data.id === room.hostId,
      })),
    });
    return;
  }

  if (msg.type === 'leave') { leave(ws); return; }
  if (msg.type === 'ping') { send(ws, { type: 'pong' }); }
}

const server = Bun.serve({
  hostname: HOST,
  port: PORT,
  async fetch(req, srv) {
    const url = new URL(req.url);
    if (!authOk(req)) {
      return new Response('SURFN 2000 — senha necessária.', {
        status: 401,
        headers: { 'WWW-Authenticate': `Basic realm="${REALM}", charset="UTF-8"` },
      });
    }
    if (url.pathname === '/ws') {
      if (srv.upgrade(req, { data: { id: id(), room: null, name: '' } })) return;
      return new Response('WebSocket upgrade failed', { status: 400 });
    }
    if (url.pathname === '/health') {
      return Response.json({ ok: true, rooms: rooms.size, players: [...rooms.values()].reduce((n, r) => n + r.clients.size, 0) });
    }
    const filePath = resolvePath(url.pathname);
    if (!filePath) return new Response('Bad path', { status: 400 });
    let served = filePath;
    let file = Bun.file(served);
    if (!(await file.exists())) {
      served = join(ROOT, 'index.html');
      file = Bun.file(served);
      if (!(await file.exists())) return new Response('Not found', { status: 404 });
    }
    const ext = served.slice(served.lastIndexOf('.')).toLowerCase();
    const headers = new Headers({
      'Content-Type': MIME[ext] || 'application/octet-stream',
      'X-Content-Type-Options': 'nosniff',
      'Referrer-Policy': 'same-origin',
      'Cache-Control': ['.html', '.js', '.mjs', '.css'].includes(ext) ? 'no-store' : 'public, max-age=3600',
    });
    return new Response(file, { headers });
  },
  websocket: {
    maxPayloadLength: 65536,
    idleTimeout: 120,
    open() {},
    message(ws, message) { handle(ws, message); },
    close(ws) { leave(ws); },
  },
});

setInterval(() => {
  const cutoff = Date.now() - ROOM_TTL;
  for (const [roomCode, room] of rooms) {
    if (room.created < cutoff) {
      for (const ws of room.clients.values()) {
        ws.data.room = null;
        send(ws, { type: 'closed', reason: 'Sala expirou por inatividade.' });
      }
      rooms.delete(roomCode);
    }
  }
}, 60_000).unref?.();

console.log(`SURFN 2000 rodando em http://${HOST}:${PORT}`);
console.log('Salas online em ws://' + HOST + ':' + PORT + '/ws (WebRTC peer-to-peer).');
console.log(PASSWORD ? 'Senha ativa (HTTP basic auth).' : 'Sem senha. Use SURFN_PASSWORD=... para fechar o acesso.');
if (HOST === '0.0.0.0') console.log('Aberto na rede local: use http://SEU-IP:' + PORT);
