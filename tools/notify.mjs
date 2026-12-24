// 방송 예고 알림을 정한 시각에 보낸다(.github/workflows/notify.yml).
// GitHub의 예약 실행은 몇 시간씩 늦기도 해서, 하루 종일 여러 번 깨우고 먼저 온 실행이 다음 시각까지 기다렸다가 보낸다.
// 두 번 보내지 않도록, 보내기 직전에 태그 onair/<날짜>-<채널>을 만든다(이미 있으면 다른 실행이 보낸 것).
// 저장소가 공개라 실행 기록에 받는 주소를 남기지 않는다. 비밀값 PUSH_TEST는 test/ 페이지가 만든 등록 글.
const MIN = 60000, HOUR = 60 * MIN, KST = 9 * HOUR;
const SLOTS = [{ch: 'drive', hour: 9, hold: true}, {ch: 'space', hour: 12, day: 6}, {ch: 'night', hour: 21}];
const LEAD = 5 * MIN;            // 알림 뒤 연주곡이 나오는 시간
const LATE = 45 * MIN;           // 이만큼까지 늦은 것은 바로 보낸다
export const WAIT = 345 * MIN;   // 이보다 먼 시각은 다음 실행에 맡긴다(실행 하나는 여섯 시간까지)

// 지금 맡을 방송: 조금 전에 지난 것부터 가까운 차례로 {ch, date, t}
export function due(now, ahead = WAIT) {
  const out = [], day0 = Math.floor((now + KST) / (24 * HOUR));
  for (const d of [day0 - 1, day0, day0 + 1]) for (const s of SLOTS) {
    const day = new Date(d * 24 * HOUR);
    if (s.day != null && day.getUTCDay() !== s.day) continue;
    const t = d * 24 * HOUR + s.hour * HOUR - KST;
    if (t >= now - LATE && t <= now + ahead) out.push({hold: s.hold, ch: s.ch, date: day.toISOString().slice(0, 10), t});
  }
  return out.sort((a, b) => a.t - b.t);
}

const RADIO = 'https://radio-dio.github.io/', LM = 'https://literarymorning.github.io/', VOICES = 'https://raw.githubusercontent.com/radio-dio/radio-dio.github.io/audio/';
const json = async (f, u) => { const r = await f(u + '?t=' + Date.now()); if (r.status === 404) return null; if (!r.ok) throw new Error(u + ' ' + r.status); return r.json(); };
// 그날의 회와 목소리가 있으면 제목, 없으면 null
export async function ready(ch, date, f = fetch) {
  if (ch === 'space') {
    const e = ((await json(f, LM + 'essays.json'))?.essays || []).find(x => x.date === date), a = e && await json(f, `${LM}essays/${date}.json`);
    return a?.audio?.url ? `「${e.work}」 ${e.author || ''}`.trim() : null;
  }
  const e = (await json(f, `${RADIO}episodes/${ch}/index.json`) || []).find(x => x.date === date), v = e && await json(f, `${VOICES}${ch}/${date}.json`);
  return v && Object.keys(v.talks || {}).length ? e.title : null;
}
const sleep = ms => new Promise(f => setTimeout(f, ms));
async function tries(fn) { for (let i = 0; ; i++) try { return await fn(); } catch (e) { if (i >= 3) throw e; await sleep(10000); } }
const REPO = 'https://api.github.com/repos/' + process.env.GITHUB_REPOSITORY;
const gh = (path, o = {}) => fetch(REPO + path, {...o, headers: {authorization: 'Bearer ' + process.env.GH_TOKEN, accept: 'application/vnd.github+json'}});

