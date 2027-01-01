# RADIODIO: episodes/<채널>/<날짜>.json 의 꼭지마다 제미나이 목소리를 만들어 audio 브랜치에 둔다.
# GitHub Actions(.github/workflows/voice.yml)에서 실행한다. 저장소 비밀값 GEMINI_API_KEY(라디오용 계정의 키)가 필요하다.
# - 꼭지 하나 = 요청 한 번(2,000~2,300자). 무료 한도는 모델마다 하루 10번, 1분 3번, 한국 시간 오후 5시 무렵 초기화.
#   두 채널 다섯 꼭지씩 = 10번. 기본 모델의 하루 몫이 떨어지면 남은 꼭지는 가벼운 모델로 메워 그날 방송에 구멍이 없게 한다.
# - 결과: OUT/<채널>/<날짜>-<꼭지>-<글 지문>.mp3 와 OUT/<채널>/<날짜>.json(앱이 읽는 목록). 꼭지 하나를 만들 때마다 목록을 다시 쓴다.
# - 앱은 목록의 chars(글자 수)가 대본과 같을 때만 그 소리를 쓴다. 대본을 고치면 고친 꼭지만 다시 만든다.
# - 인사말(hi)은 다음 꼭지와 한 번에 읽혀 요청 수를 늘리지 않고, 다 만든 소리를 둘로 나눈다(tools/greet.py).
#   나눌 자리를 못 찾으면 붙은 채로 두고, 그때 앱은 인사말과 첫 이야기를 이어서 튼다.
# - 최근 KEEP일치만 남긴다. audio 브랜치는 늘 커밋 하나로 덮어써서 저장소가 불어나지 않게 한다.
import base64, datetime, glob, hashlib, json, os, re, struct, subprocess, sys, tempfile, time
import urllib.error, urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import greet

KEY = os.environ.get('GEMINI_API_KEY', '').strip()
BASE = os.environ.get('GEMINI_BASE', 'https://generativelanguage.googleapis.com/v1beta').rstrip('/')
OUT = os.environ.get('VOICE_OUT', 'voice-out')
GAP = float(os.environ.get('GEMINI_GAP', '21'))
MODELS = ['gemini-3.8-flash-tts', 'gemini-3.8-flash-lite-tts']
VOICE = 'Sulafat'
STYLES = {
    'night': 'A late-night Korean radio host talking softly to one listener who is about to fall asleep. '
             'Low, calm, warm female voice. Slightly slow pace, with gentle natural pauses between sentences and longer pauses between paragraphs. '
             'Intimate and sincere, never theatrical or announcer-like.',
    'drive': 'A warm Korean storyteller reading a short story aloud to someone driving on a long road. '
             'Clear, relaxed and lively female voice at a natural pace, with gentle pauses between paragraphs. Vivid but never theatrical or announcer-like.',
}
# 2027년 1월 4일부터 Drive는 창작 이야기가 아니라 영화·미술·음악 등을 읽는 글이다(The Literary Morning과 같은 원고)
DRIVE_ESSAY = ('A thoughtful Korean radio host talking to one listener on a drive about a film, a painting, a match or an event. '
               'Clear, bright and relaxed female voice at a natural pace, curious and warm, with a short breath between sentences and longer pauses between paragraphs. '
               'Never theatrical or announcer-like.')
KEEP = 21                    # 며칠 치를 남길지. 앱의 List가 스무 날 안의 회를 보인다(하루 21MB쯤, 다 차면 450MB쯤)
FRESH = 2                    # 며칠 안의 회만 만든다(지난 회에 한도를 쓰지 않게)
BITRATE = '48k'
KST = datetime.timezone(datetime.timedelta(hours=9))


class Day(Exception):
    """이 모델의 하루 한도를 다 씀"""


class Bad(Exception):
    """소리가 잘렸거나 없음"""


class Stop(Exception):
    """키 문제처럼 더 해 봐야 소용없는 오류"""


def text_of(t):              # 앱의 talkText와 같아야 한다
    return re.sub('[「」『』]', '', '\n\n'.join(t['paras']))


def u16(s):                  # 자바스크립트의 문자열 길이
    return len(s.encode('utf-16-le')) // 2


