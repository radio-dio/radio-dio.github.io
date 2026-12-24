// 방송 예고 알림을 한 번 보낸다(시험). 비밀값 PUSH_TEST는 test/ 페이지가 만든 등록 글.
// 저장소가 공개라 실행 기록에 받는 주소가 남지 않게, 오류는 상태 번호만 적는다.
import webpush from 'web-push';
let k;
try { k = JSON.parse(process.env.PUSH_TEST); } catch { console.log('PUSH_TEST가 없거나 글이 잘렸음'); process.exit(1); }
const min = Math.min(30, Math.max(1, Number(process.env.MINUTES) || 10));
const at = Date.now() + min * 60000;
try {
  const r = await webpush.sendNotification(k.sub, JSON.stringify({at}), {
    vapidDetails: {subject: 'https://radio-dio.github.io', publicKey: k.pub, privateKey: k.priv}, TTL: min * 60, urgency: 'high'});
  console.log('보냄', r.statusCode, '시작 예정', new Date(at).toISOString());
} catch (e) { console.log('보내지 못함', e.statusCode || e.code || e.name); process.exit(1); }