// 다음 실행을 이어 띄운다. 예약은 자주 빠지고(첫날 일곱 번 가운데 한 번) 밤사이에는 깨워 줄 다른 일도 없어서, 아침 Drive까지는 실행이 스스로 이어진다
async function next(why) {
  const r = await tries(async () => { const q = await gh('/actions/workflows/notify.yml/dispatches', {method: 'POST', body: JSON.stringify({ref: 'main', inputs: {after: process.env.GITHUB_RUN_ID}})}); if (q.status >= 500) throw new Error(q.status); return q.status; });
  console.log(`다음 실행을 띄움 (${why})`, r);
  if (r >= 300) process.exitCode = 1;
}
async function main() {
  const {default: webpush} = await import('web-push');
  let k; try { k = JSON.parse(process.env.PUSH_TEST); } catch { console.log('PUSH_TEST가 없거나 글이 잘렸음'); process.exit(1); }
  // 먼저 온 실행이 기다리고 있으면 맡긴다(나를 띄운 앞 실행은 곧 끝나니 빼고 센다)
  const busy = async () => ((await (await gh('/actions/workflows/notify.yml/runs?status=in_progress&per_page=20')).json()).workflow_runs || []).some(r => r.id < Number(process.env.GITHUB_RUN_ID) && String(r.id) !== process.env.AFTER);
  const list = due(Date.now());
  const seen = async s => (await gh(`/git/ref/tags/onair/${s.date}-${s.ch}`)).status === 200;
  let s = null; for (const x of list) if (!await seen(x)) { s = x; break; }
  if (await busy()) return console.log('다른 실행이 기다리는 중');
  if (!s) {
    const far = due(Date.now(), 13 * HOUR).find(x => x.hold && x.t > Date.now() + WAIT);
    if (!far) return console.log('가까운 방송이 없거나 이미 알렸음');
    const ms = Math.min(Number(process.env.HOLD || 0) * MIN || WAIT, far.t - WAIT + MIN - Date.now());
    console.log(`${far.date} ${far.ch}까지 멀어서 ${Math.round(ms / MIN)}분 뒤 다음 실행에 넘김`);
    for (const end = Date.now() + ms; Date.now() < end;) await sleep(Math.min(MIN, Math.max(1, end - Date.now())));
    return next(far.date + ' ' + far.ch);
  }
  console.log(`${s.date} ${s.ch}: ${Math.round((s.t - Date.now()) / MIN)}분 기다림`);
  while (Date.now() < s.t) await sleep(Math.min(MIN, s.t - Date.now()));
  let title = null; try { title = await tries(() => ready(s.ch, s.date)); } catch (e) { console.log('회를 확인하지 못함', e.message); }
  const claim = await tries(async () => { const r = await gh('/git/refs', {method: 'POST', body: JSON.stringify({ref: `refs/tags/onair/${s.date}-${s.ch}`, sha: process.env.GITHUB_SHA})}); if (r.status >= 500) throw new Error(r.status); return r.status; });
  if (claim === 422) return console.log('다른 실행이 이미 보냄');
  if (claim !== 201) console.log('표시를 남기지 못함', claim);
  const at = Date.now() + LEAD, msg = title ? {ch: s.ch, at, date: s.date, title} : {ch: s.ch, late: true};
  try {
    const code = await tries(() => webpush.sendNotification(k.sub, JSON.stringify(msg), {vapidDetails: {subject: 'https://radio-dio.github.io', publicKey: k.pub, privateKey: k.priv}, TTL: 3600, urgency: 'high'}).then(r => r.statusCode, e => { if (e.statusCode && e.statusCode < 500 && e.statusCode !== 429) return e.statusCode; throw new Error(e.code || e.name); }));
    console.log(code < 300 ? '보냄' : '보내지 못함', code, `정한 시각보다 ${((at - LEAD - s.t) / 1000).toFixed(0)}초 뒤`, title ? '' : '(방송이 준비되지 않음)');
    if (code >= 300) process.exitCode = 1;
  } catch (e) { console.log('보내지 못함', e.message); process.exitCode = 1; }
  if (due(Date.now(), 13 * HOUR).some(x => x.t > Date.now() && (x.hold || x.t <= Date.now() + WAIT))) await next('다음 방송');
  // 사흘 지난 표시는 치운다
  const old = new Date(Date.now() - 72 * HOUR).toISOString().slice(0, 10);
  for (const r of await (await gh('/git/matching-refs/tags/onair/')).json()) if (r.ref.slice(16, 26) < old) await gh('/git/' + r.ref, {method: 'DELETE'});
}
if (process.env.GITHUB_RUN_ID) main();
