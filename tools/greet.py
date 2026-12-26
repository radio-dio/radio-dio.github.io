# 인사말(hi)과 첫 이야기는 제미나이에 한 번에 읽히고(한도 때문에) 여기서 둘로 나눈다. 사이에 곡이 들어간다.
# 쉼의 길이만으로는 문단 끝을 가릴 수 없어서, 말을 받아쓴 글을 대본과 견주어 인사말이 끝나는 쉼을 찾는다.
# 받아쓰기: sherpa-onnx + 한국어 zipformer(ASR_DIR에 푼 모델). 자신이 없으면 None을 돌려주고, 그때 앱은 나누지 않고 이어서 튼다.
import difflib, glob, os, re, subprocess

SURE, AHEAD = 0.55, 0.12            # 앞뒤 글이 이만큼은 맞아야 하고, 다음 후보보다 이만큼은 앞서야 한다
RATE = 16000
_rec = None


def plain(s):
    return re.sub('[^가-힣]', '', s)          # 숫자는 읽는 꼴이 달라 견주지 않는다


def recognizer():
    global _rec
    if _rec is None:
        import sherpa_onnx
        d = os.environ['ASR_DIR']
        f = lambda n: glob.glob(f'{d}/{n}')[0]
        _rec = sherpa_onnx.OfflineRecognizer.from_transducer(
            encoder=f('encoder*int8.onnx'), decoder=f('decoder*avg-1.onnx'), joiner=f('joiner*int8.onnx'),
            tokens=f('tokens.txt'), num_threads=2)
    return _rec


def like(a, b):
    return difflib.SequenceMatcher(None, a, b, autojunk=False).ratio() if a and b else 0.0


def find_cut(path, hi, rest, total, log=print):
    """인사말이 끝나는 쉼의 가운데(초). 못 찾으면 None"""
    import numpy as np
    a, b = plain(hi), plain(rest)
    upto = min(total, total * len(a) / max(1, len(a) + len(b)) * 1.5 + 25)
    raw = subprocess.run(['ffmpeg', '-nostdin', '-loglevel', 'error', '-t', f'{upto:.2f}', '-i', path, '-ac', '1', '-ar', str(RATE), '-f', 'f32le', '-'],
                         capture_output=True, check=True, timeout=120).stdout
    x = np.frombuffer(raw, dtype=np.float32)
    hop = RATE // 100
    db = 20 * np.log10(np.sqrt((x[:len(x) // hop * hop].reshape(-1, hop) ** 2).mean(1)) + 1e-9)
    quiet, gaps, s = db < -38, [], None
    for i, q in enumerate(list(quiet) + [False]):
        if q and s is None:
            s = i
        elif not q and s is not None:
            if i - s >= 28 and s > 0:
                gaps.append((s / 100, i / 100))
            s = None
    said, at = [], 0.0
    for s, e in gaps + [(len(x) / RATE, len(x) / RATE)]:
        st = recognizer().create_stream()
        seg = x[int(max(0, at - 0.1) * RATE):int((s + 0.1) * RATE)]
        st.accept_waveform(RATE, np.concatenate([seg, np.zeros(RATE // 2, np.float32)]))
        recognizer().decode_stream(st)
        said.append(plain(st.result.text))
        at = e
    marks = []                          # (맞음, 쉼 길이, 자리, 앞에 받아쓴 글자 수)
    for j, (s, e) in enumerate(gaps):
        head, tail = ''.join(said[:j + 1]), ''.join(said[j + 1:])
        marks.append((min(like(head[-24:], a[-24:]), like(tail[:24], b[:24])), e - s, (s + e) / 2, len(head)))
    if not marks:
        return None
    marks.sort(reverse=True)
    best = marks[0]                     # 숨소리만 사이에 둔 쉼 둘은 같은 자리로 보고 긴 쪽을 쓴다
    other = max((m[0] for m in marks if abs(m[3] - best[3]) > 3), default=0.0)
    ok = best[0] >= SURE and best[0] - other >= AHEAD
    log(f"  인사말 끝 {best[2]:.2f}초 (맞음 {best[0]:.2f}, 다음 {other:.2f}){'' if ok else ' — 자신이 없어 나누지 않음'}")
    return best[2] if ok else None
