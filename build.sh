#!/bin/bash
# Builds and signs out/split-keyboard.apk. Needs a JDK and the Android SDK (ANDROID_SDK, default ../android_sdk).
set -e
cd "$(dirname "$0")"
SDK=${ANDROID_SDK:-../android_sdk}
BT=${BUILD_TOOLS:-$(ls -d $SDK/build-tools/* | tail -1)}
JAR=${ANDROID_JAR:-$(ls -d $SDK/platforms/*/android.jar | tail -1)}
rm -rf out; mkdir -p out/classes out/gen
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $JAR --manifest AndroidManifest.xml --java out/gen out/res.zip
javac -encoding UTF-8 --release 17 -Xlint:-options -cp $JAR -d out/classes $(find src out/gen -name '*.java')
java -cp $BT/lib/d8.jar com.android.tools.r8.D8 --release --min-api 30 --lib $JAR --output out $(find out/classes -name '*.class')
python -c "import zipfile; zipfile.ZipFile('out/base.apk','a',zipfile.ZIP_DEFLATED).write('out/classes.dex','classes.dex')"
$BT/zipalign -f 4 out/base.apk out/aligned.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass splitkeyboard -alias key -keyalg RSA -keysize 2048 -validity 20000 -dname "CN=Split Keyboard"
java -jar $BT/lib/apksigner.jar sign --ks key.jks --ks-pass pass:splitkeyboard --out out/split-keyboard.apk out/aligned.apk
java -jar $BT/lib/apksigner.jar verify out/split-keyboard.apk
ls -l out/split-keyboard.apk
