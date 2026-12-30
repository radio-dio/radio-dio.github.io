/* RADIODIO의 생김새. 안드로이드 앱의 Skin.java · Art.java · Dial.java · Knob.java · Slide.java를 그대로 옮겼다.
   앱의 그림을 바꾸면 여기도 같이 바꿀 것 */
const Look = (() => {
  const hex = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
  const mix = (a, b, t) => { const x = hex(a), y = hex(b); return '#' + x.map((v, i) => Math.round(v * (1 - t) + y[i] * t).toString(16).padStart(2, '0')).join(''); };
  const NAVY = '#141c37', CREAM = '#f6ead2', BLACK = '#000000', WHITE = '#ffffff';

  /* ---------- 몸통 색: 채널마다 따로 ---------- */
  const NAMES = ['분홍', '민트', '노랑', '하늘', '연보라', '자두', '숲', '한밤'];
  const BODY = ['#f0a19b', '#7fd1c2', '#f0cd78', '#9cc4e8', '#c3b1e6', '#4b2840', '#1f4a42', '#232d57'];
  const GLOW = ['#f3a6a0', '#7fd1c2', '#f2cf7a', '#a3caec', '#cbbbea', '#f3a6a0', '#8fd9c4', '#a9b9f2'];
  const FIRST = {night: 5, drive: 1, space: 4, now: 2};
  const skinOf = i => { const body = BODY[i], dark = i >= 5; return {body, dark, glow: GLOW[i], ink: dark ? CREAM : NAVY, screen: dark ? mix(body, BLACK, .55) : NAVY}; };
  let skin = skinOf(5);
  function wear(i) {
    skin = skinOf(i);
    const s = document.documentElement.style, v = {body: skin.body, ink: skin.ink, glow: skin.glow, screen: skin.screen, off: mix(skin.body, skin.ink, .35), lamp: skin.dark ? '#f0545a' : '#c22b30', dim: mix(CREAM, NAVY, .38)};
    for (const k in v) s.setProperty('--' + k, v[k]);
    document.querySelector('meta[name=theme-color]').content = skin.body;
    draws.forEach(f => f());
  }
  const draws = [];

  /* ---------- 그림 ---------- */
  const SWEEP = 252, RAD = Math.PI / 180;
  const angle = (i, n) => n < 2 ? 0 : -SWEEP / 2 + SWEEP * i / (n - 1);
  const disc = (c, x, y, r, color, a = 1) => { c.globalAlpha = a; c.fillStyle = color; c.beginPath(); c.arc(x, y, Math.max(0, r), 0, 7); c.fill(); c.globalAlpha = 1; };
  const bar = (c, l, t, r, b, k) => { c.beginPath(); c.roundRect(l, t, r - l, b - t, k); c.fill(); };
  // items: [{talk, slow}], at: 지금 순서, hand: 바늘 각도
  function dial(c, x, y, size, s, items, at, hand) {
    const r = size / 2, dot = r * .925, big = r * .047, small = r * .025, rim = r * .765, n = items.length;
    const faint = mix(s.body, s.ink, .55), slow = s.dark ? '#9fb2f0' : '#3f4f8f';
    items.forEach((it, i) => {
      const a = angle(i, n) * RAD, px = x + Math.sin(a) * dot, py = y - Math.cos(a) * dot;
      if (i === at) { disc(c, px, py, big * 1.75, CREAM); disc(c, px, py, big, '#b3262b'); }
      else if (it.talk) disc(c, px, py, big, s.ink);
      else disc(c, px, py, small, it.slow ? slow : faint);
    });
    for (let i = 5; i >= 1; i--) disc(c, x, y + r * .05, rim + r * .016 * i, mix(s.body, BLACK, .7), 16 / 255);
    const base = s.dark ? mix(s.body, WHITE, .16) : '#1b2549';
    disc(c, x, y, rim, mix(base, BLACK, .42));
    c.fillStyle = mix(base, WHITE, .07);
    for (let i = 0; i < 60; i++) { c.save(); c.translate(x, y); c.rotate((i * 6 + hand) * RAD); c.fillRect(-r * .018, -rim + r * .008, r * .036, r * .077); c.restore(); }
    for (let i = 0; i <= 10; i++) disc(c, x, y + r * .004 * i, rim * .89 - r * .004 * i, mix(mix(base, WHITE, .2), base, i / 10));
    c.save(); c.translate(x, y); c.rotate(hand * RAD); c.fillStyle = CREAM; bar(c, -r * .019, -rim * .82, r * .019, -rim * .57, r * .019); c.restore();
    disc(c, x, y, r * .355, mix(base, BLACK, .42));
    disc(c, x, y, r * .3, s.glow);
  }
  function knob(c, x, y, r, s, turn, open) {
    const base = s.dark ? mix(s.body, WHITE, .18) : '#26315a';
    for (let i = 4; i >= 1; i--) disc(c, x, y + r * .12, r * (1 + .035 * i), mix(s.body, BLACK, .7), 18 / 255);
    disc(c, x, y, r, mix(base, BLACK, .45));
    for (let i = 0; i <= 8; i++) disc(c, x - r * .02 * i, y - r * .028 * i, r * (.9 - .055 * i), mix(base, WHITE, .028 * i));
    c.save(); c.translate(x, y); c.rotate(turn * RAD); c.fillStyle = open ? s.glow : CREAM; bar(c, -r * .055, -r * .8, r * .055, -r * .2, r * .05); c.restore();
  }
  // 화면 배율에 맞춘 캔버스. 크기가 바뀌면 다시 그린다
  function surface(cv, paint) {
    const draw = () => {
      const w = cv.clientWidth, h = cv.clientHeight, k = Math.max(1, devicePixelRatio || 1);
      if (!w || !h) return;
      const W = Math.round(w * k), H = Math.round(h * k);
      if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
      const c = cv.getContext('2d'); c.setTransform(k, 0, 0, k, 0, 0); c.clearRect(0, 0, w, h); paint(c, w, h);
    };
    new ResizeObserver(draw).observe(cv); draws.push(draw);
    return draw;
  }
  const still = matchMedia('(prefers-reduced-motion:reduce)');
  function glider(ms, set) {                    // from → to를 부드럽게
    let raf = 0;
    return {stop: () => cancelAnimationFrame(raf), go(from, to) {
      cancelAnimationFrame(raf);
      if (still.matches || document.hidden || Math.abs(to - from) < .5) return set(to);
      const t0 = performance.now(), f = t => { const k = Math.min(1, Math.max(0, (t - t0) / ms)); set(from + (to - from) * (.5 - Math.cos(k * Math.PI) / 2)); if (k < 1) raf = requestAnimationFrame(f); };
      raf = requestAnimationFrame(f);
    }};
  }

  /* ---------- 큰 다이얼: 돌리면 한 칸씩 넘어가고, 둘레의 점을 눌러도 옮겨진다 ---------- */
  function Dial(cv, {aim: onAim, pick: onPick, tick}) {
    let items = [], at = -1, aim = -1, hand = -SWEEP / 2, grab = null;
    const size = () => Math.min(cv.clientWidth, cv.clientHeight) * .95;
    const draw = surface(cv, (c, w, h) => dial(c, w / 2, h / 2, size(), skin, items, aim >= 0 ? aim : at, hand));
    const g = glider(320, v => { hand = v; draw(); });
    const home = () => at < 0 ? -SWEEP / 2 : angle(at, items.length);
    const spot = e => { const b = cv.getBoundingClientRect(), x = e.clientX - b.left - b.width / 2, y = b.top + b.height / 2 - e.clientY; return {r: Math.hypot(x, y), deg: Math.atan2(x, y) / RAD}; };
    cv.addEventListener('pointerdown', e => {
      if (!items.length || (e.pointerType === 'mouse' && e.button !== 0)) return;
      const p = spot(e); if (p.r > size() / 2 * 1.08) return;
      g.stop(); grab = {id: e.pointerId, x: e.clientX, y: e.clientY, last: p.deg, turned: 0, from: Math.max(0, at), on: false};
      try { cv.setPointerCapture(e.pointerId); } catch (err) {}
      cv.classList.add('held');
    });
    cv.addEventListener('pointermove', e => {
      if (!grab || e.pointerId !== grab.id) return;
      if (!grab.on && Math.hypot(e.clientX - grab.x, e.clientY - grab.y) < (e.pointerType === 'mouse' ? 5 : 10)) return;
      grab.on = true;
      const p = spot(e), n = items.length; let d = p.deg - grab.last; if (d > 180) d -= 360; else if (d < -180) d += 360;
      grab.last = p.deg;
      const a = angle(grab.from, n);
      grab.turned = Math.max(-SWEEP / 2 - a, Math.min(SWEEP / 2 - a, grab.turned + d));
      hand = a + grab.turned;
      const i = n < 2 ? 0 : Math.max(0, Math.min(n - 1, Math.round((hand + SWEEP / 2) / SWEEP * (n - 1))));
      if (i !== (aim >= 0 ? aim : grab.from)) { tick(); onAim(i); }
      aim = i; draw();
    });
    const end = (e, ok) => {
      if (!grab || e.pointerId !== grab.id) return;
      const {on} = grab, p = spot(e), n = items.length; grab = null; cv.classList.remove('held');
      let to = -1;
      if (ok && on) to = aim;
      else if (ok && p.r > size() / 2 * .8) { const k = (p.deg + SWEEP / 2) / SWEEP * (n - 1); if (k > -.6 && k < n - .4) to = Math.max(0, Math.min(n - 1, Math.round(k))); }
      aim = -1; onAim(-1);
      if (to >= 0 && to !== at) onPick(to);
      g.go(hand, home()); draw();
    };
    cv.addEventListener('pointerup', e => end(e, true));
    cv.addEventListener('pointercancel', e => end(e, false));
    return {show(list, i) {
      const same = list.length === items.length && i === at;
      items = list; at = i;
      if (!grab) { if (!same) g.go(hand, home()); draw(); }
    }};
  }

  /* ---------- 메뉴 손잡이: 열면 돌아간다 ---------- */
  function Knob(cv) {
    let turn = 0, open = false;
    const draw = surface(cv, (c, w, h) => knob(c, w / 2, h / 2, Math.min(w, h) * .4, skin, turn, open)), g = glider(380, v => { turn = v; draw(); });
    return on => { if (on === open) return; open = on; g.go(turn, on ? 135 : 0); };
  }

  /* ---------- 채널 고르기: 누르거나 옆으로 밀어서 ---------- */
  function Slide(box, {pick, tick}) {
    const bs = [...box.querySelectorAll('button')]; let at = 0, aim = 0, held = null;
    const paint = k => bs.forEach((b, i) => { b.classList.toggle('lit', i === k); b.setAttribute('aria-pressed', String(i === at)); });
    const show = i => { at = aim = i; box.style.setProperty('--at', i); paint(i); };
    const cell = () => (box.clientWidth - 6) / bs.length, xOf = e => e.clientX - box.getBoundingClientRect().left - 3;
    const under = e => Math.max(0, Math.min(bs.length - 1, Math.floor(xOf(e) / cell())));
    box.addEventListener('pointerdown', e => { if (e.pointerType === 'mouse' && e.button !== 0) return; held = {id: e.pointerId, t: e.timeStamp, x: e.clientX}; });
    box.addEventListener('pointermove', e => {
      if (!held || e.pointerId !== held.id || (!held.on && (e.timeStamp - held.t < 90 || Math.abs(e.clientX - held.x) < 6))) return;
      if (!held.on) { held.on = true; box.classList.add('held'); try { box.setPointerCapture(e.pointerId); } catch (err) {} }
      box.style.setProperty('--at', Math.max(0, Math.min(bs.length - 1, xOf(e) / cell() - .5)));
      const k = under(e); if (k !== aim) { aim = k; paint(k); tick(); }
    });
    const up = (e, ok) => {
      if (!held || e.pointerId !== held.id) return;
      const {on} = held; held = null; box.classList.remove('held');
      if (!on) return;                                   // 그냥 누른 것은 아래 click에서
      const k = under(e), was = at; box.dataset.slid = '1'; setTimeout(() => delete box.dataset.slid, 50);
      show(was); if (ok && k !== was) { show(k); pick(k); }
    };
    box.addEventListener('pointerup', e => up(e, true));
    box.addEventListener('pointercancel', e => up(e, false));
    bs.forEach((b, i) => b.addEventListener('click', () => { if (box.dataset.slid || i === at) return; tick(); show(i); pick(i); }));
    return show;
  }

  return {NAMES, BODY, FIRST, wear, Dial, Knob, Slide};
})();
