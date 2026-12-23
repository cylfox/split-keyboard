#!/bin/bash
# Touch and shift logic on the PC, no device needed.
set -e
cd "$(dirname "$0")/.."
JAR=${ANDROID_JAR:-$(ls -d ${ANDROID_SDK:-../android_sdk}/platforms/*/android.jar | tail -1)}
rm -rf out/test; mkdir -p out/test
javac -encoding UTF-8 --release 17 -Xlint:-options -cp $JAR -d out/test src/dev/splitkeyboard/{Keys,Emoji}.java test/KeysTest.java
java -cp out/test dev.splitkeyboard.KeysTest
