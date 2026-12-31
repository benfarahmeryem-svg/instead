#!/usr/bin/env bash
# Builds Instead.apk. Expects a JDK 17, platform 35 and build-tools 35 unpacked in ~/android-tools (jdk, plat, bt).
set -euo pipefail
cd "$(dirname "$0")"
T="${ANDROID_TOOLS:-$HOME/android-tools}"
J="$(ls -d "$T"/jdk/*/bin | head -1)"; B="$T/bt/android-15"; AJ="$T/plat/android-35/android.jar"
export PATH="$J:$PATH"
w(){ cygpath -m "$1"; }
node make-page.mjs
rm -rf build; mkdir -p build/gen build/cls build/dex
java -version 2>&1 | head -1
javac -encoding UTF-8 -d build/t src/app/instead/focus/Rule.java src/app/instead/focus/Puzzle.java test/RuleTest.java && java -cp build/t app.instead.focus.RuleTest
"$B/aapt2" compile --dir res -o build/res.zip
"$B/aapt2" link -o build/a.apk -I "$(w "$AJ")" --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip
javac -encoding UTF-8 -Xlint:-options -source 11 -target 11 -cp "$(w "$AJ")" -d build/cls $(find src build/gen -name '*.java')
java -cp "$(w "$B/lib/d8.jar")" com.android.tools.r8.D8 --release --min-api 26 --lib "$(w "$AJ")" --output build/dex $(find build/cls -name '*.class')
jar uf build/a.apk -C build/dex classes.dex
"$B/zipalign" -f -p 4 build/a.apk build/b.apk
# The signing key must stay the same for updates to install over the old version.
if [ ! -f signing/key.jks ]; then mkdir -p signing; node -e 'process.stdout.write(require("crypto").randomBytes(18).toString("hex"))' > signing/pass.txt
  keytool -genkeypair -keystore signing/key.jks -storepass:file signing/pass.txt -alias k -keyalg RSA -keysize 3072 -validity 10000 -dname CN=Instead 2>/dev/null; fi
java -jar "$(w "$B/lib/apksigner.jar")" sign --ks signing/key.jks --ks-pass file:signing/pass.txt --out ../Instead.apk build/b.apk
rm -f ../Instead.apk.idsig
java -jar "$(w "$B/lib/apksigner.jar")" verify ../Instead.apk && ls -l ../Instead.apk
