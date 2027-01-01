#!/usr/bin/env bash
# Builds Instead.apk and Instead-Lite.apk. Expects a JDK 17, platform 35 and build-tools 35 unpacked in ~/android-tools (jdk, plat, bt).
set -euo pipefail
cd "$(dirname "$0")"
T="${ANDROID_TOOLS:-$HOME/android-tools}"
J="$(ls -d "$T"/jdk/*/bin | head -1)"; B="$T/bt/android-15"; AJ="$T/plat/android-35/android.jar"
export PATH="$J:$PATH"
w(){ cygpath -m "$1"; }
node make-page.mjs
rm -rf build; mkdir -p build
java -version 2>&1 | head -1
javac -encoding UTF-8 -d build/t src/app/instead/focus/Rule.java src/app/instead/focus/Puzzle.java test/RuleTest.java && java -cp build/t app.instead.focus.RuleTest
# The signing key must stay the same for updates to install over the old version.
if [ ! -f signing/key.jks ]; then mkdir -p signing; node -e 'process.stdout.write(require("crypto").randomBytes(18).toString("hex"))' > signing/pass.txt
  keytool -genkeypair -keystore signing/key.jks -storepass:file signing/pass.txt -alias k -keyalg RSA -keysize 3072 -validity 10000 -dname CN=Instead 2>/dev/null; fi

# full: closes Shorts and Reels, needs Accessibility. lite: time limits only, without Accessibility.
build(){ V=$1 OUT=$2 D=build/$1; mkdir -p $D/gen $D/cls $D/dex
"$B/aapt2" compile --dir res -o $D/res.zip; X=$D/res.zip
if [ -d $V/res ]; then "$B/aapt2" compile --dir $V/res -o $D/res2.zip; X="$X $D/res2.zip"; fi
"$B/aapt2" link -o $D/a.apk -I "$(w "$AJ")" --manifest $V/AndroidManifest.xml -A assets --java $D/gen $X
javac -encoding UTF-8 -Xlint:-options -nowarn -source 11 -target 11 -cp "$(w "$AJ")" -d $D/cls $(find src $V/src $D/gen -name '*.java')
java -cp "$(w "$B/lib/d8.jar")" com.android.tools.r8.D8 --release --min-api 26 --lib "$(w "$AJ")" --output $D/dex $(find $D/cls -name '*.class')
jar uf $D/a.apk -C $D/dex classes.dex
"$B/zipalign" -f -p 4 $D/a.apk $D/b.apk
java -jar "$(w "$B/lib/apksigner.jar")" sign --ks signing/key.jks --ks-pass file:signing/pass.txt --out ../$OUT $D/b.apk; rm -f ../$OUT.idsig
java -jar "$(w "$B/lib/apksigner.jar")" verify ../$OUT; ls -l ../$OUT; }
build full Instead.apk
build lite Instead-Lite.apk
