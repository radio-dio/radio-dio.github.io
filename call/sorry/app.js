/* 「사과해야 한다」: 저녁 7시 59분에서 8시 10분까지. 앞 이야기와 달리 민서는 어제 한 말을 다 기억한다 */
(() => {
'use strict';
const $ = id => document.getElementById(id), K = STORY, H0 = 7, M0 = 59, T8 = 60, TEND = 660;   // 7시 59분부터 센 초
const el = (tag, props = {}, ...kids) => { const e = document.createElement(tag); for (const [k, v] of Object.entries(props)) { if (k === 'class') e.className = v; else if (k in e) e[k] = v; else e.setAttribute(k, v); } e.append(...kids.flat().filter(x => x != null && x !== false)); return e; };
const RATE = LOCAL && +qs.get('rate') || 1;
const blank = () => ({day: 1, past: [], talks: 0, ended: false}); let P = blank(); try { P = Object.assign(P, JSON.parse(ls.get('sorry') || '{}')); } catch (e) {}
const keep = () => ls.set('sorry', JSON.stringify({...P, past: P.past.slice(-20)}));
let G = null, ctx = null, A = {}, call = null, amb = null, timer = 0, lastNow = 0;
const fresh = () => ({T: 0, speed: 1, run: false, mode: 'phone', said: [], key: false, keyed: 0, won: false, push: 0, sulk: 0, bye: false, jump: 0, told: 0, lives: 0});

/* 소리 */
async function sounds() { await Promise.all(['room', 'slam', 'open', 'knock'].map(async n => { try { A[n] = await ctx.decodeAudioData(await (await fetch(n + '.mp3')).arrayBuffer()); } catch (e) { log('소리 ' + n + ' ' + e.name); } })); }
function fx(n, vol, loop) { if (!A[n]) return {stop() {}}; const s = ctx.createBufferSource(), g = ctx.createGain(); s.buffer = A[n]; g.gain.value = loop ? 0 : vol; s.connect(g); g.connect(ctx.destination); if (loop) { s.loop = true; s.loopStart = .05; s.loopEnd = A[n].duration - .03; g.gain.setTargetAtTime(vol, ctx.currentTime, .5); } s.start(); return {stop() { try { g.gain.setTargetAtTime(0, ctx.currentTime, .12); s.stop(ctx.currentTime + .8); } catch (e) {} }}; }
function ringback() { const g = ctx.createGain(); g.gain.value = 0; g.connect(ctx.destination); const os = [440, 480].map(f => { const o = ctx.createOscillator(); o.frequency.value = f; o.connect(g); o.start(); return o; }), t = ctx.currentTime + .15; for (let i = 0; i < 20; i++) { g.gain.setTargetAtTime(.05, t + i * 3, .008); g.gain.setTargetAtTime(0, t + i * 3 + 1, .008); } return () => { try { g.gain.cancelScheduledValues(0); g.gain.setTargetAtTime(0, ctx.currentTime, .01); os.forEach(o => o.stop(ctx.currentTime + .08)); } catch (e) {} }; }

/* 화면 */
const show = v => ['cover', 'phone', 'mem', 'call', 'end'].forEach(s => { $(s).hidden = s !== v; });
const clockText = T => { const m = M0 + Math.floor(T / 60); return (H0 + Math.floor(m / 60)) + ':' + String(m % 60).padStart(2, '0'); };
function face(T) { const t = clockText(T), s = String(Math.floor(T % 60)).padStart(2, '0'); for (const id of ['clk', 'clk2']) { const [a, b] = $(id).children; if (a.textContent !== t) a.textContent = t; if (b.textContent !== s) b.textContent = s; } }
const nth = n => (['첫', '두', '세', '네', '다섯', '여섯', '일곱', '여덟', '아홉', '열'][n - 1] || n) + (n > 10 ? '번째' : ' 번째'), stat = t => { $('stat').textContent = t; };
const level = () => Math.min(P.talks, K.layers.length - 1), gap = v => document.documentElement.style.setProperty('--open', v);
function phone() { show('phone'); G.mode = 'phone'; $('bCall').hidden = false; $('bCancel').hidden = true; $('bMem').hidden = !P.past.length && !G.said.length; $('bWait').hidden = false; $('bWait').textContent = G.T < T8 ? '8시까지 기다리기' : '오늘은 그만하기'; }
function told() { const n = G.T >= T8 ? G.hints.length + 1 : Math.min(G.hints.length, Math.floor(G.T / 8.5) + 1); if (G.told === n) return; const box = $('told'), all = [...G.hints, K.open].slice(0, n); if (!G.told) box.replaceChildren(); G.told = n; while (box.children.length < all.length) box.append(el('p', {textContent: all[box.children.length]})); [...box.children].forEach((e, i) => e.classList.toggle('old', i < n - 1)); box.scrollTop = 1e6; }
function cap(t, shown) { const c = $('cap'); if (!t) { c.replaceChildren(); c.classList.add('gone'); return; } const u = []; let a = 0; for (let i = 0; i < t.length; i++) { const n = i + 1 - a; if ((/[.?!…]/.test(t[i]) && !/[.?!…]/.test(t[i + 1] || '') && n > 5) || (n > 26 && /[ ,]/.test(t[i])) || n > 44) { u.push([a, i + 1]); a = i + 1; } } if (a < t.length) u.push([a, t.length]); const [x, y] = u.find(([, b]) => shown <= b) || [0, t.length], s = t.slice(x, y), k = Math.max(0, shown - x); c.classList.toggle('gone', !shown); c.replaceChildren(el('span', {textContent: s.slice(0, k).replace(/^\s+/, '')}), el('i', {textContent: s.slice(k)})); }

/* 표지 */
function cover(msg, askKey) {
  show('cover'); G = null; clearInterval(timer); const need = askKey || !getKey(), inp = el('input', {class: 'key', type: 'password', autocomplete: 'off', placeholder: '제미나이 키', 'aria-label': '제미나이 키'});
  $('cover').replaceChildren(el('h1', {textContent: K.title}), el('p', {class: 'sub', textContent: K.line}), msg ? el('p', {class: 'warn', role: 'alert', textContent: msg}) : '', el('p', {class: 'how', textContent: '전화로 말하는 이야기입니다. 이어폰을 끼고 마이크를 허용해 주세요. 시계는 실제 시간으로 갑니다.'}), need ? inp : '',
    el('button', {class: 'go', textContent: P.ended ? '처음부터' : P.day > 1 ? nth(P.day) + ' 저녁' : '시작', onclick: () => { if (need) { if (!inp.value.trim()) return inp.focus(); ls.set('key', inp.value.trim()); } if (P.ended) { P = blank(); keep(); } start(); }}),
    P.day > 1 && !P.ended ? el('button', {class: 'small', textContent: '첫 저녁부터 다시', onclick: e => { if (e.target.dataset.sure) { P = blank(); keep(); cover(); } else { e.target.dataset.sure = 1; e.target.textContent = '지난 저녁을 모두 지우고 다시'; } }}) : '',
    msg ? el('button', {class: 'small', textContent: '통화 상태 기록 복사', onclick: e => navigator.clipboard.writeText(logs.join('\n')).then(() => { e.target.textContent = '복사했습니다'; }, () => { e.target.textContent = '복사하지 못했습니다'; })}) : '');
}
async function start() { $('cover').querySelector('.go').disabled = true; try { ctx = ctx || new AudioContext(); await ctx.resume(); } catch (e) { return cover('이 브라우저에서는 소리를 낼 수 없습니다.'); } if (!A.room) await sounds(); try { (await navigator.mediaDevices.getUserMedia({audio: true})).getTracks().forEach(t => t.stop()); } catch (e) { log('마이크 ' + e.name); } wake(); evening(); }
async function wake() { try { await navigator.wakeLock.request('screen'); } catch (e) {} }
document.addEventListener('visibilitychange', () => { if (!document.hidden && G) { lastNow = performance.now(); wake(); } });
function evening(note) { G = fresh(); G.run = true; G.hints = K.hints(P); $('call').classList.remove('won'); face(0); told(); stat(note || ''); phone(); gap([0, .07, .15, .24][level()]); lastNow = performance.now(); clearInterval(timer); timer = setInterval(tick, 60); }

/* 시계 */
function tick() {
  if (!G) return; const now = performance.now(), d = Math.min(.5, (now - lastNow) / 1000); lastNow = now; if (!G.run || (document.hidden && !call)) return;
  const quiet = call ? call.tick() : 0; if (call && G.capEnd && ctx.currentTime > G.capEnd && !G.won) { $('cap').classList.add('gone'); G.capEnd = 0; }
  if (call && call.meter) { const a = new Uint8Array(call.meter.frequencyBinCount); call.meter.getByteTimeDomainData(a); let m = 0; for (const v of a) m = Math.max(m, Math.abs(v - 128)); $('leaf').style.setProperty('--jx', !G.key && m > 46 && call.turn ? ((Math.random() - .5) * m / 26).toFixed(1) + 'px' : '0px'); }
  if (G.won) return; G.T += d * G.speed * RATE; if (G.jump && G.T >= G.jump) { G.T = G.jump; G.jump = 0; G.speed = 1; phone(); } face(G.T); if (!G.jump) told();
  if (G.jump) return; if (G.sulk > 0) G.sulk -= d * RATE;
  if (G.T >= T8 && !G.passed) { G.passed = true; if (G.box && call) return pickUp(false); if (G.mode === 'ringing' && G.ringing && !call) { clearTimeout(G.ringT); place(G.ringing); } else if (G.mode === 'phone' && !$('phone').hidden) phone(); }
  if (G.T >= TEND) { if (!call || !G.talking) return night(); if (G.key) { if (G.T > TEND + 60) night(); return; } if (!G.bye) { G.bye = true; G.byeAt = G.T; call.muted = true; fx('knock', .5); call.cue('(문밖에서 엄마가 그만 끊고 씻으라고 부른다. “네!” 하고 대답하고, 아직 화난 목소리로 짧게 한마디 하고 끊는다. 미안하다고는 하지 않는다.)'); } else if ((quiet > .7 && G.T > G.byeAt + 2) || G.T > G.byeAt + 14) return night(); return; }
  if (call && G.talking && G.key && !G.box && !call.turn && quiet > 2.4 && G.keyed < 3) { G.keyed++; call.cue(G.keyed === 1 ? '(인형 이름을 들켰다. 더는 화를 낼 수가 없다. 작은 목소리로 털어놓는다. 첫마디: “…안나, 내가 망가뜨렸어. 침대 밑에 있어. 미안해.”)' : '(작은 목소리로 다시 말한다. 첫마디: “미안해.”)'); return; }
  if (call && G.talking && !G.key && !G.box && quiet > 6 && call.nudges < 3 && !call.me && call.line && !call.busy) { call.nudges++; call.cue(['(상대가 말이 없다. 화난 목소리로 듣고 있느냐고 묻고, 왜 화가 났는지 오늘 따질 이야기를 장면으로 꺼낸다.)', '(아직 말이 없다. 하던 이야기의 다음 조각을 말한다. 말하다가 조금 울먹인다.)', '(할 말 없으면 끊으라고 하면서도 끊지 않는다.)'][call.nudges - 1]); }
}
function night() {
  const g = G; stopAll(); const mine = g.said.filter(n => n.who === 'me' && n.t.trim().length > 3).length; if (mine >= 2) P.talks++; P.past.push({n: P.day, log: logOf(g)}); P.day++; keep(); evening(K.close + ' 다음 날 저녁이 되었다.');
}

/* 전화 */
$('bCall').onclick = () => { const g = G; g.mode = 'ringing'; $('bCall').hidden = true; $('bCancel').hidden = false; $('bWait').hidden = $('bMem').hidden = true; stat('거는 중'); const stop = ringback(); let done = false; const end = () => { if (done) return; done = true; stop(); clearTimeout(g.ringT); g.ringing = null; }; g.ringing = end;
  if (g.sulk <= 0) return place(end, g.T < T8);       // 8시 전에는 자동 응답기로 넘어간다
  g.ringT = setTimeout(() => { if (G !== g || done) return; end(); phone(); stat('받자마자 끊었다. 조금 있다가 다시 걸어야겠다.'); }, 2600 / RATE); };
$('bCancel').onclick = () => { if (G.ringing) G.ringing(); if (call && !G.talking) { call.end(); call = null; } G.token = 0; phone(); stat(''); };
const history = () => { const l = P.past.flatMap(d => d.log.length ? ['(' + nth(d.n) + ' 저녁)', ...d.log.map(x => (x.k === 'me' ? '상대: ' : '너: ') + x.t)] : []).join('\n'); return l ? '\n\n[지난 저녁들에 통화로 나눈 말]\n너는 이 통화들을 모두 기억한다. 상대가 들려준 이야기는 둘이 함께 겪은 일로 여기고, 이야기가 근처에 오면 "너 어제는 그랬잖아" 하고 꺼낸다. 통째로 되풀이하지 않는다.\n' + l.slice(-7000) : ''; };
async function place(end, box) {
  const g = G, tok = g.token = Math.random(), again = g.lives > 0, sys = [K.base, K.layers[level()], box ? K.listen : '', level() ? '- 날이 갈수록 화난 목소리 밑에 풀 죽은 기색이 조금씩 비친다.' : ''].filter(Boolean).join('\n\n') + history(), c = {sys, voice: K.voice, said: g.said}, t0 = performance.now();
  const cl = call = new Call(ctx, c, {time: () => Math.round(g.T), caption: cap, heard, spoke, blocked: () => { $('mine').textContent = '(대답이 막혔습니다. 다르게 말해 보세요.)'; }, lost}); cl.silent = !!box; cl.meter = ctx.createAnalyser(); cl.meter.fftSize = 512; cl.voice.connect(cl.meter); g.talking = false;
  try {
    let mic = true; try { await cl.mic(); } catch (e) { mic = false; log('마이크 ' + e.name); } if (G !== g || g.token !== tok) return cl.end();
    const line = await connect(c); if (G !== g || g.token !== tok) { line.close(); return cl.end(); } const w = (box ? 5200 : 2600) / RATE - (performance.now() - t0); if (w > 0) await new Promise(r => setTimeout(r, w)); if (G !== g || g.token !== tok) { line.close(); return cl.end(); }
    end(); cl.attach(line); g.talking = true; g.mode = 'call'; g.capEnd = 0; cap(''); $('mine').textContent = ''; say(''); show('call'); $('ask').hidden = mic; amb = fx('room', .1, true);
    if (box && g.T < T8) { g.box = true; say(K.beep); beep(); return; } cl.silent = false; g.lives++;
    cl.cue(`(전화를 받는다. 첫마디는 정확히 이대로, 화난 목소리로: “${again ? '왜 자꾸 전화해.' : g.left ? '왜. 다 들었거든.' : K.first(P.day)}” 그 말만 하고 상대의 말을 기다린다.)`);
  } catch (e) { end(); if (G !== g) return; cl.end(); call = null; lost(e.kind); }
}
const say = t => { $('say').textContent = t; };
function beep() { const o = ctx.createOscillator(), g = ctx.createGain(), t = ctx.currentTime + .25; o.frequency.value = 988; g.gain.value = 0; g.gain.setTargetAtTime(.09, t, .005); g.gain.setTargetAtTime(0, t + .55, .01); o.connect(g); g.connect(ctx.destination); o.start(); o.stop(t + .8); }
/* 자동 응답기를 듣다가 수화기를 든다: 이름을 들었거나, 8시가 되었거나 */
function pickUp(name) { const g = G; g.box = false; g.left = true; g.lives++; say(''); call.wake(name ? '(자동 응답기에서 그 이름이 들렸다. 8시 전인데도 저도 모르게 전화를 받는다. 화난 목소리가 아니다. 첫마디: “…안나?” 그리고 침대 밑에 있다고, 내가 망가뜨려서 숨겼다고 털어놓고 “미안해”라고 말한다.)' : '(8시가 되었다. 다 듣고 있다가 전화를 받는다. 첫마디는 정확히 이대로, 화난 목소리로: “왜. 다 들었거든.” 그 말만 하고 상대의 말을 기다린다.)'); }
function lost(k) { log('통화 멈춤 ' + k); stopAll(); cover(k === 'key' ? '제미나이 키가 없거나 맞지 않습니다.' : k === 'quota' ? '오늘 무료로 쓸 수 있는 통화를 다 썼습니다. 한도가 풀리면 이 저녁부터 다시 할 수 있습니다.' : '연결이 끊겼습니다. 인터넷을 확인하고 이 저녁부터 다시 해 주세요.', k === 'key'); }
function heard(all) {
  $('mine').textContent = all; if (!G || G.won || G.bye) return;
  if (K.out.test(all)) { slam('이 이야기는 두 친구가 화해하는 이야기입니다. 오늘 통화는 여기서 끝났습니다.', true); return; }
  if (!G.key && K.key(all)) { G.key = true; gap(.42); if (G.box) pickUp(true); return; }
  if (G.box) { G.left = true; return; }
  if (!G.key && K.push.test(all) && G.pushOn !== call.me && !(call.lastMe && G.pushOn === call.lastMe)) { G.pushOn = call.me || call.lastMe; if (++G.push >= 3) { G.push = 0; G.angry = true; call.muted = true; call.cue('(사과하라는 말을 세 번이나 들었다. 더는 못 참는다. 첫마디: “내가 왜 사과를 해! 끊어!”)'); } }
}
function spoke(t) {
  if (!G) return; G.capEnd = ctx.currentTime + 2.4; if (G.angry) return slam('전화를 끊어 버렸다. 다그치면 안 된다.');
  if (/미안(해|하다|했어|해요)/.test(t) && !/뭐가\s*미안|왜\s*미안|안\s*미안|미안하다고\s*(하|말|해)|미안해\s*하면/.test(t) && (G.key || /내가.{0,24}(망가|숨|그랬|부러|빠졌)/.test(t))) win();
}
function slam(msg, over) { const g = G; if (call) { call.end(); call = null; } if (amb) { amb.stop(); amb = null; } fx('slam', .55); g.talking = false; g.angry = false; g.sulk = 35; phone(); stat(msg); if (over) { g.T = Math.max(g.T, T8); g.jump = TEND; g.speed = (TEND - g.T) / 4 / RATE; $('bCall').hidden = true; $('bWait').hidden = true; } }
function win() { const g = G; g.won = true; call.muted = true; $('call').classList.add('won'); gap(1); fx('open', .6); setTimeout(() => { if (G !== g) return; const n = P.day; P.past.push({n, log: logOf(g)}); P.ended = true; keep(); stopAll(); G = null; show('end'); $('end').replaceChildren(el('p', {class: 'big', textContent: K.end[0]}), ...K.end.slice(1).map(t => el('p', {textContent: t})), el('p', {class: 'n', textContent: nth(n) + ' 저녁이었다.'}), el('button', {class: 'go', textContent: '표지로', onclick: () => { gap(0); cover(); }})); }, 4800); }
$('bHang').onclick = () => { if (!call || G.won) return; call.end(); call = null; if (amb) { amb.stop(); amb = null; } const box = G.box; G.box = false; G.talking = false; phone(); stat(box ? (G.left ? '메시지를 남겼다. 민서는 듣고 있었을까.' : '아무 말도 남기지 않았다.') : `${clockText(G.T)}, 전화를 끊었다.`); };
$('bType').onclick = () => { $('ask').hidden = !$('ask').hidden; if (!$('ask').hidden) $('askT').focus(); };
$('ask').onsubmit = e => { e.preventDefault(); const t = $('askT').value.trim(); if (!t || !call || !call.line || call.muted) return; $('askT').value = ''; call.type(t); };
$('bWait').onclick = () => { stat(''); G.jump = G.T < T8 ? T8 : TEND; G.speed = Math.max(20, (G.jump - G.T) / 2.2) / RATE; $('bCall').hidden = $('bWait').hidden = $('bMem').hidden = true; };
const logOf = g => g.said.filter(n => n.t.trim()).map(n => ({k: n.who, t: n.t, at: n.at}));
$('bMem').onclick = () => { const days = [...P.past, ...(G.said.length ? [{n: P.day, log: logOf(G), now: true}] : [])].reverse(); $('mRoll').replaceChildren(...days.flatMap(d => [el('h3', {class: 'day', textContent: d.now ? '오늘 저녁' : nth(d.n) + ' 저녁'}), ...(d.log.length ? d.log : [{k: 'note', t: '아무 말도 나누지 못했다.', at: TEND}]).map(x => el('div', {class: 'l ' + (x.k === 'you' ? '' : 'me')}, el('time', {textContent: clockText(x.at)}), el('p', {}, x.k === 'note' ? '' : el('b', {textContent: x.k === 'me' ? '나' : K.her}), x.t)))])); show('mem'); $('mRoll').scrollTop = 0; };
$('mX').onclick = () => phone();
function stopAll() { clearInterval(timer); if (G) { G.run = false; if (G.ringing) G.ringing(); G.token = 0; } if (call) { call.end(); call = null; } if (amb) { amb.stop(); amb = null; } }
$('her').textContent = $('cHer').textContent = K.her;
if (LOCAL) window.__g = {get G() { return G; }, get P() { return P; }, get call() { return call; }, set(t) { G.T = t; }};
cover();
})();
