# RADIODIO

잠들기 전(Night)과 운전할 때(Drive) 듣는 개인 라디오. Lit은 The Literary Morning의 「공간으로 읽는 소설」과 「이 작가가 궁금하다」 낭독, Now는 음악만. 2027년 1월 4일부터 Night(소설)와 Drive(영화·미술·음악·스포츠 등)는 평일에 나가고, The Literary Morning에 같은 날 실리는 글과 원고가 같다.

- 화면: index.html (tempo.js, clip.js), 생김새는 look.js. 안드로이드 앱(android/)의 화면을 그대로 옮긴 것이라 앱의 그림을 바꾸면 look.js도 같이 바꾼다
- 열리는 모습: 폰과 좁은 창은 바로 라디오, PC의 넓은 탭은 폰 모양 새 창(?win=1)을 띄우는 문, 설치한 앱은 폰 크기 창
- 대본: episodes/night/, episodes/drive/ — 날짜.json과 index.json(최신이 앞)
- 아이콘: icons/, manifest.webmanifest

2026-12-22에 literarymorning.github.io/radio/에서 옮겨 왔다.


같이 듣기 시험(test/live.html)은 PeerJS 1.5.5(MIT)를 쓴다.

통화 견본(call/)은 가상의 인물과 통화하는 앱의 시험 자리다. 라디오와는 따로 움직이고, 라디오 화면에서 잇지 않는다. 인물은 call/people.js, 한글 문서 쓰기(hangul.js, hwpx-template.js)는 lightning-write에서 가져왔다.

통화 소설 견본 「내려야 한다」는 call/train/에 있다. 이야기와 인물은 story.js, 소리는 모두 직접 합성한 것이다.

두 번째 통화 소설 견본 「사과해야 한다」는 call/sorry/에 있다. 회선(line.js)은 call/train/의 것을 같이 쓴다.
