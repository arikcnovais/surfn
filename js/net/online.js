/* =========================================================================
   Online — room lobby over WebSocket + game traffic over WebRTC.
   The host owns the simulation: guests send held input, the host sends rider
   snapshots. The signalling server only introduces peers; positions never go
   through it. STUN is public, so symmetric NATs still need a TURN relay later.
   ========================================================================= */

const STUN = [
  { urls: 'stun:stun.l.google.com:19302' },
  { urls: 'stun:stun1.l.google.com:19302' },
];

const VARIANTS = ['azul', 'roxo', 'verde', 'dourado'];

export class Online {
  constructor(game) {
    this.game = game;
    this.ws = null;
    this.room = null;
    this.selfId = null;
    this.host = false;
    this.status = 'offline';
    this.error = '';
    this.peers = new Map();      // peerId -> { pc, dc, pending, open }
    this.inputs = new Map();     // peerId -> { ix, iy, jump, boost, trick }
    this.created = false;
    this.lastSnap = 0;
    this.lastInput = 0;
    this.latency = 0;
    this.snapT = 0;
  }

  get isHost() { return !!this.room && this.selfId === this.room.hostId; }
  get inRoom() { return !!this.room; }
  get playerCount() { return this.room?.players?.length || 0; }
  get openPeers() { return [...this.peers.values()].filter((p) => p.open).length; }
  get canStart() { return this.isHost && this.playerCount >= 2 && this.openPeers >= this.playerCount - 1; }

