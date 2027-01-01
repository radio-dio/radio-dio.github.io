# RADIODIO (안드로이드 앱)

웹 라디오와 따로 도는 앱. 대본과 목소리는 웹 라디오와 같은 것을 받아 튼다. 빌드는 build.sh(우분투 패키지만으로). test/는 편성·선곡·빠르기 시험, sim/은 가짜 안드로이드로 방송 한 회를 돌리는 시험(두 시험의 견본 경로는 작업 공간 기준).
서명 열쇠(key.jks)는 여기에 올리지 않는다. 글꼴: Pretendard(OFL), Archivo(OFL).
홈 화면 위젯(4×1. 채널은 고르기만, 다이얼은 앱을 열지 않고 듣던 자리부터 재생, 제목은 앱 열기): Widget.java, 그림은 Face.java, 누르는 자리는 res/layout/widget.xml. 폰 없이 그려 보기는 draw/W.java. 위젯만으로 듣는 시험은 sim/widget.sh(진짜 Station·Spot·Radio로).
