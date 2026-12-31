#!/usr/bin/env bash
# Builds stand-in YouTube/Instagram/TikTok apps for the emulator. Never install these on a real phone.
set -euo pipefail
cd "$(dirname "$0")"
T="${ANDROID_TOOLS:-$HOME/android-tools}"; J="$(ls -d "$T"/jdk/*/bin | head -1)"; B="$T/bt/android-15"; AJ="$(cygpath -m "$T/plat/android-35/android.jar")"
export PATH="$J:$PATH"; F="$(cygpath -m "$HOME/instead-emulator/fake")"; mkdir -p "$F"
fake(){ P=$1 ID=$2; D=$F/$P; rm -rf $D; mkdir -p $D/{src,res/values,gen,cls,dex}
echo "<resources><item type=\"id\" name=\"$ID\"/></resources>" > $D/res/values/i.xml
cat > $D/M.xml <<X
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$P"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="34"/><application android:label="Fake $P">
<activity android:name="t.A" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><activity android:name="t.S" android:exported="true"/></application></manifest>
X
cat > $D/src/A.java <<X
package t; public class A extends android.app.Activity{ public void onCreate(android.os.Bundle b){super.onCreate(b);android.widget.LinearLayout l=new android.widget.LinearLayout(this);l.setOrientation(1);l.setPadding(0,300,0,0);android.widget.TextView v=new android.widget.TextView(this);v.setText("HOME FEED");v.setId($P.R.id.$ID);v.setMinHeight(300);l.addView(v);android.widget.Button n=new android.widget.Button(this);n.setText("open short");n.setOnClickListener(q->startActivity(new android.content.Intent(this,S.class)));l.addView(n);setContentView(l);} }
X
cat > $D/src/S.java <<X
package t; public class S extends android.app.Activity{ public void onCreate(android.os.Bundle b){super.onCreate(b);android.widget.TextView v=new android.widget.TextView(this);v.setText("SHORT VIDEO");v.setId($P.R.id.$ID);setContentView(v);} }
X
"$B/aapt2" compile --dir $D/res -o $D/r.zip; "$B/aapt2" link -o $D/a.apk -I "$AJ" --manifest $D/M.xml --java $D/gen $D/r.zip
javac -Xlint:-options -source 11 -target 11 -cp "$AJ" -d $D/cls $(find $D/src $D/gen -name '*.java') 2>&1 | grep -v warning || true
java -cp "$(cygpath -m "$B/lib/d8.jar")" com.android.tools.r8.D8 --min-api 26 --lib "$AJ" --output $D/dex $(find $D/cls -name '*.class')
jar uf $D/a.apk -C $D/dex classes.dex; "$B/zipalign" -f -p 4 $D/a.apk $D/b.apk
java -jar "$(cygpath -m "$B/lib/apksigner.jar")" sign --ks ../signing/key.jks --ks-pass file:../signing/pass.txt --out $F/$P.apk $D/b.apk; }
fake com.google.android.youtube reel_recycler; fake com.instagram.android clips_viewer_view_pager; fake com.zhiliaoapp.musically video
ls $F/*.apk