def style_of(ch, date):
    return DRIVE_ESSAY if ch == 'drive' and date >= '2027-01-04' else STYLES[ch]


def print_of(ch, text, date):
    return hashlib.sha1(f'{VOICE}|{style_of(ch, date)}\n{text}'.encode()).hexdigest()[:10]


def seconds(path):
    r = subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'default=nw=1:nk=1', path], capture_output=True, text=True)
    try:
        return float(r.stdout.strip())
    except ValueError:
        return 0.0


def ff(*a):
    subprocess.run(['ffmpeg', '-nostdin', '-loglevel', 'error', '-y', *a], check=True, timeout=300)


class Gemini:
    def __init__(self):
        self.last = 0.0
        self.variant = 0
        self.spent = set()   # 오늘 몫을 다 쓴(또는 없는) 모델

    def post(self, model, text, style):
        vc = {'voice': VOICE} if self.variant == 0 else {'prebuiltVoiceConfig': {'voiceName': VOICE}}
        body = {'contents': [{'role': 'user', 'parts': [{'text': text, 'speechMetadata': {'style': style}}]}],
                'generationConfig': {'responseModalities': ['AUDIO'], 'speechConfig': {'voiceConfig': vc}}}
        d = self.last + GAP - time.time()
        if d > 0:
            time.sleep(d)
        self.last = time.time()
        req = urllib.request.Request(f'{BASE}/models/{model}:generateContent', data=json.dumps(body).encode(), method='POST',
                                     headers={'Content-Type': 'application/json', 'x-goog-api-key': KEY})
        try:
            with urllib.request.urlopen(req, timeout=600) as r:
                return 200, r.read().decode()
        except urllib.error.HTTPError as e:
            return e.code, e.read().decode('utf-8', 'replace')

    def say(self, model, text, style):
        soft = 0
        while True:
            try:
                code, raw = self.post(model, text, style)
            except (urllib.error.URLError, TimeoutError, OSError) as e:
                code, raw = 599, str(e)
            if code == 200:
                c = (json.loads(raw).get('candidates') or [{}])[0]
                part = next((p for p in (c.get('content') or {}).get('parts') or [] if p.get('inlineData') or p.get('inline_data')), None)
                if not part:
                    raise Bad(f"소리 없는 답({c.get('finishReason')})")
                d = part.get('inlineData') or part.get('inline_data')
                data = base64.b64decode(d.get('data') or '')
                if data[:4] != b'RIFF':
                    m = re.search(r'rate=(\d+)', d.get('mimeType') or d.get('mime_type') or '')
                    rate = int(m.group(1)) if m else 24000
                    data = (b'RIFF' + struct.pack('<I', 36 + len(data)) + b'WAVEfmt ' + struct.pack('<IHHIIHH', 16, 1, 1, rate, rate * 2, 2, 16)
                            + b'data' + struct.pack('<I', len(data)) + data)
                if c.get('finishReason') not in (None, 'STOP', 'FINISH_REASON_UNSPECIFIED'):
                    raise Bad(c.get('finishReason'))
                return data
            msg = raw[:300].replace('\n', ' ')
            if code == 429 and re.search(r'per.?day|daily', raw, re.I):
                raise Day(msg)
            if code == 403 or (code == 400 and re.search(r'api.?key', raw, re.I)):
                raise Stop(f'제미나이 키를 쓸 수 없음(Settings → Secrets의 GEMINI_API_KEY 확인): {msg}')
            if code == 404:
                raise Day(f'모델 없음: {msg}')
            if code == 400 and self.variant == 0:
                self.variant = 1
                continue
            if code == 429 or code >= 500:
                soft += 1
                if soft > 4:
                    raise Bad(f'{code}: {msg}')
                m = re.search(r'"retryDelay":\s*"(\d+)', raw)
                time.sleep(min(90, int(m.group(1)) + 2 if m else 25) if GAP else 0)
                continue
            raise Bad(f'{code}: {msg}')

    def make(self, ch, text, out, date):
        """mp3를 만들고 쓴 모델을 돌려준다. 잘린 소리는 한 번 더 만든다."""
        bad = 0
        for model in MODELS:
            while model not in self.spent:
                try:
                    data = self.say(model, text, style_of(ch, date))
                    with tempfile.TemporaryDirectory() as tmp:
                        w = f'{tmp}/a.wav'
                        open(w, 'wb').write(data)
                        s, n = seconds(w), len(re.findall(r'[가-힣0-9]', text))
                        if not 2.0 <= n / max(s, 0.01) <= 11.0:      # 너무 짧으면 잘림, 너무 길면 되풀이나 긴 침묵
                            raise Bad(f'{n}자에 {s:.0f}초')
                        # 앞뒤 빈 소리를 짧게 맞추고 크기를 고르게
                        trim = 'silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.15'
                        cut = f'{tmp}/b.wav'             # 두 번에 나눠서: 한 번에 하면 긴 소리에서 ffmpeg이 멈춘다
                        ff('-i', w, '-af', f'{trim},areverse,{trim.replace("0.15", "0.5")},areverse', '-ac', '1', '-ar', '24000', cut)
                        if seconds(cut) < s * 0.7:
                            raise Bad(f'빈 소리가 너무 많음({s:.0f}초 가운데 {seconds(cut):.0f}초)')
                        ff('-i', cut, '-af', 'loudnorm=I=-18:TP=-1.5:LRA=11', '-ac', '1', '-ar', '24000', '-c:a', 'libmp3lame', '-b:a', BITRATE, out)
                    return model
                except Day as e:
                    print(f'  {model} 오늘 몫을 다 씀: {str(e)[:160]}', flush=True)
                    self.spent.add(model)
                except Bad as e:
                    bad += 1
                    print(f'  다시 만듦({e})', flush=True)
                    if bad >= 3:
                        raise
        raise Day('두 모델 모두 오늘 몫을 다 씀')


