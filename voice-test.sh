#!/usr/bin/env bash
# Optional JVM speech replay, tested on Linux x86_64 with Java 21.
set -euo pipefail
cd "$(dirname "$0")"
bash ./restore-speech.sh
mkdir -p out/test
fetch() {
  path=$1
  file="out/${path##*/}"
  if [ ! -f "$file" ];then
      curl -fsSL -o "$file" "https://repo.maven.apache.org/maven2/$path"
  fi
  echo "$2  $file" | sha256sum -c -
}
fetch net/java/dev/jna/jna/5.13.0/jna-5.13.0.jar 66d4f819a062a51a1d5627bffc23fac55d1677f0e0a1feba144aabdd670a64bb
fetch org/json/json/20240303/json-20240303.jar 3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed
fetch com/alphacephei/vosk/0.3.45/vosk-0.3.45.jar 9e38e96e4448a41d889bb254b2f8424945554945c6e77e1cd97a3d8633fac2ba
unzip -qo app/src/main/assets/speech.zip -d out
cp="out/test:out/jna-5.13.0.jar:out/json-20240303.jar:out/vosk-0.3.45.jar"
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$cp" -d out/test app/src/main/java/dev/tapwing/{Command,HandsFree,WakeEngine}.java tests/VoiceCheck.java
java -cp "$cp" dev.tapwing.VoiceCheck
