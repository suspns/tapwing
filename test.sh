#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
mkdir -p out/test
ort="${ORT_JAR:-out/onnxruntime-1.22.0.jar}"
if [ ! -f "$ort" ]; then
    curl -fL -o "$ort" https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime/1.22.0/onnxruntime-1.22.0.jar
fi
expected=41bb3b51b6a2e489cd39f538d5a1c74e4333845ab1ccad63e752b6f19ebeee45
if command -v sha256sum >/dev/null; then
    echo "$expected  $ort" | sha256sum -c -
else
    echo "$expected  $ort" | shasum -a 256 -c -
fi
java -m jdk.compiler/com.sun.tools.javac.Main -cp "$ort" -d out/test app/src/main/java/dev/tapwing/{Command,MatcherAI,HandsFree,MediaRules}.java tests/Checks.java tests/Shortcuts.java
java -cp "$ort:out/test" dev.tapwing.Checks
java -cp "$ort:out/test" dev.tapwing.Shortcuts
