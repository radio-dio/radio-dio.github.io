/* 「내려야 한다」: 7시 57분에서 8시 10분까지, 되풀이되는 아침 */
(() => {
'use strict';
const $ = id => document.getElementById(id), K = STORY;
const el = (tag, props = {}, ...kids) => { const e = document.createElement(tag); for (const [k, v] of Object.entries(props)) { if (k === 'class') e.className = v; else if (k in e) e[k] = v; else e.setAttribute(k, v); } e.append(...kids.flat().filter(x => x != null && x !== false)); return e; };
const RATE = LOCAL && +qs.get('rate') || 1;                 // 시험할 때만 시계를 빠르게
const T8 = 180, T810 = 780, T811 = 840, M0 = 57;            // 7시 57분부터 센 초

/* 남는 것: 지난 아침들. 이 기기에만 */
const blank = () => ({loop: 1, past: [], ended: false, talks: 0, knew: 0, shared: []});
let P = blank(); try { P = Object.assign(P, JSON.parse(ls.get('train') || '{}')); } catch (e) {}
const keep = () => ls.set('train', JSON.stringify({...P, past: P.past.slice(-40)}));

let G = null, ctx = null, A = {}, call = null, amb = null, timer = 0, lastNow = 0, lock = null;
const fresh = () => ({T: 0, speed: 1, run: false, mode: 'phone', missed: 0, odd: false, texts: [], reads: 1, solved: false, asked: false, off: false, left: false, known: false, lastCue: false, crash: false, jumped: 0, said: [], after: 0, ringing: null, calls: 0});

/* ---------- 소리 ---------- */
async function sounds() { await Promise.all(['ride', 'platform', 'depart', 'crash', 'siren'].map(async n => { try { A[n] = await ctx.decodeAudioData(await (await fetch(n + '.mp3')).arrayBuffer()); } catch (e) { log('소리 ' + n + ' ' + e.name); } })); }
function fx(name, vol, o = {}) { if (!A[name]) return {stop() {}, rate() {}, vol() {}}; const s = ctx.createBufferSource(), g = ctx.createGain(); s.buffer = A[name]; g.gain.value = 0; s.connect(g); g.connect(ctx.destination); if (o.loop) { s.loop = true; s.loopStart = .05; s.loopEnd = A[name].duration - .03; } s.start(0, o.from || 0); g.gain.setTargetAtTime(vol, ctx.currentTime, o.in || .02); return {stop(f = .05) { try { g.gain.setTargetAtTime(0, ctx.currentTime, f); s.stop(ctx.currentTime + f * 6); } catch (e) {} }, now() { try { s.stop(); g.disconnect(); } catch (e) {} }, rate(r, k = 2) { s.playbackRate.setTargetAtTime(r, ctx.currentTime, k); }, vol(v, k = .6) { g.gain.setTargetAtTime(v, ctx.currentTime, k); }}; }
function beep(fs, on, off, vol) { const g = ctx.createGain(); g.gain.value = 0; g.connect(ctx.destination); const os = fs.map(f => { const o = ctx.createOscillator(); o.frequency.value = f; o.connect(g); o.start(); return o; }), t = ctx.currentTime + .15; for (let i = 0; i < 40; i++) { g.gain.setTargetAtTime(vol, t + i * (on + off), .008); g.gain.setTargetAtTime(0, t + i * (on + off) + on, .008); } return () => { try { g.gain.cancelScheduledValues(0); g.gain.setTargetAtTime(0, ctx.currentTime, .01); os.forEach(o => o.stop(ctx.currentTime + .08)); } catch (e) {} }; }
const ringback = () => beep([440, 480], 1, 2, .05), buzz = () => beep([92, 184], .42, .9, .2);
const ambience = n => { if (amb) amb.stop(.25); amb = n ? fx(n, n === 'ride' ? .2 : .15, {loop: true, in: .5}) : null; };

/* ---------- 화면 ---------- */
const SEC = ['cover', 'phone', 'text', 'mem', 'ring', 'call', 'dead', 'end'];
function show(v) { SEC.forEach(s => { $(s).hidden = s !== v; }); if (v !== 'call') View.stop(); }
const mix = (a, b, k) => '#' + [0, 1, 2].map(i => Math.round(parseInt(a.substr(1 + 2 * i, 2), 16) * (1 - k) + parseInt(b.substr(1 + 2 * i, 2), 16) * k).toString(16).padStart(2, '0')).join('');
let skyAt = -1;
function sky(T) { const k = Math.min(1, T / T811), q = Math.round(k * 120); if (q === skyAt) return; skyAt = q; const a = mix('#1c2637', '#4b5c6b', k), b = mix('#293649', '#6b6f72', k), r = document.documentElement.style; r.setProperty('--sky', a); r.setProperty('--sky2', b); document.querySelector('meta[name=theme-color]').content = a; }
function face(T) { const m = Math.floor(T / 60) + M0, h = 7 + Math.floor(m / 60), t = h + ':' + String(m % 60).padStart(2, '0'), s = String(Math.floor(T % 60)).padStart(2, '0'); for (const id of ['clk', 'clk2']) { const [a, b] = $(id).children; if (a.textContent !== t) a.textContent = t; if (b.textContent !== s) b.textContent = s; } for (const x of document.querySelectorAll('.tm')) if (x.textContent !== t) x.textContent = t; }
const clockText = T => { const m = Math.floor(T / 60) + M0; return (7 + Math.floor(m / 60)) + ':' + String(m % 60).padStart(2, '0'); };
const stat = t => { $('stat').textContent = t; };
function phone() {
  show('phone'); G.mode = 'phone'; $('kIdle').hidden = false; $('kRing').hidden = true; $('bMem').hidden = !P.past.length && !G.said.length; const w = $('bWait'); w.hidden = false;
  w.textContent = G.off ? '' : G.T < T8 ? '8시까지 기다리기' : '그냥 기다리기'; w.hidden = G.off; $('bCall').disabled = false;
}
function cap(t, shown) {
  const c = $('cap'); if (!t) { c.replaceChildren(); c.classList.add('gone'); return; } const u = []; let a = 0;
  for (let i = 0; i < t.length; i++) { const n = i + 1 - a; if ((/[.?!…]/.test(t[i]) && !/[.?!…]/.test(t[i + 1] || '') && n > 5) || (n > 26 && /[ ,]/.test(t[i])) || n > 44) { u.push([a, i + 1]); a = i + 1; } } if (a < t.length) u.push([a, t.length]);
  const [x, y] = u.find(([, b]) => shown <= b) || [0, t.length], s = t.slice(x, y), k = Math.max(0, shown - x); c.classList.toggle('gone', !shown); c.replaceChildren(el('span', {textContent: s.slice(0, k).replace(/^\s+/, '')}), el('i', {textContent: s.slice(k)}));
}
const say = t => { $('say').textContent = t; $('bType').hidden = !!t; };

/* ---------- 표지 ---------- */
function cover(msg, askKey) {
  show('cover'); G = null; sky(0); clearInterval(timer); const need = askKey || !getKey(), inp = el('input', {class: 'key', type: 'password', autocomplete: 'off', placeholder: '제미나이 키', 'aria-label': '제미나이 키'});
  const go = el('button', {class: 'go', textContent: P.ended ? '처음부터' : P.loop > 1 ? `${nth(P.loop)} 아침` : '시작', onclick: () => { if (need) { if (!inp.value.trim()) return inp.focus(); ls.set('key', inp.value.trim()); } if (P.ended) { P = blank(); keep(); } start(); }});
  $('cover').replaceChildren(el('h1', {textContent: K.title}), el('p', {class: 'sub', textContent: K.line}), msg ? el('p', {class: 'warn', role: 'alert', textContent: msg}) : '', el('p', {class: 'how', textContent: '전화로 말하는 이야기입니다. 이어폰을 끼고 마이크를 허용해 주세요. 시계는 실제 시간으로 갑니다.'}), need ? inp : '', go,
    P.loop > 1 && !P.ended ? el('button', {class: 'small', textContent: '첫 아침부터 다시', onclick: e => { if (e.target.dataset.sure) { P = blank(); keep(); cover(); } else { e.target.dataset.sure = 1; e.target.textContent = '지난 아침을 모두 잊고 다시'; } }}) : '',
    msg ? el('button', {class: 'small', textContent: '통화 상태 기록 복사', onclick: e => navigator.clipboard.writeText(logs.join('\n')).then(() => { e.target.textContent = '복사했습니다'; }, () => { e.target.textContent = '복사하지 못했습니다'; })}) : '');
}
async function start() {
  const b = $('cover').querySelector('.go'); b.disabled = true; try { ctx = ctx || new AudioContext(); await ctx.resume(); } catch (e) { return cover('이 브라우저에서는 소리를 낼 수 없습니다.'); }
  if (!A.ride) await sounds(); try { (await navigator.mediaDevices.getUserMedia({audio: true})).getTracks().forEach(t => t.stop()); } catch (e) { log('마이크 ' + e.name); } wake(); morning();
}
async function wake() { try { lock = await navigator.wakeLock.request('screen'); } catch (e) {} }
document.addEventListener('visibilitychange', () => { if (!document.hidden && G) { lastNow = performance.now(); wake(); } });
function morning() {
  G = fresh(); G.run = true; sky(0); face(0); G.hints = K.hints(P); told(); stat(''); phone(); lastNow = performance.now(); clearInterval(timer); timer = setInterval(tick, 60);
}

/* 받지 않는 3분 동안 규칙이 한 줄씩 떠오른다 */
function told() { const n = G.T >= T8 ? G.hints.length + 1 : Math.min(G.hints.length, Math.floor(G.T / 9) + 1); if (G.told === n) return; G.told = n; const all = [...G.hints, K.open8].slice(0, n), box = $('told'); while (box.children.length < all.length) box.append(el('p', {textContent: all[box.children.length]})); if (n === 1) box.replaceChildren(el('p', {textContent: all[0]})); [...box.children].forEach((e, i) => e.classList.toggle('old', i < n - 1)); box.scrollTop = 1e6; }
const nth = n => (['첫', '두', '세', '네', '다섯', '여섯', '일곱', '여덟', '아홉', '열'][n - 1] || n) + (n > 10 ? '번째' : ' 번째');

/* ---------- 시계 ---------- */
function tick() {
  if (!G) return; const now = performance.now(); let d = Math.min(.5, (now - lastNow) / 1000); lastNow = now; if (!G.run) return; if (document.hidden && !call) return;
  G.T += d * G.speed * RATE; face(G.T); sky(G.T); if (!G.jump) told(); const T = G.T, quiet = call ? call.tick() : 0;
  if (call && G.capEnd && ctx.currentTime > G.capEnd) { $('cap').classList.add('gone'); G.capEnd = 0; }
  if (G.jump) { if (T >= G.jump) { G.T = G.jump; G.jump = 0; G.speed = 1; face(G.T); phone(); } else return; }
  if (T >= T8 && !G.passed8) { G.passed8 = true; eight(); if (!G) return; }
  if (!G.off) {
    if (T > T810 - 50 && call && View.scene === 'ride') { const k = (T - T810 + 50) / 50; View.speed(1 + k * 1.5, T > T810 - 16 ? (T - T810 + 16) / 16 : 0); if (amb && !G.fast) { G.fast = true; amb.rate(1.32, 16); amb.vol(.34, 16); } }
    const w = G.known ? K.cutKnown : K.cutWords[Math.min(P.loop, K.cutWords.length) - 1];   // 들릴 말의 길이에 맞춰 시작해야 중간에서 끊긴다
    if (T >= T810 - w[0].length / 7.2 - 1.2 && call && !G.lastCue) { G.lastCue = true; call.muted = true; $('mine').textContent = ''; call.cue(`(열차가 갑자기 빨라지고 심하게 흔들린다. 놀라서 급하게, 쉬지 않고 말한다. 첫마디부터 이대로: “${w.join('')}” 다 말한 뒤에도 멈추지 말고 하던 말을 계속 이어 간다. 비명은 지르지 않는다.)`); }
    if (T >= T810 - 4 && call && !G.crash) { G.crash = true; G.boom = fx('crash', .75, {from: Math.max(0, T - T810 + 4)}); }
    if (T >= T810 + (call ? .28 : 0)) return die();
  } else {
    if (!call) G.speed = 40; else if (!G.passed8 && G.after && quiet > 5) G.speed = 6; else if (!G.passed8) G.speed = 1;
    if (T >= T8 && T < T810) G.speed = call ? 8 : 40;
    if (T >= T810 && !G.heard810) { G.heard810 = true; G.speed = 1; if (call) { fx('siren', .3, {in: 2}); call.cue('(8시 10분. 방금 떠난 그 열차가 사고가 났다는 안내 방송이 승강장에 나온다. 주위가 조용해진다. 너는 한참 말을 못 하다가 은수에게 겨우 몇 마디 한다. 네가 앉아 있던 자리, 맞은편에 졸고 있던 사람을 떠올린다. 다친 모습을 그려 말하지 않는다. 교훈을 말하지 않는다.)'); } }
    if (T >= T811 && (!call || (quiet > 3.5) || T > T811 + 45)) return finish();
  }
  if (call && !G.lastCue && G.T < T810 - 20 && quiet > 7 && call.nudges < 2 && !call.me && call.line && !call.busy) { call.nudges++; call.cue(call.nudges === 1 ? '(상대가 말이 없다. 어색해서 네가 먼저 말을 잇는다. 대답하기 쉬운 것을 하나 묻거나, 방금 하던 이야기에서 떠오른 어린 시절 장면을 한마디 꺼낸다.)' : '(아직 말이 없다. 듣고 있느냐고 짧게 묻는다.)'); }
  if (G.asked && !G.off && G.early && T > T8 - 12 && T < T8) stepOff(true);
}
function eight() {
  if (G.mode === 'ringing' && G.ringing && !call) { clearTimeout(G.ringT); G.missed++; return place(G.ringing); }   // 울리는 동안 8시가 되면 그가 받는다
  if (G.mode === 'ringing' && G.incoming) { G.incoming(); G.incoming = null; phone(); stat('받지 못했다.'); G.known = true; return; }
  if (!call || !G.early) { if (G.mode === 'phone' && !$('phone').hidden) phone(); return; }
  if (G.off) { G.left = true; View.leave(); if (amb) amb.vol(.08); fx('depart', .5); call.cue('(8시 정각. 문이 닫히고, 네가 앉아 있던 열차가 너를 두고 떠난다. 그 소리가 지나가는 동안 잠깐 말이 없다가, 떠나는 열차를 보며 은수에게 한마디 한다.)'); return; }
  G.early = false; G.known = true; fx('depart', .4); ambience('ride'); View.start('ride'); $('bHang').disabled = false; call.cue('(8시 정각. 문이 닫히고 열차가 움직인다. 너는 아직 안에 앉아 있다. 이제 8시 10분이 넘어야 선다. 내리고 싶어도 내릴 수 없다. 열차가 출발했다고 은수에게 말한다.)');
}

/* ---------- 전화 ---------- */
$('bCall').onclick = () => { G.calls++; G.mode = 'ringing'; $('kIdle').hidden = true; $('kRing').hidden = false; $('bWait').hidden = true; $('bMem').hidden = true; stat('거는 중'); const stop = ringback(); let done = false; const end = () => { if (done) return; done = true; stop(); clearTimeout(t); G && (G.ringing = null); };
  const g = G; g.ringing = end; let t = 0;
  if (g.T >= T8 && g.T < T810 - 28 || g.solved && g.T < T8) return place(end);
  t = g.ringT = setTimeout(() => { if (G !== g || done) return; end(); g.missed++; phone(); stat(g.T < T8 ? '받지 않는다.' : '연결되지 않는다.'); }, 9500 / RATE); };
$('bCancel').onclick = () => { if (G.ringing) G.ringing(); if (G.T < T8) G.missed++; if (call && !G.talking) { call.end(); call = null; } G.token = 0; phone(); stat(''); };
async function place(end, picked) {                         // 이어지는 전화
  const g = G, tok = g.token = Math.random(), early = g.solved && g.T < T8; if (g.solved && !early) g.known = true; const sys = [K.base + (P.shared.length ? K.shared(P.shared) : ''), early ? K.early : K.late, early ? '' : K.layers[Math.min(P.talks, K.layers.length - 1)], early ? '' : K.onAnswer, g.known && !early ? '- 상대가 은수라는 것을 이미 안다. 반말로 말하고 은수의 말을 믿는다. 그러나 문은 이미 닫혔다.' : ''].filter(Boolean).join('\n\n'), c = {sys, voice: K.voice, said: g.said}, t0 = performance.now(), n0 = spoken(c).length;
  const cl = call = new Call(ctx, c, {time: () => G ? Math.round(G.T) : 0, caption: cap, heard, spoke, blocked: () => { $('mine').textContent = '(대답이 막혔습니다. 다르게 말해 보세요.)'; }, lost: k => lost(k)}); g.talking = false;
  try {
    let mic = true; try { await cl.mic(); } catch (e) { mic = false; log('마이크 ' + e.name); } if (G !== g || g.token !== tok) return cl.end();
    const line = await connect(c); if (G !== g || g.token !== tok) { line.close(); return cl.end(); }
    const wait = picked ? 0 : (g.solved && early ? 1200 : 3400) / RATE - (performance.now() - t0); if (wait > 0) await new Promise(r => setTimeout(r, wait)); if (G !== g || g.token !== tok) { line.close(); return cl.end(); }
    if (end) end(); cl.attach(line); g.talking = true; g.mode = 'call'; g.early = early && g.T < T8; g.capEnd = 0; cap(''); $('mine').textContent = ''; say(''); show('call'); $('ask').hidden = mic; View.start(g.off ? 'stand' : g.T < T8 ? 'stand' : 'ride'); if (g.off) View.step(); ambience(g.T < T8 || g.off ? 'platform' : 'ride');
    let first; if (g.early) { const w = g.texts.filter(x => x.who === 'me').pop(); first = `(네가 먼저 읽은 문자: “${w ? w.t : ''}”. 십 년 만의 은수다. 첫마디: “…은수야?” 그리고 정말 은수가 맞는지 떨리는 목소리로 묻는다.)`; }
    else if (picked) first = '(네가 먼저 전화를 걸었다. 상대는 은수다. 첫마디: “은수야, 너 맞지? 나 방금 출발했어.”)';
    else if (g.known || g.solved) first = '(전화를 받는다. 은수다. 첫마디: “은수야, 왜 이제 전화해. 방금 문 닫혔는데.”)';
    else first = `(전화를 받는다. 첫마디는 정확히 이대로: “${n0 ? '여보세요? 또 그쪽이에요?' : g.odd ? '여보세요? 아까 이상한 문자 보내신 분이에요?' : g.missed ? '여보세요? 아까 전화하신 분이죠?' : '여보세요? 누구세요?'}” 그 말만 하고 상대의 대답을 기다린다.)`;
    cl.cue(first);
  } catch (e) { if (end) end(); if (G !== g) return; cl.end(); call = null; lost(e.kind); }
}
function lost(k) { log('통화 멈춤 ' + k); stopAll(); cover(k === 'key' ? '제미나이 키가 없거나 맞지 않습니다.' : k === 'quota' ? '오늘 무료로 쓸 수 있는 통화를 다 썼습니다. 한도가 풀리면 이 아침부터 다시 할 수 있습니다.' : '연결이 끊겼습니다. 인터넷을 확인하고 이 아침부터 다시 해 주세요.', k === 'key'); }
function heard(all) {
  $('mine').textContent = all; if (!G) return; if (K.answer.test(all) && !G.known) G.known = true;
  if (G.early && K.wantsOff.test(all) && !G.asked) { G.asked = true; G.askedAt = 0; }
}
function spoke(t) {
  G && (G.capEnd = ctx.currentTime + 2.4); if (!G || !G.early || G.off || !G.asked) return; G.askedAt++;
  if (/내렸|내려왔|나왔어|승강장이야|승강장에/.test(t)) stepOff(false); else if (G.askedAt >= 2) stepOff(true);
}
function stepOff(tell) { if (G.off || !call) return; G.off = true; G.after = G.T; View.step(); if (tell) call.cue('(은수의 말을 믿는다. 가방을 들고 지금 승강장으로 내린다. 첫마디: “내렸어. 나 내렸어.”)'); }
$('bHang').onclick = () => { if (!call) return; const off = G.off; call.end(); call = null; G.talking = false; ambience(null); if (off) { G.speed = 40; phone(); $('kIdle').hidden = true; $('bMem').hidden = true; stat(''); return; } G.early = false; phone(); stat(`${clockText(G.T)}, 전화를 끊었다.`); };
$('bType').onclick = () => { $('ask').hidden = !$('ask').hidden; if (!$('ask').hidden) $('askT').focus(); };
$('ask').onsubmit = e => { e.preventDefault(); const t = $('askT').value.trim(); if (!t || !call || !call.line || call.muted) return; $('askT').value = ''; call.type(t); };

/* ---------- 문자: 한 아침에 한 통만 읽는다 ---------- */
$('bText').onclick = () => { thread(); show('text'); $('tIn').focus({preventScroll: true}); }; $('tX').onclick = () => { if (G.mode === 'phone') phone(); };
function thread() { $('tRoll').replaceChildren(...G.texts.map(x => el('div', {}, el('p', {class: 'b ' + x.who, textContent: x.t}), x.who === 'me' ? el('p', {class: 'r', textContent: x.read ? '읽음' : '읽지 않음'}) : el('p', {class: 'r'})))); $('tRoll').scrollTop = 1e6; }
$('tForm').onsubmit = e => { e.preventDefault(); const t = $('tIn').value.trim(); if (!t) return; $('tIn').value = ''; const x = {who: 'me', t, at: Math.round(G.T), read: false}, g = G; g.texts.push(x); thread(); if (g.reads < 1) return; g.reads--; const r = K.reply(t);
  setTimeout(() => { if (G !== g || g.T >= T810 - 10) return; x.read = true; g.odd = true; if (!$('text').hidden) thread();
    if (r.text) setTimeout(() => { if (G !== g) return; g.texts.push({who: 'him', t: r.text, at: Math.round(g.T)}); if (r.again) g.reads++; if (!$('text').hidden) thread(); else if (g.mode === 'phone') stat('문자가 왔다.'); }, 4200 / RATE);
    if (r.call) { g.solved = true; setTimeout(() => { if (G === g && g.mode === 'phone' && !call && g.T < T810 - 28) incoming(); }, 2600 / RATE); } }, 3600 / RATE); };
function incoming() {                                       // 처음으로 그가 걸어온다
  const g = G; if (g.jump) { g.jump = 0; g.speed = 1; } g.mode = 'ringing'; const stop = buzz(); let shut = false; const close = () => { if (!shut) { shut = true; stop(); } }; g.incoming = close; show('ring'); $('bPick').disabled = false; $('bPick').textContent = '전화 받기';
  $('bPick').onclick = () => { close(); g.incoming = null; $('bPick').disabled = true; $('bPick').textContent = '받는 중'; place(null, true); };
}

/* ---------- 기다리기, 지난 아침 ---------- */
$('bWait').onclick = () => { stat(''); G.jump = G.T < T8 ? T8 : T810; G.speed = Math.max(30, (G.jump - G.T) / 2.6) / RATE; $('kIdle').hidden = true; $('bWait').hidden = true; $('bMem').hidden = true; };
$('bMem').onclick = () => { const days = [...P.past, ...(G.said.length || G.texts.length ? [{n: P.loop, log: logOf(), now: true}] : [])].reverse(); $('mRoll').replaceChildren(...days.flatMap(d => [el('h3', {class: 'day', textContent: d.now ? '오늘 아침' : `${nth(d.n)} 아침`}), ...(d.log.length ? d.log : [{k: 'note', t: '아무 말도 나누지 못했다.', at: T810}]).map(x => el('div', {class: 'l ' + (x.k === 'you' || x.k === 'him' ? '' : 'me')}, el('time', {textContent: clockText(x.at)}), el('p', {}, x.k === 'note' ? '' : el('b', {textContent: (x.k === 'me' || x.k === 'text' ? '나' : K.him) + (x.k === 'text' || x.k === 'him' ? ' 문자' : '')}), x.t)))])); show('mem'); $('mRoll').scrollTop = 0; };
$('mX').onclick = () => phone();
const logOf = () => [...G.said.filter(n => n.t.trim()).map(n => ({k: n.who, t: n.t, at: n.at})), ...G.texts.map(x => ({k: x.who === 'me' ? 'text' : 'him', t: x.t, at: x.at}))].sort((a, b) => a.at - b.at);

/* ---------- 8시 10분 ---------- */
function stopAll() { clearInterval(timer); if (G) { G.run = false; if (G.ringing) G.ringing(); if (G.incoming) G.incoming(); G.token = 0; } if (call) { call.end(); call = null; } if (amb) { (amb.now || amb.stop)(); amb = null; } }
function remember() { const mine = G.said.filter(n => n.who === 'me').map(n => n.t.trim()); if (mine.filter(t => t.length > 3).length >= 2) P.talks++; if (G.known) P.knew++; for (const t of mine) if (K.shares(t) && !P.shared.includes(t)) P.shared.push(t.slice(0, 160)); while (P.shared.length > 40 || P.shared.join('').length > 3000) P.shared.shift(); }
function die() {
  const talked = !!call; if (call) { call.hush(); call.cut(); } if (G.boom) setTimeout(G.boom.now, 60); stopAll(); P.past.push({n: P.loop, log: logOf()}); remember(); P.loop++; keep(); View.stop(); show('dead'); $('again').textContent = ''; const g = G; if (navigator.vibrate) try { navigator.vibrate(talked ? 400 : 0); } catch (e) {}
  setTimeout(() => { if (G !== g) return; $('dead').querySelector('span').textContent = '7:57'; setTimeout(() => { if (G === g) { $('dead').querySelector('span').textContent = '8:10'; morning(); } }, 1700 / RATE); }, (talked ? 5200 : 3200) / RATE);
}
function finish() {
  P.past.push({n: P.loop, log: logOf()}); P.ended = true; keep(); const n = P.loop; stopAll(); View.stop(); show('end'); G = null;
  $('end').replaceChildren(...K.end.map(t => el('p', {textContent: t})), el('p', {class: 'n', textContent: `${nth(n)} 아침이었다.`}), el('button', {class: 'go', textContent: '표지로', onclick: () => cover()}));
}
for (const id of ['him', 'tHim', 'rHim', 'cHim']) $(id).textContent = K.him;
if (LOCAL) window.__g = {get G() { return G; }, get P() { return P; }, get call() { return call; }, set(t) { G.T = t; }, cap};
cover();
})();