def units(talks):            # 한 번에 읽힐 묶음: 보통 꼭지 하나, 인사말은 다음 꼭지와 함께
    out, i = [], 0
    while i < len(talks):
        n = 2 if talks[i]['key'] == 'hi' and i + 1 < len(talks) else 1
        out.append(talks[i:i + n])
        i += n
    return out


def split(whole, hi, rest, a, b):
    """붙은 소리를 인사말 a와 첫 이야기 b로 나눈다. 못 나누면 False"""
    try:
        at = greet.find_cut(whole, hi, rest, seconds(whole))
        if at is None:
            return False
        tidy = 'silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.15'
        tail = 'areverse,silenceremove=start_periods=1:start_threshold=-50dB:start_silence=0.5,areverse'
        enc = ['-ac', '1', '-ar', '24000', '-c:a', 'libmp3lame', '-b:a', '64k']
        ff('-t', f'{at:.3f}', '-i', whole, '-af', tail, *enc, a)
        ff('-ss', f'{at:.3f}', '-i', whole, '-af', tidy, *enc, b)
        return seconds(a) > 2 and seconds(b) > 10
    except Exception as e:
        print(f'  인사말을 나누지 못함: {str(e)[:200]}', flush=True)
        return False


def main():
    now = datetime.datetime.now(KST).date()
    today = datetime.date.fromisoformat(os.environ['VOICE_TODAY']) if os.environ.get('VOICE_TODAY') else now
    g, failed, waiting = Gemini(), [], False
    if KEY:                  # 앱은 이 파일이 있으면 폰에서 저절로 목소리를 만들지 않는다(같은 한도를 두 번 쓰지 않게)
        os.makedirs(OUT, exist_ok=True)
        json.dump({'at': datetime.datetime.now(KST).isoformat(timespec='minutes')}, open(f'{OUT}/server.json', 'w'))
    jobs = []
    for ch in STYLES:
        for p in glob.glob(f'episodes/{ch}/2*.json'):
            date = os.path.basename(p)[:-5]
            ep = json.load(open(p, encoding='utf-8'))
            if any('from' in t for t in ep['talks']):          # 옛 꼴(연장 꼭지가 있는 회)은 폰에서 만들던 그대로
                continue
            if (today - datetime.date.fromisoformat(date)).days < FRESH:
                jobs.append((date, ch, ep))
    # 최근에 쓴 회부터, Night 먼저. 2027년 1월 2일까지의 Drive는 하루 앞서 썼으므로 하루를 빼고 견준다(1월 3일부터는 둘 다 그날 날짜)
    jobs.sort(key=lambda j: (datetime.date.fromisoformat(j[0]) - datetime.timedelta(days=j[1] == 'drive' and j[0] < '2027-01-03'), j[1] == 'night'), reverse=True)
    for date, ch, ep in jobs:
        os.makedirs(f'{OUT}/{ch}', exist_ok=True)
        mf = f'{OUT}/{ch}/{date}.json'
        old = json.load(open(mf, encoding='utf-8'))['talks'] if os.path.exists(mf) else {}
        new = {}

        def save():
            json.dump({'date': date, 'voice': VOICE, 'talks': new}, open(mf, 'w', encoding='utf-8'), ensure_ascii=False)
        keep = set()
        for u in units(ep['talks']):
            t = u[-1]
            text = '\n\n'.join(text_of(x) for x in u)
            name = f"{date}-{t['key']}-{print_of(ch, text, date)}.mp3"
            path = f'{OUT}/{ch}/{name}'
            halves = [f"{date}-{x['key']}-{print_of(ch, text, date)}-{n}.mp3" for n, x in enumerate(u, 1)] if len(u) == 2 else []

            def cut():       # 붙은 소리를 나눠 목록에 넣는다
                a, b = (f'{OUT}/{ch}/{h}' for h in halves)
                if not split(path, text_of(u[0]), text_of(t), a, b):
                    return
                m = new[t['key']]['model']
                for x, h in zip(u, halves):
                    new[x['key']] = {'file': h, 'seconds': round(seconds(f'{OUT}/{ch}/{h}'), 1), 'chars': u16(text_of(x)), 'model': m}
            if halves and all((old.get(x['key']) or {}).get('file') == h and os.path.exists(f'{OUT}/{ch}/{h}') for x, h in zip(u, halves)):
                for x in u:
                    new[x['key']] = old[x['key']]
                if os.path.exists(path):
                    keep.add(name)
                continue
            if (old.get(t['key']) or {}).get('file') == name and os.path.exists(path):
                new[t['key']] = old[t['key']]
                if halves:   # 전에 붙은 채로 만든 소리: 다시 읽히지 않고 나누기만. 이미 열려 있는 앱이 쓰고 있을 수 있어 원래 것도 둔다
                    keep.add(name)
                    cut()
                    save()
                continue
            if not KEY:
                waiting = True
                continue
            print(f"{ch} {date} {t['key']} ({len(text)}자)", flush=True)
            try:
                model = g.make(ch, text, path, date)
                new[t['key']] = {'file': name, 'seconds': round(seconds(path), 1), 'chars': u16(text), 'model': model}
                if halves:
                    cut()
                save()
                print(f"  완료 {model} {new[t['key']]['seconds']}초", flush=True)
            except Stop as e:
                failed.append(str(e))
                if os.path.exists(f'{OUT}/server.json'):
                    os.remove(f'{OUT}/server.json')      # 키가 안 되면 폰에서 만들 수 있게
                break
            except Day:
                failed.append(f"{ch} {date} {t['key']}: 오늘 한도를 다 써서 다음 실행에서 만든다")
            except Exception as e:
                failed.append(f"{ch} {date} {t['key']}: {str(e)[:200]}")
        save()
        used = {v['file'] for v in new.values()} | keep
        for f in glob.glob(f'{OUT}/{ch}/{date}-*.mp3'):
            if os.path.basename(f) not in used:
                os.remove(f)
        if failed and 'GEMINI_API_KEY' in failed[-1]:
            break
    for f in glob.glob(f'{OUT}/*/2*'):
        if (today - datetime.date.fromisoformat(os.path.basename(f)[:10])).days >= KEEP:
            os.remove(f)
    if waiting:
        print('::warning::GEMINI_API_KEY가 아직 없어 목소리를 만들지 않음(앱은 폰에서 만든다)', flush=True)
    if failed:
        open(os.environ.get('VOICE_FAILED', '/tmp/voice_failed'), 'w').write('\n'.join(failed) + '\n')
        print('\n'.join(failed), file=sys.stderr)


if __name__ == '__main__':
    main()
