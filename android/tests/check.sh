#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out="$PWD/build/host"
mkdir -p "$out"
c++ -std=c++17 -fPIC -shared -D__ANDROID__ -I.. -I"$JAVA_HOME/include" \
    -I"$JAVA_HOME/include/linux" demo/src/main/demo.cpp -o "$out/libftapp.so"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$out" tests/FtActivity.java
"$JAVA_HOME/bin/java" -Xcheck:jni -Djava.library.path="$out" -cp "$out" dev.ft.FtActivity
