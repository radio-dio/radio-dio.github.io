cd "$(dirname "$0")"; rm -rf out; mkdir out; S=../src/kr/radiodio/app
javac -encoding UTF-8 -nowarn -cp /usr/share/java/json-latest.jar -d out $(find fake -name '*.java') $S/{Song,Names,Show,Plan,Spot,Mood,Now,Space,Radio}.java S.java 2>&1 | grep -v "Picked\|^Note" ; java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp out:/usr/share/java/json-latest.jar kr.radiodio.app.S 2>&1 | grep -v Picked
