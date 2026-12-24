// 방송 예고 시험용. 알림을 받아 띄우고, 누르면 카운트다운 화면을 연다. 페이지 요청은 건드리지 않는다.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('push', e => {
  let d = {};
  try { d = e.data.json(); } catch {}
  const at = Number(d.at) || Date.now() + 300000;
  const clock = new Intl.DateTimeFormat('ko-KR', {timeZone: 'Asia/Seoul', hour: 'numeric', minute: '2-digit'}).format(at);
  const min = Math.round((at - Date.now()) / 60000);
  e.waitUntil(self.registration.showNotification('RADIODIO · Night', {
    body: (min > 0 ? min + '분 뒤, ' : '') + clock + '에 방송을 시작해요',
    icon: '../icons/icon-192.png?v=3', tag: 'onair', renotify: true, data: {at}
  }));
});
self.addEventListener('notificationclick', e => {
  e.notification.close();
  const url = new URL('./?at=' + e.notification.data.at, self.registration.scope).href;
  e.waitUntil((async () => {
    for (const c of await self.clients.matchAll({type: 'window'})) {
      try { await c.focus(); await c.navigate(url); return; } catch {}
    }
    await self.clients.openWindow(url);
  })());
});
