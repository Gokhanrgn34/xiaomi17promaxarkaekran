#!/bin/sh
# Çekirdeği derler, sınar ve önizleme resimlerini üretir. Gradle'ın içindeki Kotlin derleyicisini kullanır.
set -e
cd "$(dirname "$0")/.."
LIB="${GRADLE_LIB:-/opt/gradle/lib}"
CP=$(ls "$LIB"/kotlin-compiler-embeddable-*.jar "$LIB"/kotlin-stdlib-*.jar "$LIB"/kotlin-script-runtime-*.jar "$LIB"/kotlin-reflect-*.jar "$LIB"/trove4j-*.jar "$LIB"/annotations-*.jar "$LIB"/kotlinx-coroutines-core-jvm-*.jar | tr '\n' ':')
OUT="${1:-build/preview}"
mkdir -p "$OUT/classes"
java -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath "$CP" -d "$OUT/classes" app/src/main/java/com/gokhan/arkaekran/core/*.kt tools/Preview.kt
java -Djava.awt.headless=true -cp "$OUT/classes:$CP" PreviewKt "$OUT"
