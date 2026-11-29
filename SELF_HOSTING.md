# Self-hosting SURFN 2000

The game is a static bundle: `index.html` embeds the JS, art, fonts and audio.
The server only has to send files, so it runs on a laptop, a Raspberry Pi, a LAN
box or a VPS.

## Quick start

```bash
bun server/host.js
# open http://127.0.0.1:8080
```

Custom port and LAN access:

```bash
HOST=0.0.0.0 PORT=9000 bun server/host.js
# http://<your-lan-ip>:9000
```

Password gate (HTTP basic auth, one password for the whole site):

```bash
SURFN_PASSWORD=escolha-uma-senha bun server/host.js
```

For internet play, put the server behind a TLS reverse proxy (Caddy, nginx) or a
tunnel, and forward the port. No game data leaves the browser: saves are in
`localStorage` (`surfn-2000-save-v1`).

## Online rooms

The same process also exposes `ws://HOST:PORT/ws`:

- room codes, optional passwords and map selection;
- a host/guest lobby with up to 4 players;
- WebRTC offers/answers/ICE relayed between peers.

Game traffic (positions, gates, input) goes **peer-to-peer** over a WebRTC
DataChannel. The server never receives it. The host runs the race; guests send
held input and receive rider snapshots.

Open the game from the server URL (not `dev.html` on a different static port),
go to **COMPETITIVO → ONLINE**, and share the 5-letter code. If the players are
behind symmetric NAT, add a TURN server to `STUN` in `js/net/online.js`; public
STUN alone cannot cross every network.

The HTTP basic-auth password protects the page and the signalling socket, but it
is not a room password. Room passwords are set when creating a room.

## What this server is not

It does not simulate the game and does not relay positions; WebRTC peers carry
the match. It is also not a TURN service, so a restrictive corporate/mobile
network may need one.

## Updating

Rebuild the single file after code changes, then restart nothing (the server
reads from disk):

```bash
python3 tools/build_single.py
```
