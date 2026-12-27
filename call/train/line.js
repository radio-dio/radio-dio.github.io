/* 통화 회선: 제미나이 Live. call/app.js에서 검증한 방식을 이 이야기에 맞게 줄인 것. 키와 기록은 이 기기에만 있다 */
const qs = new URLSearchParams(location.search), LOCAL = /^(localhost|127\.0\.0\.1)$/.test(location.hostname);
const WSS = (LOCAL && qs.get('ws')) || 'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent';
const MODELS = ['gemini-4-live', 'gemini-3.8-live', 'gemini-live-1'];
const ls = { get(k) { try { return localStorage.getItem('call-' + k); } catch (e) { return null; } }, set(k, v) { try { localStorage.setItem('call-' + k, v); } catch (e) {} } };
const getKey = () => { let r = null; try { r = localStorage.getItem('nightradio-key'); } catch (e) {} return (ls.get('key') || r || '').trim(); };
let logs = []; try { logs = JSON.parse(ls.get(window.GAME_LOG || 'train-log') || '[]'); } catch (e) {}
function log(s) { logs.push(new Date().toLocaleString('ko-KR', {hour12: false}) + ' ' + String(s).replace(/key=[^&\s]+/g, 'key=…').slice(0, 300)); logs = logs.slice(-120); ls.set(window.GAME_LOG || 'train-log', JSON.stringify(logs)); }
class Fail extends Error { constructor(kind, msg) { super(msg || kind); this.kind = kind; } }
const kindOf = (code, r) => /api[_ ]?key|credential|unauth|unregistered/i.test(r) ? 'key' : /quota|exhaust|rate.?limit|billing|paid|credit|too many/i.test(r) ? 'quota' : (code === 1007 || code === 1008 || /invalid|unsupported|not found|not support/i.test(r)) ? 'form' : 'net';
const quota = { list() { try { const q = JSON.parse(ls.get('quota') || '{}'); return Date.now() - (q.at || 0) < 3600e3 ? q.m || [] : []; } catch (e) { return []; } }, add(m) { ls.set('quota', JSON.stringify({at: Date.now(), m: [...new Set([...this.list(), m])]})); } };

