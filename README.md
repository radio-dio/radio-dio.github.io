# RADIODIO

잠들기 전(Night)과 운전할 때(Drive) 듣는 개인 라디오.

- 화면: index.html (tempo.js, clip.js)
- 대본: episodes/night/, episodes/drive/ — 날짜.json과 index.json(최신이 앞)
- 아이콘: icons/, manifest.webmanifest

2026-12-22에 literarymorning.github.io/radio/에서 옮겨 왔다.


같이 듣기 시험(test/live.html)은 PeerJS 1.5.5(MIT)를 쓴다.

통화 견본(call/)은 가상의 인물과 통화하는 앱의 시험 자리다. 라디오와는 따로 움직이고, 라디오 화면에서 잇지 않는다. 인물은 call/people.js, 한글 문서 쓰기(hangul.js, hwpx-template.js)는 lightning-write에서 가져왔다.

통화 소설 견본 「내려야 한다」는 call/train/에 있다. 이야기와 인물은 story.js, 소리는 모두 직접 합성한 것이다.

두 번째 통화 소설 견본 「사과해야 한다」는 call/sorry/에 있다. 회선(line.js)은 call/train/의 것을 같이 쓴다.
