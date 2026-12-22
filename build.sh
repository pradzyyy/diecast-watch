set -e
J=/usr/lib/android-sdk/platforms/android-23/android.jar; rm -rf out; mkdir -p out/{gen,cls,stub,t}
aapt package -f --auto-add-overlay -m -J out/gen -M AndroidManifest.xml -S res -A assets -I $J -F out/a.apk
javac -nowarn --release 8 -encoding UTF-8 -cp $J -d out/stub stubs/android/webkit/*.java 2>&1 | grep -v -E "warning|Picked|^$" || true
javac -nowarn -source 8 -target 8 -bootclasspath $J -encoding UTF-8 -cp out/stub -d out/cls out/gen/in/diecast/watch/R.java src/in/diecast/watch/*.java 2>&1 | grep -vE "Picked|^warning|^Note|warnings?$" && { echo "BUILD FAILED"; exit 1; } || true
for f in src/in/diecast/watch/*.java; do test -f out/cls/in/diecast/watch/$(basename ${f%.java}).class || { echo "BUILD FAILED: $f"; exit 1; }; done; rm -f Garage.apk
javac -nowarn -encoding UTF-8 -cp /usr/share/java/com.android.json.jar -d out/t src/in/diecast/watch/Core.java src/in/diecast/watch/Turn.java test/T.java 2>&1|grep -v Picked||true
java -cp out/t:/usr/share/java/com.android.json.jar in.diecast.watch.T 2>&1|grep -v Picked
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/cls 2>&1|grep -v Picked||true
(cd out && aapt add a.apk classes.dex >/dev/null); zipalign -f 4 out/a.apk out/b.apk
[ -f key.jks ] || { echo "key.jks is missing"; exit 1; }
apksigner sign --ks key.jks --ks-pass file:key.pass --out Garage.apk out/b.apk 2>&1|grep -v Picked||true
apksigner verify --min-sdk-version 26 -v Garage.apk 2>&1|grep -E "Verif|v2|ERR"; aapt dump badging Garage.apk|head -4; ls -l Garage.apk
