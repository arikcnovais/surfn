#!/usr/bin/env bash
# Build the Java port into a self-contained java/surfn.jar.
# JLayer is bundled so `java -jar surfn.jar` can decode MP3 music and SFX.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p out
LIBS=$(find lib -name '*.jar' 2>/dev/null | tr '\n' ':')
CP="${LIBS}src"
rm -rf out/classes
mkdir -p out/classes
find src -name '*.java' > out/sources.txt
javac -encoding UTF-8 -d out/classes -cp "$CP" @out/sources.txt
cp -r data out/classes/ 2>/dev/null || true
cp ../assets/favicon.png out/classes/icon.png
rm -rf out/libx && mkdir -p out/libx
for j in lib/*.jar; do (cd out/libx && unzip -oq "../../$j"); done
cp -r out/libx/. out/classes/
rm -rf out/libx
jar --create --file surfn.jar --main-class surfn.Launcher -C out/classes .
echo "built java/surfn.jar (launcher + bundled audio decoder)"