/* c = {sys, voice, said:[{who,t}]} */
const spoken = c => c.said.filter(n => (n.full || n.t || '').trim());
const recap = c => { const t = spoken(c).map(n => (n.who === 'me' ? '상대: ' : '너: ') + (n.full || n.t)).join('\n'); return t ? '\n\n[오늘 아침 이미 나눈 말]\n되풀이하지 않고 여기서 이어 간다.\n' + t.slice(-16000) : ''; };
function turnsOf(c) { const out = [{role: 'user', parts: [{text: '(전화가 연결된다.)'}]}]; for (const n of spoken(c)) { const role = n.who === 'me' ? 'user' : 'model', p = {text: n.full || n.t}, l = out[out.length - 1]; if (l.role === role) l.parts.push(p); else out.push({role, parts: [p]}); } return out; }
function dial(c, o) {
  return new Promise((res, rej) => {
    let ready = false, dead = false; const ws = new WebSocket(WSS + '?key=' + encodeURIComponent(getKey())); ws.binaryType = 'arraybuffer';
    const line = {model: o.model, onmsg: null, onend: null, send(x) { if (ws.readyState === 1) ws.send(JSON.stringify(x)); }, close() { dead = true; try { ws.close(1000); } catch (e) {} }};
    const timer = setTimeout(() => { if (!ready) { dead = true; ws.close(); rej(new Fail('net', '답이 없음')); } }, 15000), done = () => { ready = true; clearTimeout(timer); res(line); };
    ws.onopen = () => {
      const gen = {responseModalities: ['AUDIO']}, setup = {model: 'models/' + o.model, generationConfig: gen, systemInstruction: {parts: [{text: c.sys + (o.seed === 'text' ? recap(c) : '')}]}, inputAudioTranscription: {}, outputAudioTranscription: {}, sessionResumption: {}};
      if (!o.plain) { gen.speechConfig = {voiceConfig: {prebuiltVoiceConfig: {voiceName: c.voice}}}; setup.realtimeInputConfig = {automaticActivityDetection: {endOfSpeechSensitivity: 'END_SENSITIVITY_LOW', prefixPaddingMs: 200, silenceDurationMs: 800}}; setup.contextWindowCompression = {slidingWindow: {}}; }
      if (o.seed === 'history') setup.historyConfig = {initialHistoryInClientContent: true};
      line.send({setup});
    };
    ws.onmessage = e => {
      let m; try { m = JSON.parse(typeof e.data === 'string' ? e.data : new TextDecoder().decode(e.data)); } catch (x) { return; }
      if (m.setupComplete && !ready) { if (o.seed === 'history') { line.send({clientContent: {turns: turnsOf(c), turnComplete: true}}); setTimeout(() => { if (!dead) done(); }, 350); } else done(); return; }
      if (line.onmsg && !dead) line.onmsg(m);
    };
    ws.onclose = e => { clearTimeout(timer); const was = dead, k = kindOf(e.code, e.reason || ''); dead = true; if (was) return; log(`${o.model} ${ready ? '끊김' : '연결 안 됨'} ${e.code} ${e.reason || ''}`); if (!ready) rej(new Fail(k, e.reason)); else if (line.onend) line.onend(k); };
  });
}
async function connect(c) {
  if (!getKey()) throw new Fail('key'); const seeded = spoken(c).length > 0, spent = quota.list(), tries = [];
  for (const model of MODELS.filter(m => !spent.includes(m))) { if (seeded && model === 'gemini-4-live') tries.push({model, seed: 'history'}); tries.push({model, seed: seeded ? 'text' : ''}, {model, seed: seeded ? 'text' : '', plain: true}); }
  if (!tries.length) throw new Fail('quota'); let last, skip, net = 0;
  for (const t of tries) { if (t.model === skip) continue; try { const l = await dial(c, t); log(`${t.model} 연결됨${t.seed ? ' (' + t.seed + ')' : ''}${t.plain ? ' (간단한 설정)' : ''}`); return l; } catch (e) { last = e; if (e.kind === 'key') throw e; if (e.kind === 'quota') { quota.add(t.model); skip = t.model; } if (e.kind === 'net' && ++net > 1) throw e; } }
  throw last;
}

