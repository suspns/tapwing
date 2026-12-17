#!/usr/bin/env bash
# Linux SDK build without Gradle. All generated output including the test key stays in out/.
set -euo pipefail
cd "$(dirname "$0")"
bash ./restore-speech.sh
sdk="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
tools="${BUILD_TOOLS:-$sdk/build-tools/35.0.0}"
api="$sdk/platforms/android-35/android.jar"
src=app/src/main
mkdir -p out/{gen,classes,dex}
aar=out/ort.aar
if [[ ! -e "$aar" ]]; then
    curl -fsSL -o "$aar" https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.22.0/onnxruntime-android-1.22.0.aar
fi
echo "04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2  $aar" | sha256sum -c -
test -f out/vosk.aar || curl -fsSL -o out/vosk.aar https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.47/vosk-android-0.3.47.aar
test -f out/jna.aar || curl -fsSL -o out/jna.aar https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.13.0/jna-5.13.0.aar
echo "e3b82bb877753569f5e5f007807e4bc6165c34ba04e772d1df93552af0d27ffa  out/vosk.aar" | sha256sum -c -
echo "3a03daf5a7212201c3a9b44f734dfc9babb3addcb5cbfa639f9f535e887925c0  out/jna.aar" | sha256sum -c -
(cd out
 unzip -qo ort.aar classes.jar 'jni/*'
 for library in vosk jna; do
    unzip -p "$library.aar" classes.jar > "$library.jar"
    unzip -qo "$library.aar" 'jni/*'
 done
 mkdir -p lib
 cp -r jni/{arm64-v8a,armeabi-v7a,x86,x86_64} lib/
)
sed 's/<manifest /<manifest package="dev.tapwing" /' "$src/AndroidManifest.xml" > out/AndroidManifest.xml
"$tools/aapt2" compile --dir "$src/res" -o out/res.zip
"$tools/aapt2" link -o out/base.apk -I "$api" --manifest out/AndroidManifest.xml --java out/gen \
    --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 0.3.0 -A "$src/assets" out/res.zip
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -bootclasspath "$api" \
    -cp "out/classes.jar:out/vosk.jar:out/jna.jar:$tools/core-lambda-stubs.jar" -d out/classes $(find "$src/java" out/gen -name '*.java')
"$tools/d8" --min-api 26 --lib "$api" --output out/dex out/classes.jar out/vosk.jar out/jna.jar $(find out/classes -name '*.class')
(cd out; zip -qj base.apk dex/*.dex; zip -qr base.apk lib)
"$tools/zipalign" -f -P 16 4 out/base.apk out/aligned.apk
if [[ ! -e out/test.jks ]]; then
    keytool -genkeypair -alias dev -keyalg RSA -keysize 3072 -validity 3650 -keystore out/test.jks \
        -storepass android -keypass android -dname "CN=Tapwing local test"
fi
"$tools/apksigner" sign --ks out/test.jks --ks-pass pass:android --out out/Tapwing.apk out/aligned.apk
"$tools/apksigner" verify --verbose out/Tapwing.apk
