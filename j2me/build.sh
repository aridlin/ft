#!/bin/sh
set -eu
cd "$(dirname "$0")"
tools=${FT_ME_TOOLS:-build/tools}
mkdir -p "$tools"
fetch() {
    dest="$tools/$1.jar"
    if [ ! -f "$dest" ]; then
        curl -fsSL "https://repo.maven.apache.org/maven2/$2/$1/$3/$1-$3.jar" -o "$dest"
    fi
    echo "$4  $dest" | sha256sum -c -
}
fetch cldcapi11 org/microemu 2.0.4 f86f41bfb4097e4bd9cdfeca528960f6977cbda0f5785342adef9909a6a3baef
fetch midpapi20 org/microemu 2.0.4 b7f6ed5e0344c7000643ecc114e6edff3587e8e77face546af0e12ffd6dbe826
fetch ecj org/eclipse/jdt 3.26.0 ac0ba5876eaf7ebb47749a0d1be179c51f194b9dd0b875d1c09e1b530f5a2db5
fetch proguard-base net/sf/proguard 6.2.2 7587a3a415d6aea1946f597f4babe710a245f085bac4dc5e7cda653acfc39b03
api="$tools/cldcapi11.jar:$tools/midpapi20.jar"
tmp=$(mktemp -d build/classes.XXXXXX)
trap 'rm -rf "$tmp"' EXIT
java -jar "$tools/ecj.jar" -source 1.3 -target 1.1 -bootclasspath "$api" \
    -d "$tmp/raw" src/dev/ft/*.java demo/*.java
java -jar "$tools/proguard-base.jar" -injars "$tmp/raw" -outjars "$tmp/classes/" \
    -libraryjars "$api" -microedition -dontoptimize -dontshrink -dontobfuscate -dontnote
jar cf build/ft-j2me.jar -C "$tmp/classes" dev
cat > "$tmp/meta" <<'META'
MIDlet-Name: FT Paperang
MIDlet-Version: 0.1.0
MIDlet-Vendor: FT
MIDlet-1: FT Paperang, /ft.png, demo.Review
MIDlet-Icon: /ft.png
MicroEdition-Configuration: CLDC-1.1
MicroEdition-Profile: MIDP-2.0
MIDlet-Permissions-Opt: javax.microedition.io.Connector.http

META
jar cfm build/FT-CP1.jar "$tmp/meta" -C "$tmp/classes" . -C demo ft.png
{
    sed '/^$/d' "$tmp/meta"
    echo "MIDlet-Jar-URL: FT-CP1.jar"
    echo "MIDlet-Jar-Size: $(wc -c < build/FT-CP1.jar)"
} > build/FT-CP1.jad
