// 방송 예고 알림을 받아 띄운다(라디오 앱과 시험 페이지가 함께 씀). 작가 폰의 등록이 이 경로(test/)에 묶여 있어 자리를 옮기지 않는다. 페이지 요청은 건드리지 않는다.
// 알림의 내용: {ch, at, date, title} 라디오 앱을 연다 · {ch, late: true} 아직 준비 안 됨 · {at} 시험 페이지의 카운트다운
const NAMES = {night: 'Night', drive: 'Drive', space: 'Space'};
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('push', e => {
  let d = {};
  try { d = e.data.json(); } catch {}
  if (!d.at) d.at = Date.now() + 300000;
  const clock = new Intl.DateTimeFormat('ko-KR', {timeZone: 'Asia/Seoul', hour: 'numeric', minute: '2-digit'}).format(d.at);
  const min = Math.round((d.at - Date.now()) / 60000);
  e.waitUntil(self.registration.showNotification('RADIODIO · ' + (NAMES[d.ch] || 'Night'), {
    body: d.late ? '오늘 방송이 아직 준비되지 않았어요.' : d.title ? d.title + '\n' + clock + '에 시작해요' : (min > 0 ? min + '분 뒤, ' : '') + clock + '에 방송을 시작해요',
    icon: '../icons/icon-192.png?v=3', tag: 'onair', renotify: true, data: d
  }));
});
const ask = (c, d) => new Promise(f => {   // 이미 열려 있는 라디오가 대답하면 그 창을 쓴다
  const m = new MessageChannel(); m.port1.onmessage = () => f(true); setTimeout(() => f(false), 800);
  c.postMessage({onair: d}, [m.port2]);
});
self.addEventListener('notificationclick', e => {
  e.notification.close();
  const d = e.notification.data || {}, radio = new URL('../', self.registration.scope);
  e.waitUntil((async () => {
    if (!d.ch) return self.clients.openWindow(new URL('./?at=' + d.at, self.registration.scope).href);
    if (!d.late) for (const c of await self.clients.matchAll({type: 'window', includeUncontrolled: true})) {
      if (new URL(c.url).pathname.replace(/index\.html$/, '') === radio.pathname && await ask(c, {ch: d.ch, at: d.at, date: d.date})) { try { await c.focus(); } catch {} return; }
    }
    await self.clients.openWindow(new URL('?ch=' + d.ch + (d.late ? '' : '&at=' + d.at + '&date=' + d.date), radio).href);
  })());
});
