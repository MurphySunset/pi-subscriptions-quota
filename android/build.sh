set -eu
S=$HOME/AppData/Local/Android/Sdk
B=$S/build-tools/37.0.0
A=$S/platforms/android-37.0/android.jar
mkdir -p out/classes
$B/aapt2 compile --dir res -o out/res.zip
$B/aapt2 link -I "$A" --manifest AndroidManifest.xml --java out -o out/base.apk out/res.zip
java -jar ecj.jar -nowarn -1.8 -proc:none -bootclasspath "$(cygpath -w "$A");$(cygpath -w "${A%/*}/core-for-system-modules.jar")" -d out/classes *.java out/info/mourey/quotas/R.java
java -cp "$B/lib/d8.jar" com.android.tools.r8.D8 --min-api 30 --lib "$A" --output out out/classes/info/mourey/quotas/*.class
uv run --no-project python -c 'import zipfile;zipfile.ZipFile("out/base.apk","a").write("out/classes.dex","classes.dex")'
$B/zipalign -f 4 out/base.apk out/aligned.apk
K=$HOME/.android/quotas.p12
export PASS=$(cat ~/.android/quotas.pass)
java -jar "$B/lib/apksigner.jar" sign --ks "$K" --ks-pass env:PASS --out Quotas.apk out/aligned.apk
java -jar "$B/lib/apksigner.jar" verify Quotas.apk