/* 한 통화의 소리와 말. on: heard(내 말), spoke(그의 말 한 토막 끝), blocked, lost(kind), pickup */
class Call {
  constructor(ctx, c, on) { Object.assign(this, {ctx, c, on, turn: null, me: null, lastMe: null, pend: '', out: [], playAt: 0, quietAt: 0, nudges: 0, micAt: 0, deaf: 0, cueing: false, muted: false, silent: false, busyGen: false, over: false, line: null, queue: null, busy: false});
    const hp = ctx.createBiquadFilter(), lp = ctx.createBiquadFilter(); hp.type = 'highpass'; hp.frequency.value = 190; lp.type = 'lowpass'; lp.frequency.value = 4600; this.voice = ctx.createGain(); this.voice.connect(hp); hp.connect(lp); lp.connect(ctx.destination); }
  async mic() {
    this.media = await navigator.mediaDevices.getUserMedia({audio: {echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1}});
    if (this.over) return this.media.getTracks().forEach(t => t.stop());
    await this.ctx.audioWorklet.addModule('../mic.js'); this.src = this.ctx.createMediaStreamSource(this.media); this.node = new AudioWorkletNode(this.ctx, 'mic', {numberOfOutputs: 0}); this.src.connect(this.node); let loud = 0;
    this.node.port.onmessage = e => { if (this.over || !this.line || this.muted) return; if (e.data.rms > .014) { if (++loud > 3) this.micAt = this.ctx.currentTime; } else loud = 0; const u = new Uint8Array(e.data.pcm); let b = ''; for (let i = 0; i < u.length; i++) b += String.fromCharCode(u[i]); const m = {realtimeInput: {audio: {data: btoa(b), mimeType: 'audio/pcm;rate=16000'}}}; if (this.queue) { this.queue.push(m); if (this.queue.length > 250) this.queue.shift(); } else this.line.send(m); };
  }
  attach(line) { this.line = line; line.onmsg = m => { if (!this.over && this.line === line) this.receive(m); }; line.onend = k => { if (this.over || this.line !== line) return; if (k === 'quota') quota.add(line.model); this.relink(); }; if (this.queue) { const q = this.queue; this.queue = null; q.forEach(m => line.send(m)); } }
  async relink() { if (this.busy) return; this.busy = true; this.queue = []; this.flush(); const old = this.line; try { const l = await connect(this.c); if (this.over) return l.close(); this.attach(l); old.close(); if (!this.turn) this.quietAt = this.ctx.currentTime; } catch (e) { this.queue = null; if (!this.over) this.on.lost(e.kind); } finally { this.busy = false; } }
  cue(text) { this.cueing = true; this.quietAt = 0; if (this.turn && !this.turn.over) this.deaf = this.ctx.currentTime + 1.5; if (this.turn) this.cut(); if (this.line) this.line.send({clientContent: {turns: [{role: 'user', parts: [{text}]}], turnComplete: true}}); }
  wake(text) { this.silent = false; this.flush(); this.me = null; this.cue(text); if (this.busyGen) this.deaf = this.ctx.currentTime + 1.5; this.busyGen = false; }
  type(t) { if (this.turn) { if (!this.turn.over) this.deaf = this.ctx.currentTime + 1.5; this.cut(); } if (this.me && !this.me.t.trim()) this.drop(this.me); this.me = this.add('me', t); this.nudges = 0; this.quietAt = 0; this.on.heard(t, t); this.line.send({clientContent: {turns: [{role: 'user', parts: [{text: t}]}], turnComplete: true}}); }
  add(who, t) { const n = {who, t: t || '', at: this.on.time()}; this.c.said.push(n); return n; }
  drop(n) { const i = this.c.said.indexOf(n); if (i >= 0) this.c.said.splice(i, 1); }
  receive(m) {
    if (m.goAway) { if (!this.busy && parseFloat(m.goAway.timeLeft || '9') < 12) this.relink(); return; }
    const sc = m.serverContent; if (!sc) return; if (sc.inputTranscription && sc.inputTranscription.text) this.heard(sc.inputTranscription.text);
    if (this.silent) { if (sc.modelTurn) this.busyGen = true; if (sc.turnComplete || sc.interrupted) this.busyGen = false; return; }   // 상대가 듣고만 있을 때
    if (this.deaf > this.ctx.currentTime) { if (sc.interrupted || sc.turnComplete) this.deaf = 0; return; }
    if (sc.interrupted) this.cut();
    for (const p of (sc.modelTurn && sc.modelTurn.parts) || []) if (p.inlineData && p.inlineData.data && /audio/.test(p.inlineData.mimeType || 'audio')) { this.begin(); this.play(p.inlineData.data, p.inlineData.mimeType); }
    if (sc.outputTranscription && sc.outputTranscription.text && !sc.interrupted) { this.begin(); this.turn.text += sc.outputTranscription.text.replace(/<[^>]*>/g, ''); this.turn.node.full = this.turn.text.trim(); }
    if (sc.generationComplete || sc.turnComplete) { if (this.turn) { this.turn.over = true; if (sc.turnComplete) this.turn.closed = true; } if (sc.turnComplete) { if (/REJECT|PROHIBITED|SAFETY|BLOCK/.test(sc.turnCompleteReason || '')) { log('막힘 ' + sc.turnCompleteReason); this.on.blocked(); } this.cueing = false; if (!this.turn && !this.quietAt) this.quietAt = this.ctx.currentTime; } }
  }
  heard(t) { t = t.replace(/<[^>]*>/g, ''); if (!t || this.muted) return; this.nudges = 0; let n; if (this.turn) { if (this.lastMe && this.ctx.currentTime - this.turn.born < 3) { n = this.lastMe; n.t = (n.t + t).replace(/^\s+/, ''); } else this.pend += t; } else { if (!this.me) this.me = this.add('me', ''); n = this.me; n.t = (n.t + t).replace(/^\s+/, ''); } const all = (n ? n.t : this.pend).trim(); this.on.heard(all, t); }
  flush() { if (this.pend.trim()) this.me = this.add('me', this.pend.trim()); this.pend = ''; }
  begin() { if (this.turn && this.turn.closed && this.pend.trim()) this.cut(); if (this.turn) { this.turn.over = this.turn.closed = false; return; } if (!this.me && !this.cueing) this.me = this.add('me', ''); this.lastMe = this.me; this.me = null; this.turn = {node: this.add('you', ''), text: '', segs: [], dur: 0, shown: 0, over: false, born: this.ctx.currentTime}; this.quietAt = 0; }
  play(b64, mime) { const rate = +((mime || '').match(/rate=(\d+)/) || [])[1] || 24000, raw = atob(b64), n = raw.length >> 1, buf = this.ctx.createBuffer(1, Math.max(1, n), rate), d = buf.getChannelData(0); for (let i = 0; i < n; i++) { let v = raw.charCodeAt(2 * i) | raw.charCodeAt(2 * i + 1) << 8; if (v > 32767) v -= 65536; d[i] = v / 32768; } const s = this.ctx.createBufferSource(); s.buffer = buf; s.connect(this.voice); const at = Math.max(this.ctx.currentTime + (this.turn.segs.length ? .02 : .09), this.playAt); s.start(at); this.playAt = at + buf.duration; this.turn.segs.push({at, off: this.turn.dur, d: buf.duration}); this.turn.dur += buf.duration; this.out.push(s); s.onended = () => { this.out = this.out.filter(x => x !== s); }; }
  hush() { this.out.forEach(x => { try { x.onended = null; x.stop(); } catch (e) {} }); this.out = []; this.playAt = 0; }
  played() { let p = 0; const now = this.ctx.currentTime; for (const s of this.turn.segs) { if (now < s.at) break; p = s.off + Math.min(now - s.at, s.d); } return p; }
  cut() { if (!this.turn) return; this.hush(); this.finish(this.turn.shown); }
  finish(at) { const t = this.turn, n = t.node; n.t = t.text.trim(); delete n.full; if (at != null) { const c = t.text.slice(0, at).trim(); if (c.length < n.t.length) n.t = c ? c + '―' : ''; } if (!n.t) this.drop(n); if (this.lastMe && !this.lastMe.t.trim()) this.drop(this.lastMe); this.lastMe = null; this.turn = null; this.flush(); this.quietAt = this.ctx.currentTime; if (n.t) this.on.spoke(n.t, at != null); }
  tick() {                                                  // 말과 같은 속도의 자막
    if (this.turn) { const t = this.turn, p = this.played(), len = t.text.length, whole = t.over && p >= t.dur - .04, est = whole ? len : Math.floor(len * Math.min(1, p / Math.max(.2, t.over ? t.dur : Math.max(t.dur, len / 7.5)))); t.shown = Math.max(t.shown, est); t.node.t = t.text.slice(0, t.shown).trim(); this.on.caption(t.text, t.shown); if (whole) this.finish(); }
    return this.turn ? 0 : this.quietAt ? this.ctx.currentTime - Math.max(this.quietAt, this.micAt) : 0;
  }
  end() { if (this.over) return; if (this.turn) this.cut(); this.over = true; this.hush(); if (this.me && !this.me.t.trim()) this.drop(this.me); this.flush(); this.c.said.forEach(n => { delete n.full; }); if (this.line) this.line.close(); if (this.media) this.media.getTracks().forEach(t => t.stop()); if (this.src) try { this.src.disconnect(); } catch (e) {} }
}
