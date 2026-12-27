/* 그가 앉은 자리에서 보이는 것: 맞은편 열차 창. 창에 그가 비친다 */
const View = (() => {
  const cv = document.getElementById('view'), g = cv.getContext('2d'), still = matchMedia('(prefers-reduced-motion:reduce)').matches;
  let W = 0, H = 0, scene = 'stand', v = 0, want = 0, x = 0, shake = 0, on = false, last = 0, gone = 0, lit = 0;
  const size = () => { const d = Math.min(2, devicePixelRatio || 1); W = innerWidth; H = innerHeight; cv.width = W * d; cv.height = H * d; g.setTransform(d, 0, 0, d, 0, 0); };
  addEventListener('resize', () => { if (on) size(); });
  const rr = (a, b, w, h, r) => { g.beginPath(); g.roundRect(a, b, w, h, r); };
  function lamps(X, Y, w, h, n, col, alpha) {                // 지나가는 터널 등. 빠를수록 길게 끌린다
    const gap = 330, len = 10 + Math.min(260, v * 120), off = ((x % gap) + gap) % gap;
    for (const [yy, a, th] of n) for (let i = -1; i < w / gap + 2; i++) { const a0 = X + i * gap - off + yy * 90, gr = g.createLinearGradient(a0, 0, a0 + len, 0); gr.addColorStop(0, 'rgba(' + col + ',0)'); gr.addColorStop(.35, 'rgba(' + col + ',' + a * alpha + ')'); gr.addColorStop(1, 'rgba(' + col + ',0)'); g.fillStyle = gr; g.fillRect(a0, Y + h * yy, len, th); }
  }
  function him(cx, base, s) {                                // 창에 비친 사람: 까만 정장, 하얀 셔츠. 얼굴은 보이지 않는다
    g.save(); g.filter = 'blur(' + (s * .022).toFixed(1) + 'px)'; g.globalAlpha = scene === 'ride' ? .62 : .4;
    g.fillStyle = '#05080b'; g.beginPath(); g.moveTo(cx - s * .56, base); g.quadraticCurveTo(cx - s * .52, base - s * .50, cx - s * .16, base - s * .60); g.lineTo(cx + s * .16, base - s * .60); g.quadraticCurveTo(cx + s * .52, base - s * .50, cx + s * .56, base); g.fill();
    g.fillStyle = '#4f5a5e'; g.beginPath(); g.ellipse(cx, base - s * .82, s * .155, s * .20, 0, 0, 7); g.fill(); g.fillRect(cx - s * .065, base - s * .68, s * .13, s * .12);
    g.save(); g.globalAlpha = 1; g.fillStyle = scene === 'ride' ? '#070a0e' : '#2c3634'; g.beginPath(); g.moveTo(cx - s * .175, base - s * .80); g.bezierCurveTo(cx - s * .21, base - s * 1.09, cx + s * .21, base - s * 1.09, cx + s * .175, base - s * .80); g.bezierCurveTo(cx + s * .15, base - s * .90, cx + s * .06, base - s * .93, cx - s * .03, base - s * .915); g.bezierCurveTo(cx - s * .10, base - s * .91, cx - s * .15, base - s * .88, cx - s * .175, base - s * .80); g.fill(); g.restore();
    g.fillStyle = '#d5dcd9'; g.beginPath(); g.moveTo(cx - s * .105, base - s * .60); g.lineTo(cx + s * .105, base - s * .60); g.lineTo(cx, base - s * .17); g.fill(); g.restore();
  }
  function draw(t) {
    if (!on) return; const dt = Math.min(.05, (t - last) / 1000 || 0); last = t; v += (want - v) * Math.min(1, dt * .9); if (!still) x += v * 620 * dt; if (scene === 'off' && lit === 1) gone += dt;
    g.save(); g.fillStyle = '#12181e'; g.fillRect(0, 0, W, H); if (shake && !still) g.translate((Math.random() - .5) * shake * 9, (Math.random() - .5) * shake * 6);
    const cw = Math.min(W, 760), X = (W - cw) / 2;
    if (scene === 'off') {                                   // 승강장. 열차가 지나가고 나면 빈 벽만 남는다
      const gr = g.createLinearGradient(0, 0, 0, H); gr.addColorStop(0, '#2d383f'); gr.addColorStop(.5, '#4a5a60'); gr.addColorStop(.62, '#20282e'); gr.addColorStop(1, '#0f1418'); g.fillStyle = gr; g.fillRect(-20, -20, W + 40, H + 40);
      g.strokeStyle = 'rgba(210,222,220,.09)'; g.lineWidth = 1; for (let y = H * .16; y < H * .55; y += 34) { g.beginPath(); g.moveTo(0, y); g.lineTo(W, y); g.stroke(); }
      g.fillStyle = 'rgba(233,228,201,.75)'; g.fillRect(0, H * .60, W, 5);
      if (lit) { const e = Math.max(0, gone - 1.4), p = e * e * 95, L = 2600 - p; if (L > -W) { g.fillStyle = '#1a2127'; g.fillRect(L - 2600, H * .19, 2600 + 0, H * .375); for (let i = 0; i < 9; i++) { const a = L - 2600 + 40 + i * 286; g.fillStyle = 'rgba(226,232,214,.88)'; rr(a, H * .245, 200, H * .165, 14); g.fill(); g.save(); rr(a, H * .245, 200, H * .165, 14); g.clip(); g.fillStyle = 'rgba(34,44,50,.62)'; for (const [u, k] of [[44 + i * 17 % 30, 1], [112 + i * 11 % 24, .92], [172, 1.05]]) { if ((i + Math.round(u)) % 5 === 0) continue; const b = H * .41, z = H * .062 * k; g.beginPath(); g.ellipse(a + u, b - z * 1.35, z * .30, z * .38, 0, 0, 7); g.fill(); g.beginPath(); g.moveTo(a + u - z * .72, b + 4); g.quadraticCurveTo(a + u - z * .62, b - z * .92, a + u, b - z * .95); g.quadraticCurveTo(a + u + z * .62, b - z * .92, a + u + z * .72, b + 4); g.fill(); } g.restore(); } } }
    } else {
      const wx = X + cw * .07, wy = H * .17, ww = cw * .86, wh = H * .40; g.save(); rr(wx, wy, ww, wh, 26); g.clip();
      if (scene === 'stand') { const gr = g.createLinearGradient(0, wy, 0, wy + wh); gr.addColorStop(0, '#8b9a98'); gr.addColorStop(1, '#53625f'); g.fillStyle = gr; g.fillRect(wx, wy, ww, wh); g.fillStyle = 'rgba(38,48,52,.55)'; g.fillRect(wx + ww * .13, wy, ww * .07, wh); g.fillRect(wx + ww * .80, wy, ww * .07, wh); g.fillStyle = 'rgba(240,240,222,.8)'; g.fillRect(wx, wy + wh * .12, ww, 5); }
      else { g.fillStyle = '#080c11'; g.fillRect(wx, wy, ww, wh); lamps(wx, wy, ww, wh, [[.16, .95, 7], [.42, .34, 3], [.86, .5, 4]], '233,232,205', 1); }
      him(wx + ww * .5, wy + wh + 4, Math.min(ww * .72, wh * .86)); g.restore();
      g.strokeStyle = '#2b353d'; g.lineWidth = 9; rr(wx, wy, ww, wh, 26); g.stroke(); g.fillStyle = '#1a2229'; g.fillRect(0, wy + wh + 26, W, 3);
    }
    const s = g.createLinearGradient(0, H * .55, 0, H); s.addColorStop(0, 'rgba(12,17,23,0)'); s.addColorStop(.45, 'rgba(12,17,23,.85)'); s.addColorStop(1, '#0c1117'); g.fillStyle = s; g.fillRect(-20, H * .55, W + 40, H); g.restore(); requestAnimationFrame(draw);
  }
  return {
    start(s) { scene = s; v = want = s === 'ride' ? 1 : 0; shake = 0; gone = 0; lit = 0; if (!on) { on = true; size(); last = performance.now(); requestAnimationFrame(draw); } },
    stop() { on = false; }, speed(n, sh) { want = n; shake = sh || 0; },
    leave() { scene = 'off'; gone = 0; lit = 1; }, step() { scene = 'off'; gone = 0; lit = 2; }, get scene() { return scene; }
  };
})();
