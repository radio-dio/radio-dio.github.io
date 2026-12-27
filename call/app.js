/* 통화 견본. 제미나이 Live(웹소켓)로 가상의 인물과 통화한다. 키와 기록은 이 기기에만 있다. */
(() => {
'use strict';
const $ = id => document.getElementById(id);
const el = (tag, props = {}, ...kids) => { const e = document.createElement(tag); for (const [k, v] of Object.entries(props)) { if (k === 'class') e.className = v; else if (k.startsWith('on')) e.addEventListener(k.slice(2), v); else if (k in e && k !== 'list') e[k] = v; else e.setAttribute(k, v); } e.append(...kids.flat().filter(x => x != null && x !== false)); return e; };
const qs = new URLSearchParams(location.search);
const LOCAL = /^(localhost|127\.0\.0\.1)$/.test(location.hostname);
const WSS = (LOCAL && qs.get('ws')) || 'wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent';
const FAST = LOCAL && qs.get('fast');                       // 시험할 때만: 신호음·침묵을 짧게
const MODELS = ['gemini-4-live', 'gemini-3.8-live', 'gemini-live-1'];
const SLOTS = [['base', '기본'], ['hear', '듣는'], ['smile', '웃는'], ['quiet', '말이 없는']];

/* ---------- 보관 ---------- */
const ls = { get(k) { try { return localStorage.getItem('call-' + k); } catch (e) { return null; } }, set(k, v) { try { localStorage.setItem('call-' + k, v); } catch (e) {} } };
const getKey = () => { let r = null; try { r = localStorage.getItem('nightradio-key'); } catch (e) {} return (ls.get('key') || r || '').trim(); };
let dbp = null;
const db = () => dbp || (dbp = new Promise((res, rej) => {
  const r = indexedDB.open('call-room', 1);
  r.onupgradeneeded = () => { r.result.createObjectStore('calls', {keyPath: 'id'}); r.result.createObjectStore('faces'); };
  r.onsuccess = () => res(r.result); r.onerror = () => rej(r.error);
}));
const idb = async (store, mode, fn) => { const d = await db(); return new Promise((res, rej) => { const t = d.transaction(store, mode), q = fn(t.objectStore(store)); t.oncomplete = () => res(q && q.result); t.onerror = t.onabort = () => rej(t.error); }); };
const saveCall = c => idb('calls', 'readwrite', s => s.put(JSON.parse(JSON.stringify(c)))).catch(e => log('기록을 저장하지 못함 ' + (e && e.name)));
const allCalls = async () => ((await idb('calls', 'readonly', s => s.getAll()).catch(() => [])) || []).sort((a, b) => b.id - a.id);

/* 문제가 생겼을 때 작가가 복사해 보낼 기록. 키와 대사는 넣지 않는다. */
let logs = []; try { logs = JSON.parse(ls.get('log') || '[]'); } catch (e) {}
function log(s) { logs.push(new Date().toLocaleString('ko-KR', {hour12: false}) + ' ' + String(s).replace(/key=[^&\s]+/g, 'key=…').slice(0, 300)); logs = logs.slice(-120); ls.set('log', JSON.stringify(logs)); }

const dayKey = () => { const d = new Date(); return d.getFullYear() + '-' + (d.getMonth() + 1) + '-' + d.getDate(); };
let used = {}; try { used = JSON.parse(ls.get('used') || '{}'); } catch (e) {}
const addUsed = s => { const k = dayKey(); used = {[k]: (used[k] || 0) + s}; ls.set('used', JSON.stringify(used)); };
const mmss = s => { s = Math.floor(s); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0'); };
const when = ms => new Date(ms).toLocaleString('ko-KR', {month: 'long', day: 'numeric', hour: 'numeric', minute: '2-digit'});

/* ---------- 통화 기록: 되감아도 앞의 갈래가 남는 나무 ---------- */
const byId = c => Object.fromEntries(c.nodes.map(n => [n.id, n]));
function path(c, head = c.head) { const m = byId(c), out = []; let n = m[head]; while (n) { out.unshift(n); n = m[n.up]; } return out; }
function add(c, who, t) { const n = {id: c.next++, up: c.head, who, t: t || '', at: Math.round(c.sec)}; c.nodes.push(n); c.head = n.id; return n; }
function drop(c, node) { for (const n of c.nodes) if (n.up === node.id) n.up = node.up; if (c.head === node.id) c.head = node.up; c.nodes = c.nodes.filter(n => n !== node); }
function branches(c) {
  const m = byId(c), seen = new Set(path(c).map(n => n.id)), kids = new Set(c.nodes.map(n => n.up)), out = [];
  for (const leaf of c.nodes.filter(n => !kids.has(n.id) && !seen.has(n.id))) {
    const seg = []; let n = leaf;
    while (n && !seen.has(n.id)) { seg.unshift(n); seen.add(n.id); n = m[n.up]; }
    out.push({after: n, seg});
  }
  return out;
}
const person = id => PEOPLE.find(p => p.id === id) || PEOPLE[0];

/* ---------- 인물에게 주는 말 ---------- */
const talk = c => path(c).filter(n => n.who !== 'memo' && (n.full || n.t).trim());
/* 얼마나 가까워졌나: 지금 갈래에서 오간 말만 센다. 그래서 되감으면 사이도 그때로 돌아간다. 제 이야기를 꺼내면 두 배로 친다. 그 인물에게는 열린 데까지만 알려 준다. */
const MINE = /(^|[\s,.])(저는|저도|제가|제 |나는|나도|내가|전 |난 )/;
function level(c) {
  const L = person(c.pid).layers || []; let near = 0, said = '', k = 0;
  for (const n of talk(c)) { const t = (n.full || n.t).trim(); if (n.who !== 'me') said += t + ' '; else if (t.length > 1) near += t.length < 6 ? .5 : t.length >= 12 && MINE.test(t) && !/[?？]\s*$/.test(t) ? 2 : 1; }
  while (k < L.length && near >= L[k].need && (!L[k].after || new RegExp(L[k].after).test(said) || near >= L[k].need + 6)) k++;
  return k;
}
function pickMood(p, h = new Date().getHours()) { const fit = p.hours ? p.moods.map((m, i) => i).filter(i => [h, h + 24].some(x => x >= p.hours[i][0] && x < p.hours[i][1])) : []; const from = fit.length ? fit : p.moods.map((m, i) => i); return from[Math.floor(Math.random() * from.length)]; }
function nowIs(ms) { const d = new Date(ms), h = d.getHours(); return `${d.getMonth() + 1}월 ${d.getDate()}일 ${'일월화수목금토'[d.getDay()]}요일, ${h < 5 ? '새벽' : h < 12 ? '오전' : h < 18 ? '오후' : '밤'} ${h % 12 || 12}시쯤`; }
function brief(c, withTalk, deep = level(c)) {
  const p = person(c.pid), L = p.layers || [];
  let s = RULES + '\n\n' + p.who + (deep < 1 && p.shut ? '\n\n' + p.shut : '') + L.slice(0, deep).map(x => '\n\n' + x.text).join('') + '\n\n[지금]\n- ' + nowIs(c.id) + '이다.\n- ' + p.moods[c.mood];
  if (withTalk) {
    const t = talk(c).map(n => (n.who === 'me' ? '작가: ' : '너: ') + (n.full || n.t)).join('\n');
    if (t) s += '\n\n[지금까지의 통화]\n이미 나눈 말이다. 되풀이하지 않고 여기서 그대로 이어 간다. 다시 인사하지 않는다. 시간이 흘렀다거나 끊겼다는 말을 하지 않는다.\n' + (t.length > 24000 ? t.slice(0, 4000) + '\n(중략)\n' + t.slice(-20000) : t);
  }
  return s;
}
function turnsOf(c) {
  const out = [{role: 'user', parts: [{text: '(전화벨이 울린다. 전화를 받는다.)'}]}];
  for (const n of talk(c)) { const role = n.who === 'me' ? 'user' : 'model', text = n.full || n.t; const last = out[out.length - 1]; if (last.role === role) last.parts.push({text}); else out.push({role, parts: [{text}]}); }
  return out;
}

/* ---------- 회선 ---------- */
class Fail extends Error { constructor(kind, msg) { super(msg || kind); this.kind = kind; } }
const kindOf = (code, reason) => /api[_ ]?key|credential|unauth|unregistered/i.test(reason) ? 'key' : /quota|exhaust|rate.?limit|billing|paid|credit|too many/i.test(reason) ? 'quota' : (code === 1007 || code === 1008 || /invalid|unsupported|not found|not support/i.test(reason)) ? 'form' : 'net';
const quota = { list() { try { const q = JSON.parse(ls.get('quota') || '{}'); return Date.now() - (q.at || 0) < 3600e3 ? q.m || [] : []; } catch (e) { return []; } }, add(m) { ls.set('quota', JSON.stringify({at: Date.now(), m: [...new Set([...this.list(), m])]})); } };

function dial(c, o) {                                       // 한 번 걸어 보기 → 준비된 회선
  return new Promise((res, rej) => {
    let ready = false, dead = false; const ws = new WebSocket(WSS + '?key=' + encodeURIComponent(getKey())); ws.binaryType = 'arraybuffer';
    const deep = level(c), line = {ws, model: o.model, deep: o.handle ? null : deep, onmsg: null, onend: null, handle: null, handleAt: 0,
      send(x) { if (ws.readyState === 1) ws.send(JSON.stringify(x)); },
      get open() { return ws.readyState === 1 && ready; }, close() { dead = true; try { ws.close(1000); } catch (e) {} }};
    const timer = setTimeout(() => { if (!ready) { dead = true; ws.close(); rej(new Fail('net', '답이 없음')); } }, 15000);
    const done = () => { ready = true; clearTimeout(timer); res(line); };
    ws.onopen = () => {
      const gen = {responseModalities: ['AUDIO']}, setup = {model: 'models/' + o.model, generationConfig: gen, systemInstruction: {parts: [{text: brief(c, o.seed === 'text', deep)}]}, inputAudioTranscription: {}, outputAudioTranscription: {}, sessionResumption: o.handle ? {handle: o.handle} : {}};
      if (!o.plain) {
        gen.speechConfig = {voiceConfig: {prebuiltVoiceConfig: {voiceName: ls.get('voice-' + c.pid) || person(c.pid).voice}}};
        setup.realtimeInputConfig = {automaticActivityDetection: {endOfSpeechSensitivity: 'END_SENSITIVITY_LOW', prefixPaddingMs: 200, silenceDurationMs: 900}};
        setup.contextWindowCompression = {slidingWindow: {}};
      }
      if (o.seed === 'history') setup.historyConfig = {initialHistoryInClientContent: true};
      line.send({setup});
    };
    ws.onmessage = async e => {
      let m; try { m = JSON.parse(typeof e.data === 'string' ? e.data : new TextDecoder().decode(e.data)); } catch (x) { return; }
      if (m.setupComplete && !ready) {
        if (o.seed === 'history') { line.send({clientContent: {turns: turnsOf(c), turnComplete: true}}); setTimeout(() => { if (!dead) done(); }, 350); } else done();
        return;
      }
      if (m.sessionResumptionUpdate) { const u = m.sessionResumptionUpdate; if (u.resumable && u.newHandle) { line.handle = u.newHandle; line.handleAt = Date.now(); } }
      if (line.onmsg && !dead) line.onmsg(m);
    };
    ws.onclose = e => {
      clearTimeout(timer); const k = kindOf(e.code, e.reason || ''), was = dead; dead = true;
      if (!was) log(`${o.model} ${ready ? '끊김' : '연결 안 됨'} ${e.code} ${e.reason || ''}`);
      if (was) return; if (!ready) rej(new Fail(k, e.reason)); else if (line.onend) line.onend(k, e.reason);
    };
  });
}
async function connect(c, handle) {
  if (!getKey()) throw new Fail('key', '키가 없음');
  const seeded = talk(c).length > 0, tries = [];
  if (handle) tries.push({model: handle.model, handle: handle.id, seed: ''});
  const spent = quota.list(), models = MODELS.filter(m => !spent.includes(m));
  if (!models.length) throw new Fail('quota');
  for (const model of models) {
    if (seeded && model === 'gemini-4-live') tries.push({model, seed: 'history'});
    tries.push({model, seed: seeded ? 'text' : ''}, {model, seed: seeded ? 'text' : '', plain: true});
  }
  let last = null, skip = null, net = 0;
  for (const t of tries) {
    if (t.model === skip) continue;
    try { const l = await dial(c, t); log(`${t.model} 연결됨${t.handle ? ' (이어 붙임)' : t.seed ? ' (' + t.seed + ')' : ''}${t.plain ? ' (간단한 설정)' : ''}`); return l; }
    catch (e) { last = e; if (e.kind === 'key') throw e; if (e.kind === 'quota') { quota.add(t.model); skip = t.model; } if (e.kind === 'net' && ++net > 1) throw e; }
  }
  throw last;
}

/* ---------- 통화 ---------- */
let S = null;                                               // 지금 통화
const SILENCE = FAST ? 2.5 : 11;
async function openCall(c, fresh) {
  const p = person(c.pid); c.nodes.forEach(n => { delete n.full; });
  S = {c, p, ctx: null, line: null, held: false, busy: false, turn: null, me: null, lastMe: null, pendingMe: '', out: [], playAt: 0, quietAt: 0, nudges: 0, micAt: 0, lastTick: 0, queue: null, rewind: null, over: false, rec: null, reseat: 0, cueing: false, smile: 0};
  document.body.classList.remove('held'); sub(); show('stage'); $('sName').textContent = $('cName').textContent = p.name; $('sTime').textContent = ''; $('mine').textContent = ''; $('face').style.transform = ''; caption(''); notice(''); await paintFace(p.id); $('cAva').replaceChildren(ava(p));
  say(fresh ? '영상통화를 거는 중' : '다시 잇는 중');
  const s = S;
  try {
    s.ctx = new AudioContext(); await s.ctx.resume();
    s.gain = s.ctx.createGain(); s.gain.connect(s.ctx.destination); s.level = s.ctx.createAnalyser(); s.level.fftSize = 512; s.gain.connect(s.level);
  } catch (e) { return stopWith('이 브라우저에서는 소리를 낼 수 없습니다.'); }
  try { await openMic(s); } catch (e) { log('마이크 ' + e.name); s.mic = null; notice(e.name === 'NotAllowedError' ? '마이크가 막혀 있어 글로만 물을 수 있습니다. 주소창 왼쪽 설정에서 마이크를 허용하면 말로 할 수 있습니다.' : '마이크를 찾지 못해 글로만 물을 수 있습니다.'); $('ask').hidden = false; }
  if (S !== s) return;
  if (camOn()) openCam(s);
  const ring = fresh ? ringing(s) : null;
  try {
    const [line] = await Promise.all([connect(c), new Promise(r => setTimeout(r, fresh && !FAST ? 4200 : 0))]);
    if (S !== s) { line.close(); return; }
    if (ring) ring(); attach(s, line); say('');
    startRec(s); wake(s); s.lastTick = s.ctx.currentTime; s.timer = setInterval(() => tick(s), 60);
    c.state = 'live'; saveCall(c);
    const last = talk(c).pop();
    if (fresh || !last) cue(s, '(전화벨이 울린다. 전화를 받는다.)'); else if (last.who === 'you' && last.cut) cue(s, '(하던 말이 끊긴 그 자리에서 그대로 이어 말한다.)'); else if (last.who === 'me') cue(s, '(방금 들은 말에 대답한다.)'); else s.quietAt = s.ctx.currentTime;
  } catch (e) { if (ring) ring(); if (S !== s) return; log('걸지 못함 ' + e.kind + ' ' + e.message); stopWith(why(e), e.kind); }
}
const why = e => e.kind === 'key' ? '제미나이 키가 없거나 맞지 않습니다. 키를 다시 넣어 주세요.' : e.kind === 'quota' ? '오늘 무료로 쓸 수 있는 통화를 다 썼습니다. 한도가 풀리면 다시 걸 수 있습니다.' : e.kind === 'form' ? '제미나이가 연결을 받지 않았습니다. 설정의 「통화 상태 기록 복사」를 눌러 보내 주시면 고치겠습니다.' : '연결하지 못했습니다. 인터넷을 확인하고 다시 걸어 주세요.';
function stopWith(msg, kind) { teardown(); home(msg, kind); }

async function openMic(s) {
  s.mic = await navigator.mediaDevices.getUserMedia({audio: {echoCancellation: true, noiseSuppression: true, autoGainControl: true, channelCount: 1}});
  await s.ctx.audioWorklet.addModule('mic.js');
  s.src = s.ctx.createMediaStreamSource(s.mic); s.node = new AudioWorkletNode(s.ctx, 'mic', {numberOfOutputs: 0}); s.src.connect(s.node);
  s.node.port.onmessage = e => {
    if (S !== s || s.held || !s.line) return;
    if (e.data.rms > .014) { s.loud = (s.loud || 0) + 1; if (s.loud > 3) s.micAt = s.ctx.currentTime; } else s.loud = 0;
    const u = new Uint8Array(e.data.pcm); let b = ''; for (let i = 0; i < u.length; i++) b += String.fromCharCode(u[i]);
    const msg = {realtimeInput: {audio: {data: btoa(b), mimeType: 'audio/pcm;rate=16000'}}};
    if (s.queue) { s.queue.push(msg); if (s.queue.length > 250) s.queue.shift(); } else s.line.send(msg);
  };
  s.mic.getAudioTracks()[0].addEventListener('ended', () => { if (S === s && !s.held) { log('마이크가 끊겨 멈춤'); hold(); } });
}
/* 내 카메라: 이 기기 화면에만 보인다. 어디로도 보내지 않는다 */
const camOn = () => ls.get('cam') !== 'off';
async function openCam(s) {
  try { const v = await navigator.mediaDevices.getUserMedia({video: {facingMode: 'user', width: {ideal: 720}, height: {ideal: 1280}}}); if (S !== s || !camOn()) { v.getTracks().forEach(t => t.stop()); return; } s.cam = v; v.getTracks().forEach(t => { t.enabled = !s.held; }); $('pip').srcObject = v; $('pip').hidden = false; $('pip').play().catch(() => {}); $('stage').classList.add('withcam'); }
  catch (e) { log('카메라 ' + e.name); if (S === s) { if (s.camAsk) notice(e.name === 'NotAllowedError' ? '카메라가 막혀 있습니다. 주소창 왼쪽 설정에서 허용하면 내 모습이 보입니다.' : '카메라를 켜지 못했습니다.', 5000); ls.set('cam', 'off'); } }
  if (S === s) camBtn();
}
function closeCam(s) { if (s && s.cam) { s.cam.getTracks().forEach(t => t.stop()); s.cam = null; } $('pip').srcObject = null; $('pip').hidden = true; $('stage').classList.remove('withcam'); }
function camBtn() { const on = !!(S && S.cam); $('bCam').setAttribute('aria-pressed', String(on)); $('bCam').setAttribute('aria-label', on ? '내 카메라 끄기' : '내 카메라 켜기'); }
function ringing(s) {                                       // 한국 통화 연결음: 440+480Hz, 1초 울리고 2초 쉼
  const g = s.ctx.createGain(); g.gain.value = 0; g.connect(s.gain); const os = [440, 480].map(f => { const o = s.ctx.createOscillator(); o.frequency.value = f; o.connect(g); o.start(); return o; });
  const t = s.ctx.currentTime + .1; for (let i = 0; i < 12; i++) { g.gain.setTargetAtTime(.055, t + i * 3, .01); g.gain.setTargetAtTime(0, t + i * 3 + 1, .01); }
  return () => { try { g.gain.cancelScheduledValues(0); g.gain.setTargetAtTime(0, s.ctx.currentTime, .01); os.forEach(o => o.stop(s.ctx.currentTime + .1)); } catch (e) {} };
}
function startRec(s) {                                      // 문서로 남길 때 고를 수 있게 잠깐만 들고 있는 소리. 저장하지 않으면 사라진다
  try {
    const d = s.ctx.createMediaStreamDestination(); s.gain.connect(d); if (s.src) s.src.connect(d);
    const type = ['audio/webm;codecs=opus', 'audio/mp4'].find(t => MediaRecorder.isTypeSupported(t)); if (!type) return;
    const r = new MediaRecorder(d.stream, {mimeType: type, audioBitsPerSecond: 32000}); s.rec = {r, chunks: [], type}; r.ondataavailable = e => { if (e.data.size) s.rec.chunks.push(e.data); }; r.start(4000);
  } catch (e) { log('녹음 준비 안 됨 ' + e.name); }
}
async function wake(s) { try { s.lock = await navigator.wakeLock.request('screen'); } catch (e) {} }
document.addEventListener('visibilitychange', () => { if (S && !document.hidden && !S.held) wake(S); });

function attach(s, line) {
  if (line.deep != null) s.deep = line.deep; s.line = line; s.lineAt = Date.now(); line.onmsg = m => { if (S === s && s.line === line) receive(s, m); };
  line.onend = (k, r) => { if (S !== s || s.line !== line) return; if (s.held) { s.handle = grip(line); s.line = null; return; } if (k === 'quota') { quota.add(line.model); } relink(s, k === 'quota' ? null : grip(line)); };
  if (s.queue) { const q = s.queue; s.queue = null; q.forEach(m => line.send(m)); }
}
const grip = l => l && l.handle && Date.now() - l.handleAt < 100 * 60e3 ? {id: l.handle, model: l.model, at: l.handleAt} : null;
const live = h => h && Date.now() - h.at < 100 * 60e3 ? h : null;
async function relink(s, handle, soft) {                          // 통화 중에 회선만 갈아 끼운다. 그동안의 내 말은 모아 두었다가 보낸다
  if (s.busy) return; s.busy = true; s.queue = s.queue || []; const old = s.line;
  try { flushMe(s); const l = await connect(s.c, handle); if (S !== s) { l.close(); return; } attach(s, l); if (old && old !== l) old.close(); s.reseat = 0; const last = talk(s.c).pop(); if (!handle && !s.turn && last && last.who === 'me' && s.ctx.currentTime - s.micAt > .8) cue(s, '(방금 들은 말에 대답한다.)'); }
  catch (e) { if (S !== s) return; if (soft && old && old.open) { const q = s.queue || []; s.queue = null; q.forEach(m => old.send(m)); s.softAt = s.ctx.currentTime + 90; log('이야기를 열지 못함 ' + e.kind); return; } s.line = null; s.queue = null; log('다시 잇지 못함 ' + e.kind); hold(e.kind === 'quota' ? '오늘 무료로 쓸 수 있는 통화를 다 썼습니다. 그쪽 시간은 멈춰 두었으니, 한도가 풀리면 이 자리에서 이어집니다.' : '연결이 끊겨 그쪽 시간을 멈춰 두었습니다. 인터넷을 확인하고 이어서 통화하세요.'); }
  finally { s.busy = false; }
}
function cue(s, text) { s.cueing = true; if (s.line) s.line.send({clientContent: {turns: [{role: 'user', parts: [{text}]}], turnComplete: true}}); s.quietAt = 0; }

/* 받은 것 */
const BLOCK = /REJECT|PROHIBITED|SAFETY|BLOCK|NCII|PROMINENT|CELEBRITY/;
function receive(s, m) {
  if (m.goAway) { s.reseat = s.ctx.currentTime + Math.max(1, parseFloat(m.goAway.timeLeft || '10') - 4); return; }
  const sc = m.serverContent; if (!sc) return;
  const heard = sc.inputTranscription || null; if (heard && heard.text) mine(s, heard.text);
  if (s.deaf > s.ctx.currentTime) { if (sc.interrupted || sc.turnComplete) s.deaf = 0; return; }   // 글로 끼어든 뒤 늦게 오는 앞 대답은 버린다
  if (sc.interrupted) cutTurn(s);
  for (const part of (sc.modelTurn && sc.modelTurn.parts) || []) if (part.inlineData && part.inlineData.data && /audio/.test(part.inlineData.mimeType || 'audio')) { startTurn(s); sound(s, part.inlineData.data, part.inlineData.mimeType); }
  if (sc.outputTranscription && sc.outputTranscription.text && !sc.interrupted) { startTurn(s); s.turn.text += sc.outputTranscription.text.replace(/<[^>]*>/g, ''); s.turn.node.full = s.turn.text.trim(); }
  if (sc.generationComplete || sc.turnComplete) {
    if (s.turn) { s.turn.over = true; if (sc.turnComplete) s.turn.closed = true; }
    if (sc.turnComplete) {
      const r = sc.turnCompleteReason || '';
      if (BLOCK.test(r) || (!s.turn && !s.cueing && s.me && !sc.interrupted && r && !/NEED_MORE|UNSPEC/.test(r))) { log('막힘 ' + r); notice('인물이 피한 것이 아니라 제미나이가 대답을 막았습니다. 다르게 물어보세요.', 7000); s.quietAt = s.ctx.currentTime; }
      s.cueing = false; if (!s.turn && !s.quietAt) s.quietAt = s.ctx.currentTime;
    }
  }
}
function mine(s, t) {                                       // 내 말 받아쓰기. 상대 말보다 늦게 올 수도 있다
  t = t.replace(/<[^>]*>/g, ''); if (!t) return; s.nudges = 0;
  if (s.turn) { if (s.lastMe && s.ctx.currentTime - s.turn.born < 3) { s.lastMe.t += t; s.lastMe.t = s.lastMe.t.replace(/^\s+/, ''); } else s.pendingMe += t; }
  else { if (!s.me) s.me = add(s.c, 'me', ''); s.me.t = (s.me.t + t).replace(/^\s+/, ''); }
  $('mine').textContent = (s.pendingMe || (s.turn ? s.lastMe && s.lastMe.t : s.me.t) || '').trim();
}
function flushMe(s) { if (s.pendingMe.trim()) { s.me = add(s.c, 'me', s.pendingMe.trim()); } s.pendingMe = ''; }
function startTurn(s) {
  if (s.turn && s.turn.closed && s.pendingMe.trim()) cutTurn(s);   // 내가 끼어들어 물었는데 앞 대답이 아직 나오고 있을 때
  if (s.turn) { s.turn.over = s.turn.closed = false; return; }
  if (!s.me && !s.cueing) s.me = add(s.c, 'me', '');         // 받아쓰기가 아직 안 온 내 말의 자리
  s.lastMe = s.me; s.me = null;
  s.turn = {node: add(s.c, 'you', ''), text: '', segs: [], dur: 0, shown: 0, over: false, born: s.ctx.currentTime}; s.quietAt = 0;
}
function sound(s, b64, mime) {
  const rate = +((mime || '').match(/rate=(\d+)/) || [])[1] || 24000, raw = atob(b64), n = raw.length >> 1, buf = s.ctx.createBuffer(1, Math.max(1, n), rate), d = buf.getChannelData(0);
  for (let i = 0; i < n; i++) { let v = raw.charCodeAt(2 * i) | raw.charCodeAt(2 * i + 1) << 8; if (v > 32767) v -= 65536; d[i] = v / 32768; }
  const src = s.ctx.createBufferSource(); src.buffer = buf; src.connect(s.gain); const at = Math.max(s.ctx.currentTime + (s.turn.segs.length ? .02 : .09), s.playAt); src.start(at); s.playAt = at + buf.duration;
  s.turn.segs.push({at, off: s.turn.dur, d: buf.duration}); s.turn.dur += buf.duration; s.out.push(src); src.onended = () => { s.out = s.out.filter(x => x !== src); };
}
const hush = s => { s.out.forEach(x => { try { x.onended = null; x.stop(); } catch (e) {} }); s.out = []; s.playAt = 0; };
function played(s) { let p = 0; const now = s.ctx.currentTime; for (const g of s.turn.segs) { if (now < g.at) break; p = g.off + Math.min(now - g.at, g.d); } return p; }
function endTurn(s, cutAt) {
  const t = s.turn; if (!t) return; const n = t.node; n.t = t.text.trim(); delete n.full;
  if (cutAt != null) { const cut = t.text.slice(0, cutAt).trim(); if (cut.length < n.t.length) { n.t = cut ? cut + '―' : ''; n.cut = true; } }
  if (!n.t) drop(s.c, n);
  if (s.lastMe && !s.lastMe.t.trim()) { drop(s.c, s.lastMe); } s.lastMe = null;
  s.turn = null; flushMe(s); s.quietAt = s.ctx.currentTime; saveCall(s.c);
}
function cutTurn(s) { if (!s.turn) return; hush(s); endTurn(s, s.turn.shown); }

/* 매 60ms: 자막, 시간, 침묵, 회선 갈기 */
function tick(s) {
  if (S !== s || s.held) return; const now = s.ctx.currentTime, d = now - s.lastTick; s.lastTick = now; s.c.sec += d; s.used = (s.used || 0) + d; if (s.used > 5) { addUsed(s.used); s.used = 0; }
  $('sTime').textContent = mmss(s.c.sec);
  if (s.turn) {
    const t = s.turn, p = played(s), len = t.text.length, whole = t.over && p >= t.dur - .04;
    const est = whole ? len : Math.floor(len * Math.min(1, p / Math.max(.2, t.over ? t.dur : Math.max(t.dur, len / 7.5))));
    if (est > t.shown) { if (/하하|허허|후후|흐흐|ㅎㅎ|ㅋ/.test(t.text.slice(t.shown, est))) s.smile = now + 2.6; t.shown = est; }
    t.node.t = t.text.slice(0, t.shown).trim(); caption(t.text, t.shown, t.node.mark);
    if (whole) { s.captionEnd = now + 2.6; s.lastYou = t.node; endTurn(s); }
  } else {
    if (s.captionEnd && now > s.captionEnd) { $('cap').classList.add('gone'); s.captionEnd = 0; }
    const still = s.quietAt && now - Math.max(s.quietAt, s.micAt);
    if (still > SILENCE && s.nudges < 2 && !s.me && !s.busy && s.line) { s.nudges++; cue(s, s.nudges === 1 ? '(작가가 말없이 있다. 침묵이 흐른다. 방금 하던 이야기를 조금 더 하거나, 옆으로 새거나, 그냥 짧게 숨만 고를 수도 있다.)' : '(침묵이 아직 이어진다.)'); }
  }
  const rest = !s.turn && !s.me && !s.cueing && s.quietAt && now - Math.max(s.quietAt, s.micAt) > .9;
  if (s.reseat && !s.busy && (rest || now > s.reseat)) { log('10분마다 하는 회선 갈기'); relink(s, null); }
  else if (rest && !s.busy && s.line && s.line.open && s.deep != null && now > (s.softAt || 0) && level(s.c) > s.deep) { log('가까워짐 ' + level(s.c)); relink(s, null, true); }
  mood(s, now);
}
function mood(s, now) {
  const talkNow = s.turn && played(s) > 0 && s.out.length, me = now - s.micAt < 1.2 && !talkNow;
  setFace(now < s.smile ? 'smile' : talkNow ? 'base' : me ? 'hear' : (s.quietAt && now - Math.max(s.quietAt, s.micAt) > 4 ? 'quiet' : 'hear'));
  sway(s, now, talkNow);
}

const STILL = matchMedia('(prefers-reduced-motion: reduce)');
function sway(s, now, talking) {                            // 손에 든 폰의 흔들림, 숨, 말할 때의 고갯짓. 멈추면 그 자리에서 굳는다
  if (STILL.matches) return; let m = 0; if (talking && s.level) { const a = new Uint8Array(s.level.frequencyBinCount); s.level.getByteTimeDomainData(a); for (const v of a) m = Math.max(m, Math.abs(v - 128)); m /= 128; }
  const k = s.nod = (s.nod || 0) * .74 + m * .26, w = Math.sin;
  $('face').style.transform = `translate(${(w(now * .31) * .9 + w(now * .83 + 1) * .35).toFixed(2)}%,${(w(now * .47 + 2) * .5 + w(now * 1.12) * .22 - k * 1.1).toFixed(2)}%) rotate(${(w(now * .23) * .3 + k * .7 * w(now * 2.3)).toFixed(3)}deg) scale(${(1.06 + w(now * 1.12) * .004 + k * .012).toFixed(4)})`;
}

/* 자막: 말과 같은 속도로. 한 번에 한두 줄 */
function units(t) {
  const out = []; let a = 0;
  for (let i = 0; i < t.length; i++) { const n = i + 1 - a, end = /[.?!…]/.test(t[i]) && !/[.?!…]/.test(t[i + 1] || ''); if ((end && n > 5) || (n > 26 && /[ ,]/.test(t[i])) || n > 44) { out.push([a, i + 1]); a = i + 1; } }
  if (a < t.length) out.push([a, t.length]); return out;
}
function caption(t, shown, mark) {
  const c = $('cap'); if (!t) { c.replaceChildren(); c.classList.add('gone'); return; }
  const u = units(t).find(([a, b]) => shown <= b) || [0, t.length], txt = t.slice(u[0], u[1]), k = Math.max(0, shown - u[0]);
  c.classList.toggle('gone', !shown); c.classList.toggle('marked', !!mark); c.replaceChildren(el('span', {textContent: txt.slice(0, k).replace(/^\s+/, '')}), el('i', {textContent: txt.slice(k)}));
}
$('cap').onclick = () => { if (!S) return; const n = S.turn ? S.turn.node : S.lastYou; if (!n) return; n.mark = !n.mark; $('cap').classList.toggle('marked', n.mark); saveCall(S.c); };
function say(t) { $('say').textContent = t; $('stage').classList.toggle('calling', !!t); for (const b of $('ctl').children) b.hidden = !!t && b.id !== 'bHang'; camBtn(); }
let nT = 0; function notice(t, ms) { clearTimeout(nT); $('notice').textContent = t; $('notice').hidden = !t; if (ms) nT = setTimeout(() => { $('notice').hidden = true; }, ms); }

/* ---------- 멈춤과 되감기 ---------- */
function hold(msg) {
  const s = S; if (!s || s.held || !s.ctx) return; s.held = true; s.msg = msg || ''; s.ctx.suspend(); if (s.mic) s.mic.getTracks().forEach(t => { t.enabled = false; }); if (s.cam) s.cam.getTracks().forEach(t => { t.enabled = false; }); if (s.rec && s.rec.r.state === 'recording') s.rec.r.pause();
  if (s.lock) { s.lock.release().catch(() => {}); s.lock = null; }
  if (s.turn) s.turn.node.cut = true; s.c.state = 'held'; saveCall(s.c); s.rewind = null; scrollTo(0, 0); $('desk').dataset.call = ''; document.body.classList.add('held'); $('desk').hidden = false; paintDesk();
}
async function go() {                                       // 이어서 통화
  const s = S; if (!s || !s.held || s.busy) return; const memo = ($('memo') && $('memo').value || '').trim();
  s.busy = true; const b = $('goBtn'); if (b) { b.disabled = true; b.textContent = '잇는 중'; }
  try {
    let fresh = false;
    if (s.rewind) {
      const keep = s.rewind; hush(s); if (s.turn) { s.turn.node.t = s.turn.text.slice(0, s.turn.shown).trim(); delete s.turn.node.full; s.turn = null; } s.me = s.lastMe = null; s.pendingMe = '';
      if (s.line) s.line.close(); s.line = null; s.handle = null; s.c.head = keep.up; if (memo) add(s.c, 'memo', memo); fresh = !talk(s.c).length; $('mine').textContent = ''; caption('');
    } else if (memo) { if (s.turn) { const n = {id: s.c.next++, up: s.turn.node.up, who: 'memo', t: memo, at: Math.round(s.c.sec)}; s.c.nodes.push(n); s.turn.node.up = n.id; } else { s.me = null; add(s.c, 'memo', memo); } }
    if (!s.line || !s.line.open) { const h = live(s.handle || grip(s.line)); const l = await connect(s.c, s.rewind ? null : h); if (S !== s) { l.close(); return; } attach(s, l); s.handle = null; }
    const wasRewind = s.rewind; s.rewind = null; s.held = false; if (s.turn) delete s.turn.node.cut; s.c.state = 'live'; if (s.mic) s.mic.getTracks().forEach(t => { t.enabled = true; }); if (s.cam) s.cam.getTracks().forEach(t => { t.enabled = true; });
    document.body.classList.remove('held'); $('desk').hidden = true; $('bar').hidden = true; await s.ctx.resume(); s.lastTick = s.ctx.currentTime; if (s.rec && s.rec.r.state === 'paused') s.rec.r.resume(); wake(s);
    if (wasRewind) { s.nudges = 0; if (fresh) cue(s, '(전화벨이 울린다. 전화를 받는다.)'); else s.quietAt = s.ctx.currentTime; }
    saveCall(s.c);
  } catch (e) { if (S === s) { s.msg = e.kind === 'quota' ? '오늘 무료로 쓸 수 있는 통화를 다 썼습니다. 그쪽 시간은 그대로 멈춰 있습니다.' : why(e); paintDesk(memo); } }
  finally { s.busy = false; }
}
function hang() { const s = S; if (!s) return; if (s.turn) endTurn(s, s.turn.shown); s.c.state = 'done'; if (s.me && !s.me.t.trim()) drop(s.c, s.me); const memo = s.held && $('memo') ? $('memo').value.trim() : ''; if (memo) add(s.c, 'memo', memo); const c = s.c, rec = s.rec; if (!c.nodes.some(n => n.t.trim())) { idb('calls', 'readwrite', x => x.delete(c.id)).catch(() => {}); teardown(); return home(); } saveCall(c); teardown(); if (rec) lastRec = {id: c.id, rec}; read(c); }
let lastRec = null;
function teardown() {
  const s = S; S = null; document.body.classList.remove('held'); $('ask').hidden = true; notice(''); closeCam(s); if (!s) return; clearInterval(s.timer); if (s.used) addUsed(s.used); if (s.line) s.line.close();
  if (s.rec && s.rec.r.state !== 'inactive') s.rec.r.stop(); if (s.mic) s.mic.getTracks().forEach(t => t.stop()); if (s.lock) s.lock.release().catch(() => {}); if (s.ctx) setTimeout(() => s.ctx.close().catch(() => {}), 300);
}

/* 대사 목록: 멈췄을 때와 끊은 뒤에 같이 쓴다 */
let opened = null;
function lineList(c, inCall) {
  const p = path(c).filter(n => n.t.trim()), cutAt = inCall && S.rewind ? p.findIndex(n => n.id === S.rewind.id) : -1, ul = el('ol', {class: 'lines'});
  p.forEach((n, i) => {
    const first = n.who === 'you' && (!i || p[i - 1].who !== 'you'), li = el('li', {class: [n.who === 'you' ? 'you' : '', first ? 'first' : '', n.who === 'me' ? 'me' : n.who === 'memo' ? 'memo-l' : '', n.mark ? 'marked' : '', cutAt >= 0 && i >= cutAt ? 'off' : '', i === cutAt ? 'cut' : ''].filter(Boolean).join(' ')},
      first && ava(person(c.pid)), first && el('span', {class: 'nm', textContent: person(c.pid).name}),
      el('button', {class: 't', textContent: n.t, 'aria-expanded': String(opened === n.id), onclick: () => { opened = opened === n.id ? null : n.id; repaint(c); }}));
    if (opened === n.id) {
      const acts = el('div', {class: 'acts'});
      if (n.who !== 'memo') acts.append(el('button', {class: 'btn', textContent: n.mark ? '표시 지우기' : '표시', onclick: () => { n.mark = !n.mark; saveCall(c); opened = null; repaint(c); }}));
      if (inCall && n.who !== 'memo') acts.append(el('button', {class: 'btn', textContent: n.who === 'me' ? '이 질문 앞으로 되감기' : '이 대답을 부른 질문 앞으로 되감기', onclick: () => { let k = i; if (n.who === 'you') while (k > 0 && p[k].who !== 'me') k--; S.rewind = p[k]; opened = null; paintDesk($('memo').value); }}));
      if (n.who === 'memo') acts.append(el('button', {class: 'btn', textContent: '메모 지우기', onclick: () => { drop(c, n); saveCall(c); opened = null; repaint(c); }}));
      li.append(acts);
    }
    ul.append(li);
  });
  return ul;
}
const repaint = c => S && S.held ? paintDesk($('memo').value) : read(c);
function paintDesk(memo) {
  const s = S, box = $('desk').querySelector('.lines'), y = box ? box.scrollTop : 0, first = $('desk').dataset.call !== 'held'; $('desk').dataset.call = 'held';
  $('desk').replaceChildren(
    el('div', {class: 'deskhead'}, el('h1', {textContent: `${s.p.name} 씨의 시간이 멈췄습니다`}), el('p', {textContent: s.msg || (s.rewind ? '붉은 줄 아래의 말은 없던 일이 됩니다. 기록에는 다른 갈래로 남습니다.' : `${mmss(s.c.sec)}에서 멈췄습니다. 상대는 모릅니다.`)}),
      el('textarea', {id: 'memo', class: 'memo', rows: 2, placeholder: '이 자리에 남길 메모', 'aria-label': '메모', value: memo || ''})),
    lineList(s.c, true));
  $('bar').hidden = false; $('barIn').replaceChildren(
    s.rewind ? el('button', {class: 'btn', textContent: '되감기 취소', onclick: () => { s.rewind = null; paintDesk($('memo').value); }}) : el('button', {class: 'btn red', textContent: '끊기', onclick: hang}),
    el('button', {class: 'btn go', id: 'goBtn', textContent: s.rewind ? '여기서부터 다시 묻기' : '이어서 통화', onclick: go}));
  const now = $('desk').querySelector('.lines'), cut = now.querySelector('.cut'); if (cut && s.shownCut !== s.rewind.id) { s.shownCut = s.rewind.id; cut.scrollIntoView({block: 'center'}); } else now.scrollTop = first ? 1e6 : y;
}

/* ---------- 문서 ---------- */
const curl = t => t.replace(/(^|[\s(\[“‘])"/g, '$1“').replace(/"/g, '”').replace(/(^|[\s(\[“])'/g, '$1‘').replace(/'/g, '’').replace(/\.\.\./g, '…');
const stamp = ms => { const d = new Date(ms), z = n => String(n).padStart(2, '0'); return `${d.getFullYear()}-${z(d.getMonth() + 1)}-${z(d.getDate())} ${z(d.getHours())}${z(d.getMinutes())}`; };
function paragraphs(c, only) {
  const p = person(c.pid), row = n => ({runs: n.who === 'memo' ? [{t: '메모  ', b: true}, {t: curl(n.t), i: true}] : [{t: (n.who === 'me' ? '나' : p.name) + '  ', b: true}, {t: curl(n.t)}], chap: false}), gap = {runs: [], chap: false};
  const out = [{runs: [{t: `${p.name}와의 통화`}], chap: true}, {runs: [{t: `${new Date(c.id).getFullYear()}년 ${when(c.id)}, ${mmss(c.sec)}${only ? ', 표시한 대목' : ''}`}], chap: false}, {runs: [{t: '가상의 인물과 나눈 통화다. 실제 인물의 말이 아니다.'}], chap: false}, gap];
  const main = path(c).filter(n => n.t.trim());
  if (only) { c.nodes.filter(n => n.mark && n.t.trim()).forEach(n => { const m = byId(c); let q = m[n.up]; while (q && q.who === 'memo') q = m[q.up]; if (n.who === 'you' && q && q.who === 'me' && !q.mark) out.push(row(q)); out.push(row(n), gap); }); return out; }
  main.forEach(n => out.push(row(n)));
  branches(c).filter(b => b.seg.some(n => n.t.trim())).forEach((b, i) => { out.push(gap, {runs: [{t: `되감기 전의 갈래 ${i + 1}`}], chap: true}); if (b.after) out.push({runs: [{t: `“${curl(b.after.t).slice(0, 40)}” 다음에 이어졌던 말`}], chap: false}); b.seg.filter(n => n.t.trim()).forEach(n => out.push(row(n))); });
  return out;
}
function give(blob, name) { const a = el('a', {href: URL.createObjectURL(blob), download: name}); document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 30000); }
async function toDoc(c, only, withSound) {
  const p = person(c.pid), name = `${p.name} 통화 ${stamp(c.id)}`, raw = await Hangul.writeHwpx(paragraphs(c, only), {font: 'KoPub바탕체 Light', pt: 11, lh: 1.8, indent: false, ls: 0, wrap: 'word', title: name}, HWPX_T);
  give(raw instanceof Blob ? raw : new Blob([raw], {type: 'application/hwp+zip'}), name + (only ? ' 표시한 대목' : '') + '.hwpx');
  if (withSound && lastRec && lastRec.id === c.id) setTimeout(() => give(new Blob(lastRec.rec.chunks, {type: lastRec.rec.type}), name + (/mp4/.test(lastRec.rec.type) ? '.m4a' : '.webm')), 900);
}

/* ---------- 화면 ---------- */
function show(v) { $('home').hidden = $('tabs').hidden = v !== 'home'; $('desk').hidden = v !== 'desk'; $('stage').hidden = v !== 'stage'; $('bar').hidden = true; if (v !== 'stage') $('desk').dataset.call = ''; document.querySelector('meta[name=theme-color]').content = v === 'stage' ? '#111b1a' : v === 'desk' ? '#ced6d3' : '#fbfcfb'; }
function read(c) {                                          // 끊은 뒤 또는 최근 통화에서 열기
  const p = person(c.pid), y = $('desk').dataset.call === String(c.id) ? scrollY : 0; sub(); show('desk'); $('desk').dataset.call = String(c.id); const marks = c.nodes.filter(n => n.mark).length, hasRec = lastRec && lastRec.id === c.id; let done;
  const snd = hasRec ? el('input', {type: 'checkbox'}) : null, save = only => { toDoc(c, only, snd && snd.checked).then(() => { done.textContent = '폰의 다운로드 폴더에 저장했습니다.'; }).catch(e => { log('문서 ' + e.message); done.textContent = '문서를 만들지 못했습니다. ' + e.message; }); };
  $('desk').replaceChildren(
    el('div', {class: 'roomhead'}, el('button', {class: 'ib', 'aria-label': '대화 목록으로', onclick: leave}, ic('back')), el('div', {}, el('h1', {textContent: p.name}), el('p', {textContent: `${when(c.id)}, 영상통화 ${mmss(c.sec)}`}))),
    el('div', {class: 'save'}, el('h2', {textContent: '문서로 남기기'}), el('div', {class: 'row'}, el('button', {class: 'btn', textContent: '전체', onclick: () => save(false)}), el('button', {class: 'btn', textContent: marks ? `표시한 대목 ${marks}곳` : '표시한 대목', disabled: !marks, style: marks ? '' : 'opacity:.45', onclick: () => save(true)})),
      hasRec && el('label', {class: 'check'}, snd, '소리도 함께 (이 화면을 떠나면 소리는 사라집니다)'), done = el('p', {class: 'hint', role: 'status', textContent: '남기지 않아도 대사는 이 기기의 대화 목록에 있습니다.'})),
    lineList(c, false),
    el('details', {class: 'sec'}, el('summary', {textContent: '이 인물의 바탕이 된 자료'}), el('p', {textContent: '여러 사람의 공개된 인터뷰와 글에서 모은 것을 한 인물로 새로 지었습니다. 사사로운 이야기는 지어낸 것입니다.'}), el('ul', {}, p.sources.map(([t, u]) => el('li', {}, el('a', {href: u, target: '_blank', rel: 'noopener noreferrer', textContent: t}))))),
    el('div', {class: 'row'}, el('button', {class: 'btn dim', textContent: '이 통화 지우기', onclick: async e => { if (e.target.dataset.sure) { await idb('calls', 'readwrite', s => s.delete(c.id)); leave(); } else { e.target.dataset.sure = 1; e.target.textContent = '정말 지우기'; } }})));
  $('bar').hidden = false; $('barIn').replaceChildren(el('button', {class: 'btn', textContent: '대화 목록', onclick: leave}), el('button', {class: 'btn go', textContent: '끊긴 데서 이어서 통화', onclick: () => { lastRec = null; openCall(c, false); }})); scrollTo(0, y);
}
const leave = () => { lastRec = null; opened = null; home('', '', 'talks'); scrollTo(0, 0); };

/* 얼굴 */
let faces = {}, faceUrls = [];
async function loadFaces(pid) { faceUrls.forEach(URL.revokeObjectURL); faceUrls = []; faces = {}; for (const [k] of SLOTS) { const b = await idb('faces', 'readonly', s => s.get(pid + '-' + k)).catch(() => null); if (b) { faces[k] = URL.createObjectURL(b); faceUrls.push(faces[k]); } } return faces; }
const NOBODY = '<svg viewBox="0 0 300 400" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><defs><linearGradient id="w" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5c6f6b"/><stop offset="1" stop-color="#1f2c2a"/></linearGradient><filter id="b" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="5"/></filter></defs><rect width="300" height="400" fill="url(#w)"/><g filter="url(#b)"><rect x="66" y="52" width="150" height="196" fill="#d5dfdb"/><rect x="138" y="52" width="5" height="196" fill="#7d8f8a"/><rect x="66" y="146" width="150" height="4" fill="#7d8f8a"/><path d="M66 52h34c-8 60-10 130-8 196H66z" fill="#aebdb8"/><path d="M176 158c20 0 31 15 31 36 0 11-3 21-8 29 31 8 50 32 54 74l3 40H96l3-40c4-42 24-66 55-74-6-8-9-18-9-29 0-21 11-36 31-36z" fill="#1c2725"/><rect x="-10" y="318" width="320" height="92" fill="#2a3734"/><rect x="60" y="298" width="20" height="24" rx="3" fill="#8b9a95"/></g></svg>';
async function paintFace(pid) {
  await loadFaces(pid); const f = $('face'); f.replaceChildren(); const any = faces.base || faces.hear || faces.smile || faces.quiet;
  if (!any) { const d = el('div', {class: 'none'}); d.innerHTML = NOBODY; f.append(d); return; }
  for (const [k] of SLOTS) if (faces[k]) f.append(el('img', {src: faces[k], alt: '', 'data-k': k})); setFace.now = ''; setFace('base');
}
function setFace(k) { if (setFace.now === k) return; setFace.now = k; const im = [...$('face').querySelectorAll('img')]; if (!im.length) return; const hit = im.find(i => i.dataset.k === k) || im.find(i => i.dataset.k === 'base') || im[0]; im.forEach(i => i.classList.toggle('on', i === hit)); }
async function shrink(file) { const b = await createImageBitmap(file), r = Math.min(1, 1400 / Math.max(b.width, b.height)), c = el('canvas', {width: Math.round(b.width * r), height: Math.round(b.height * r)}); c.getContext('2d').drawImage(b, 0, 0, c.width, c.height); return new Promise((res, rej) => c.toBlob(x => x ? res(x) : rej(new Error('그림을 읽지 못함')), 'image/jpeg', .9)); }
async function copy(t, b, said = '복사했습니다') { const old = b.textContent; try { await navigator.clipboard.writeText(t); b.textContent = said; } catch (e) { b.textContent = '복사하지 못했습니다'; } setTimeout(() => { b.textContent = old; }, 1800); }

/* 그림 단추 */
const IC = {
  person: '<circle cx="12" cy="8" r="3.7"/><path d="M4.6 20c.6-4.3 3.4-6.5 7.4-6.5s6.8 2.2 7.4 6.5"/>', talk: '<path d="M4 5h16v11.5h-8.6L7 20.2v-3.7H4z"/>', more: '<path d="M4 7.5h8M18 7.5h2M4 16.5h2M12 16.5h8"/><circle cx="15" cy="7.5" r="2.6"/><circle cx="9" cy="16.5" r="2.6"/>',
  video: '<rect x="2.8" y="6.4" width="12.8" height="11.2" rx="2.4"/><path d="M15.6 10.8 21 7.6v8.8l-5.4-3.2"/>', back: '<path d="M14.6 5 7.8 12l6.8 7"/>'
};
const ic = k => { const e = el('span', {class: 'ic', 'aria-hidden': 'true'}); e.innerHTML = `<svg viewBox="0 0 24 24">${IC[k]}</svg>`; return e; };
let nth = 0; const shadow = () => { const n = 'v' + (++nth); return NOBODY.replace('id="w"', `id="w${n}"`).replace('id="b"', `id="b${n}"`).replace('#w)', `#w${n})`).replace('#b)', `#b${n})`); };
function ava(p) { const d = el('span', {class: 'ava'}); if (faces.base) d.append(el('img', {src: faces.base, alt: ''})); else d.innerHTML = shadow(); return d; }

/* 뒤로 가기: 통화 중이면 나가지 않고 멈춘다 */
function sub() { if (!(history.state && history.state.sub)) history.pushState({sub: 1}, ''); }
addEventListener('popstate', () => { if (S) { if (!S.held && S.line) hold(); history.pushState({sub: 1}, ''); return; } const from = $('desk').hidden ? 'friends' : 'talks'; lastRec = null; opened = null; home('', '', from); scrollTo(0, 0); });

/* 첫 화면: 친구, 대화, 설정 */
let tab = 'friends';
const clock = ms => { const d = new Date(ms), t = new Date(); return d.toDateString() === t.toDateString() ? d.toLocaleTimeString('ko-KR', {hour: 'numeric', minute: '2-digit'}) : d.toLocaleDateString('ko-KR', {month: 'long', day: 'numeric'}); };
const callTo = p => { if (!getKey()) return home('전화를 걸려면 제미나이 키가 먼저 있어야 합니다.', 'key'); openCall({id: Date.now(), pid: p.id, nodes: [], next: 1, head: 0, sec: 0, mood: pickMood(p), state: 'live'}, true); };
async function home(msg, kind, to) {
  if (to) tab = to; if (kind === 'key') tab = 'more';
  const p = PEOPLE[0]; show('home'); const f = await loadFaces(p.id), calls = (await allCalls()).filter(c => c.pid === p.id); if (S) return;
  const alarm = msg ? el('p', {class: 'alarm', role: 'alert', textContent: msg}) : null, go = t => () => { home('', '', t); scrollTo(0, 0); };
  $('home').className = 'wrap at-' + tab;
  $('tabs').replaceChildren(...[['friends', 'person', '친구'], ['talks', 'talk', '대화'], ['more', 'more', '설정']].map(([t, i, name]) => el('button', {'aria-current': tab === t || (tab === 'profile' && t === 'friends') ? 'page' : 'false', onclick: go(t)}, ic(i), name)));
  const mins = Math.round((used[dayKey()] || 0) / 60);
  const page = {
    friends: () => [el('h1', {class: 'title', textContent: '친구'}), alarm,
      el('ul', {class: 'people mine-row'}, el('li', {}, el('button', {class: 'person', onclick: go('more')}, el('span', {class: 'ava me'}, ic('person')), el('span', {class: 'who'}, el('b', {textContent: '나'}), el('em', {textContent: mins ? `오늘 ${mins}분 통화함` : '오늘은 아직 통화하지 않음'}))))),
      el('h2', {class: 'count', textContent: `친구 ${PEOPLE.length}`}),
      el('ul', {class: 'people'}, el('li', {}, el('button', {class: 'person', onclick: () => { sub(); go('profile')(); }}, ava(p), el('span', {class: 'who'}, el('b', {textContent: p.name}), el('em', {textContent: p.status}))), el('button', {class: 'vcall', 'aria-label': p.name + '에게 영상통화', onclick: () => callTo(p)}, ic('video'))))],
    talks: () => [el('h1', {class: 'title', textContent: '대화'}), alarm,
      calls.length ? el('ul', {class: 'people list'}, calls.map(c => { const last = path(c).filter(n => n.who !== 'memo' && n.t.trim()).pop(); return el('li', {}, el('button', {class: 'person', onclick: () => { opened = null; read(c); }}, ava(p), el('span', {class: 'who'}, el('b', {textContent: p.name}), el('em', {textContent: last ? last.t : '나눈 말이 없습니다'})), el('span', {class: 'side'}, clock(c.id), el('br'), mmss(c.sec) + (c.state === 'done' ? '' : ' 멈춤')))); }))
        : el('p', {class: 'empty', textContent: '아직 나눈 대화가 없습니다. 친구에게 영상통화를 걸면 여기에 남습니다.'})],
    profile: () => { const top = el('div', {class: 'cover'}); if (f.base) top.append(el('img', {src: f.base, alt: p.name + '의 얼굴'})); else top.innerHTML = shadow();
      top.append(el('button', {class: 'ib', 'aria-label': '친구 목록으로', onclick: go('friends')}, ic('back')), el('div', {class: 'plate'}, el('h1', {textContent: p.name}), el('p', {textContent: p.status})));
      return [top, alarm, el('div', {class: 'two'}, el('button', {class: 'big vcall2', onclick: () => callTo(p)}, ic('video'), '영상통화'), el('button', {class: 'big quiet', onclick: go('talks')}, ic('talk'), '지난 대화')),
        el('p', {class: 'about', textContent: p.line}), el('p', {class: 'hint', textContent: p.wont}),
        el('div', {class: 'sec'}, el('h2', {textContent: '얼굴 사진'}), el('p', {textContent: '주문서를 복사해 제미나이 앱에 붙이면 사진이 나옵니다. 저장한 뒤 아래 칸을 눌러 넣으세요. 한 장만 넣어도 됩니다.'}),
          el('div', {class: 'row'}, el('button', {class: 'btn', textContent: '첫 장 주문서 복사', onclick: e => copy(p.facePrompt, e.target)}), el('button', {class: 'btn', textContent: '표정 세 장 주문서 복사', onclick: e => copy(FACE_MORE, e.target)})),
          el('div', {class: 'slots'}, SLOTS.map(([k, name]) => { const box = el('span', {class: 'box'}); if (f[k]) box.append(el('img', {src: f[k], alt: ''})); return el('label', {class: 'slot' + (f[k] ? ' on' : '')}, box, name, el('input', {type: 'file', accept: 'image/*', 'aria-label': name + ' 얼굴 사진', onchange: async e => { const file = e.target.files[0]; if (!file) return; try { const b = await shrink(file); await idb('faces', 'readwrite', s => s.put(b, p.id + '-' + k)); home(); } catch (x) { home('그림을 읽지 못했습니다. 다른 사진을 넣어 주세요.'); } }})); })),
          Object.keys(f).length ? el('div', {class: 'row'}, el('button', {class: 'btn dim', textContent: '사진 모두 빼기', onclick: async () => { for (const [k] of SLOTS) await idb('faces', 'readwrite', s => s.delete(p.id + '-' + k)); home(); }})) : null),
        el('div', {class: 'sec'}, el('h2', {textContent: '목소리'}), (() => { const sel = el('select', {class: 'field', 'aria-label': '목소리'}, p.voices.map(([v, d]) => el('option', {value: v, textContent: `${v}, ${d}`}))); sel.value = ls.get('voice-' + p.id) || p.voice; sel.onchange = () => ls.set('voice-' + p.id, sel.value); return sel; })())]; },
    more: () => { const need = !getKey() || kind === 'key', keyIn = el('input', {class: 'field', type: 'password', autocomplete: 'off', placeholder: '제미나이 키', 'aria-label': '제미나이 키'}), cam = el('input', {type: 'checkbox', checked: camOn(), onchange: () => ls.set('cam', cam.checked ? 'on' : 'off')});
      return [el('h1', {class: 'title', textContent: '설정'}), alarm,
        el('div', {class: 'sec'}, el('h2', {textContent: '내 카메라'}), el('label', {class: 'check'}, cam, '통화 화면 구석에 내 모습 보이기'), el('p', {class: 'hint', textContent: '내 모습은 이 화면에만 보입니다. 상대에게도, 구글에도 보내지 않고 저장하지도 않습니다.'})),
        el('div', {class: 'sec'}, el('h2', {textContent: '제미나이 키'}), need ? el('div', {}, keyIn, el('div', {class: 'row'}, el('button', {class: 'btn go', textContent: '키 저장', onclick: () => { if (keyIn.value.trim()) { ls.set('key', keyIn.value.trim()); home('', '', 'friends'); } }}))) : el('div', {class: 'row'}, el('button', {class: 'btn dim', textContent: '제미나이 키 바꾸기', onclick: () => home('', 'key')})),
          el('p', {class: 'hint', textContent: '무료로 쓰는 동안 구글이 통화 내용을 서비스 개선에 쓸 수 있습니다. 발표 전 작품의 줄거리나 실제 사람 이야기는 하지 않는 편이 좋습니다.'})),
        el('div', {class: 'sec'}, el('h2', {textContent: '통화가 이상할 때'}), el('p', {class: 'hint', textContent: '이어폰을 끼면 상대가 자기 목소리에 말을 멈추지 않습니다. 그래도 이상하면 아래 기록을 복사해 보내 주세요. 키와 대사는 들어 있지 않습니다.'}), el('div', {class: 'row'}, el('button', {class: 'btn dim', textContent: '통화 상태 기록 복사', onclick: e => copy(logs.join('\n') || '기록 없음', e.target)})))]; }
  };
  $('home').replaceChildren(...page[tab]().filter(Boolean));
}

/* 단추 */
$('bHold').onclick = () => hold(); $('bHang').onclick = hang;
$('bSub').onclick = () => { const off = $('stage').classList.toggle('nosub'); $('bSub').setAttribute('aria-pressed', String(!off)); $('bSub').setAttribute('aria-label', off ? '자막 켜기' : '자막 끄기'); };
$('bCam').onclick = () => { const s = S; if (!s) return; if (s.cam) { ls.set('cam', 'off'); closeCam(s); camBtn(); } else { ls.set('cam', 'on'); s.camAsk = true; openCam(s); } };
$('bAsk').onclick = () => { $('ask').hidden = false; $('askT').focus(); }; $('askX').onclick = () => { $('ask').hidden = true; };
$('ask').onsubmit = e => { e.preventDefault(); const s = S, t = $('askT').value.trim(); if (!s || !s.line || s.held || !t) return; $('askT').value = ''; if (s.turn) { if (!s.turn.over) s.deaf = s.ctx.currentTime + 1.5; cutTurn(s); } if (s.me && !s.me.t.trim()) drop(s.c, s.me); s.me = add(s.c, 'me', t); s.nudges = 0; $('mine').textContent = t; s.quietAt = 0; s.line.send({clientContent: {turns: [{role: 'user', parts: [{text: t}]}], turnComplete: true}}); };
addEventListener('pagehide', () => { if (S) { if (S.turn) { S.turn.node.t = S.turn.text.slice(0, S.turn.shown).trim(); S.turn.node.cut = true; delete S.turn.node.full; } S.c.state = 'held'; saveCall(S.c); if (S.used) { addUsed(S.used); S.used = 0; } } });
if (LOCAL) window.__call = {level, brief, pickMood, nowIs, get S() { return S; }, path, branches, paragraphs, units, connect, hold, go};
if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(() => {});
home();
})();
