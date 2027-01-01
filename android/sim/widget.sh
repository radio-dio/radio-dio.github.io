# 위젯만으로 듣기: 채널 고르기, 듣던 자리부터 재생
cd "$(dirname "$0")"; rm -rf outw; mkdir outw; S=../src/kr/radiodio/app
javac -encoding UTF-8 -nowarn -cp /usr/share/java/json-latest.jar -d outw $(find fake/android ../draw/android fakew -name '*.java') $S/{Song,Facts,Names,Show,Plan,Spot,Mood,Now,Space,Radio,Station,Face,Skin,Art}.java V.java 2>&1 | grep -v "Picked\|^Note" ; java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Djava.awt.headless=true -cp outw:/usr/share/java/json-latest.jar kr.radiodio.app.V 2>&1 | grep -v Picked
