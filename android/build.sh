#!/bin/bash
# 빌드 도구: apt install aapt dalvik-exchange apksigner zipalign libandroid-23-java libandroid-json-org-java
set -e
cd "$(dirname "$0")"; V=1.17; C=30; rm -rf out; mkdir -p out/cls out/t
J=/usr/lib/android-sdk/platforms/android-23/android.jar; S=src/kr/radiodio/app
printf 'package kr.radiodio.app;\n\nfinal class BuildInfo { static final String NAME = "%s"; }\n' $V > $S/BuildInfo.java
javac -encoding UTF-8 -Xlint:-options -nowarn -cp /usr/share/java/json-latest.jar -d out/t $S/{Song,Facts,Names,Tempo,Show,Plan,Lines,Mood,Merge,Left,Spot,Quiet,Skin,Now,Space}.java test/T.java
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp out/t:/usr/share/java/json-latest.jar kr.radiodio.app.T "$@"
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J --min-sdk-version 33 --target-sdk-version 34 --version-code $C --version-name $V -J src -F out/a.apk
javac -encoding UTF-8 -source 8 -target 8 -nowarn -Xlint:-options -bootclasspath $J -d out/cls $(find src -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/cls
python3 pack.py out/a.apk out/classes.dex out/b.apk
zipalign -f -p 4 out/b.apk out/c.apk
[ -f key.jks ] || { echo "key.jks가 없음. 작가에게 받아 여기에 둘 것(새로 만들면 덮어 설치가 안 됨)"; exit 1; }
apksigner sign --ks key.jks --ks-pass pass:radiodio-test --min-sdk-version 33 --v2-signing-enabled true --v3-signing-enabled true --out out/RADIODIO.apk out/c.apk
apksigner verify --min-sdk-version 33 -v out/RADIODIO.apk | head -4