  /* ----------------------------------------------------------------- socket */
  async connect() {
    if (this.ws && this.ws.readyState <= 1) return;
    if (typeof WebSocket === 'undefined') throw new Error('WebSocket indisponível');
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${proto}//${location.host}/ws`;
    this.status = 'connecting';
    this.ws = new WebSocket(url);
    await new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject(new Error('Servidor de salas sem resposta. Use bun server/host.js.')), 6000);
      this.ws.onopen = () => { clearTimeout(timer); this.status = 'online'; resolve(); };
      this.ws.onerror = () => { clearTimeout(timer); reject(new Error('Não consegui falar com o servidor de salas.')); };
      this.ws.onclose = () => {
        clearTimeout(timer);
        this.status = 'offline';
        if (this.room) this.fail('A conexão com a sala caiu.');
      };
    });
    this.ws.onmessage = (event) => {
      let msg;
      try { msg = JSON.parse(event.data); } catch { return; }
      this.onMessage(msg);
    };
  }

  send(msg) {
    if (this.ws && this.ws.readyState === 1) this.ws.send(JSON.stringify(msg));
  }

  fail(text) {
    this.error = text;
    this.game.ui?.toast(text, '#ff9f9f', 4);
    if (this.game.screenName === 'online') this.game.onlineStateChanged?.();
  }

  /* --------------------------------------------------------------- lobby */
  async createRoom({ name, map, password = '', duration = 180 }) {
    await this.connect();
    this.send({ type: 'create', name, map, password, duration });
  }

  async joinRoom({ name, code, password = '' }) {
    await this.connect();
    this.send({ type: 'join', name, code, password });
  }

  setSettings(map, duration) {
    if (!this.isHost) return;
    this.send({ type: 'settings', map, duration });
  }

  startMatch() {
    if (!this.canStart) {
      this.fail(this.playerCount < 2 ? 'Esperando outro jogador.' : 'Ainda conectando os jogadores.');
      return false;
    }
    this.send({ type: 'start' });
    return true;
  }

  leave() {
    this.send({ type: 'leave' });
    for (const p of this.peers.values()) {
      try { p.dc?.close(); } catch {}
      try { p.pc.close(); } catch {}
    }
    this.peers.clear();
    this.inputs.clear();
    this.room = null;
    this.selfId = null;
    this.host = false;
    this.status = this.ws?.readyState === 1 ? 'online' : 'offline';
    this.error = '';
  }

  close() {
    this.leave();
    try { this.ws?.close(); } catch {}
    this.ws = null;
    this.status = 'offline';
  }

  /* --------------------------------------------------------------- signalling */
  onMessage(msg) {
    if (!msg || !msg.type) return;
    if (msg.type === 'room') {
      this.room = msg;
      this.selfId = msg.selfId || this.selfId;
      this.host = this.selfId === msg.hostId;
      // the host dials every guest; guests only wait for the host
      if (this.isHost) {
        for (const p of msg.players || []) {
          if (p.id !== this.selfId) this.ensurePeer(p.id, true);
        }
      }
      this.game.onlineRoom?.(msg);
      return;
    }
    if (msg.type === 'peer-joined') {
      if (this.isHost) this.ensurePeer(msg.id, true);
      return;
    }
    if (msg.type === 'peer-left') {
      this.dropPeer(msg.id);
      return;
    }
    if (msg.type === 'start') {
      this.game.startOnline?.({ ...msg, selfId: this.selfId, hostId: this.room?.hostId || msg.hostId });
      return;
    }
    if (msg.type === 'error') { this.fail(msg.error || 'Erro na sala.'); return; }
    if (msg.type === 'closed') { this.fail(msg.reason || 'Sala fechada.'); this.leave(); return; }
    if (msg.type === 'signal') { this.onSignal(msg.from, msg.data); return; }
  }

  ensurePeer(peerId, initiator) {
    if (!peerId || peerId === this.selfId) return null;
    let entry = this.peers.get(peerId);
    if (entry) return entry;
    let pc;
    try {
      pc = new RTCPeerConnection({ iceServers: STUN });
    } catch (err) {
      this.fail('WebRTC indisponível neste navegador.');
      return null;
    }
    entry = { pc, dc: null, pending: [], open: false, remoteSet: false };
    this.peers.set(peerId, entry);
    pc.onicecandidate = (e) => {
      if (e.candidate) this.send({ type: 'signal', to: peerId, data: { candidate: e.candidate } });
    };
    pc.onconnectionstatechange = () => {
      if (['failed', 'closed'].includes(pc.connectionState)) {
        entry.open = false;
        this.game.onlineStateChanged?.();
      }
    };
    pc.ondatachannel = (e) => this.bindChannel(peerId, e.channel);
    if (initiator) {
      const dc = pc.createDataChannel('surfn', { ordered: true });
      this.bindChannel(peerId, dc);
      pc.createOffer()
        .then((offer) => pc.setLocalDescription(offer))
        .then(() => this.send({ type: 'signal', to: peerId, data: { sdp: pc.localDescription } }))
        .catch(() => this.fail('Não consegui abrir o canal P2P.'));
    }
    return entry;
  }

  dropPeer(peerId) {
    const entry = this.peers.get(peerId);
    if (!entry) return;
    try { entry.dc?.close(); } catch {}
    try { entry.pc.close(); } catch {}
    this.peers.delete(peerId);
    this.inputs.delete(peerId);
    this.game.onlineStateChanged?.();
  }

  async onSignal(from, data) {
    if (!from || !data) return;
    let entry = this.peers.get(from);
    if (!entry) entry = this.ensurePeer(from, false);
    if (!entry) return;
    const { pc } = entry;
    try {
      if (data.sdp) {
        await pc.setRemoteDescription(data.sdp);
        entry.remoteSet = true;
        for (const c of entry.pending.splice(0)) await pc.addIceCandidate(c).catch(() => {});
        if (data.sdp.type === 'offer') {
          const answer = await pc.createAnswer();
          await pc.setLocalDescription(answer);
          this.send({ type: 'signal', to: from, data: { sdp: pc.localDescription } });
        }
      } else if (data.candidate) {
        if (entry.remoteSet) await pc.addIceCandidate(data.candidate).catch(() => {});
        else entry.pending.push(data.candidate);
      }
    } catch {
      this.fail('Falha no handshake P2P.');
    }
  }

  bindChannel(peerId, dc) {
    const entry = this.peers.get(peerId);
    if (!entry) return;
    entry.dc = dc;
    dc.onopen = () => {
      entry.open = true;
      this.sendP2P(peerId, { type: 'hello', id: this.selfId, name: this.game.surferName?.() || 'Jogador' });
      this.game.onlineStateChanged?.();
    };
    dc.onclose = () => { entry.open = false; this.game.onlineStateChanged?.(); };
    dc.onmessage = (event) => {
      let msg;
      try { msg = JSON.parse(event.data); } catch { return; }
      this.onP2P(peerId, msg);
    };
  }

  sendP2P(peerId, msg) {
    const entry = this.peers.get(peerId);
    if (entry?.dc?.readyState === 'open') {
      try { entry.dc.send(JSON.stringify(msg)); } catch {}
    }
  }

  sendHost(msg) {
    if (!this.room) return;
    const hostId = this.room.hostId;
    if (hostId && hostId !== this.selfId) this.sendP2P(hostId, msg);
  }

  onP2P(peerId, msg) {
    if (!msg || !msg.type) return;
    if (msg.type === 'input') {
      this.inputs.set(peerId, {
        ix: Number(msg.ix) || 0, iy: Number(msg.iy) || 0,
        jump: !!msg.jump, boost: !!msg.boost, trick: msg.trick || null,
      });
      return;
    }
    if (msg.type === 'snap') {
      this.game.applyOnlineSnapshot?.(msg);
      return;
    }
    if (msg.type === 'end') {
      this.game.applyOnlineEnd?.(msg);
    }
  }

  netInput(peerId) {
    const input = this.inputs.get(peerId);
    if (!input) return { ix: 0, iy: 0, jump: false, boost: false, trick: null };
    const out = { ...input };
    input.jump = false;
    input.boost = false;
    input.trick = null;
    return out;
  }

  /* --------------------------------------------------------------- in-game */
  hostFrame(dt) {
    if (!this.isHost || !this.game.run) return;
    this.snapT += dt;
    if (this.snapT < 0.05) return; // 20 Hz
    this.snapT = 0;
    const run = this.game.run;
    const riders = [run.player, ...run.rivals].filter(Boolean).map((r) => ({
      id: r.netId, name: r.name, x: r.x, y: r.y, z: r.z,
      vx: r.vx, vy: r.vy, score: Math.round(r.score), gates: r.gates,
      combo: r.combo, air: r.air, lean: r.lean, dir: r.dirName,
      boost: r.boostT > 0, turbo: Math.round(r.turbo),
    }));
    const snap = {
      type: 'snap', t: performance.now(), time: run.time,
      phase: run.phase, countdown: this.game.countdown,
      riders,
    };
    for (const [peerId, entry] of this.peers) {
      if (entry.open) this.sendP2P(peerId, snap);
    }
  }

  guestFrame(dt) {
    if (this.isHost || !this.game.run || this.role !== 'guest') return;
    this.lastInput += dt;
    if (this.lastInput < 0.033) return; // 30 Hz
    this.lastInput = 0;
    const i = this.game.input;
    let ix = 0, iy = 0;
    if (i.down('KeyA')) ix -= 1;
    if (i.down('KeyD')) ix += 1;
    if (i.down('KeyW')) iy -= 1;
    if (i.down('KeyS')) iy += 1;
    if (this.game.run.invert) { ix = -ix; iy = -iy; }
    let trick = null;
    if (i.hit('KeyJ')) trick = 'grab';
    else if (i.hit('KeyK')) trick = 'spin';
    else if (i.hit('KeyL')) trick = 'flip';
    this.sendHost({
      type: 'input', ix, iy,
      jump: i.hit('Space'), boost: i.hit('ShiftLeft', 'ShiftRight'), trick,
    });
  }

  bindRun(run, role) {
    this.role = role;
    this.run = run;
    this.lastSnap = 0;
    this.lastInput = 0;
    this.snapT = 0;
  }

  sendEnd(result) {
    if (!this.isHost) return;
    for (const [peerId, entry] of this.peers) {
      if (entry.open) this.sendP2P(peerId, { type: 'end', result });
    }
  }
}
