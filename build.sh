set -e
cd "$(dirname "$0")"; rm -rf obj out; mkdir -p obj out test
J=/usr/lib/android-sdk/platforms/android-23/android.jar
javac -nowarn -source 8 -target 8 -bootclasspath $J -d obj src/local/treadftms/*.java 2>&1 | grep -v "Picked up" || true
javac -d test src/local/treadftms/Log2.java test/T.java 2>&1 | grep -v "Picked up" || true
java -cp test local.treadftms.T 2>&1 | grep -v "Picked up"
dalvik-exchange --dex --output=out/classes.dex obj 2>&1 | grep -v "Picked up" || true
aapt package -f -M AndroidManifest.xml -I $J -F out/u.apk
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f 4 out/u.apk out/a.apk
[ -f key.jks ] || keytool -genkeypair -keystore key.jks -storepass treadftms -keypass treadftms -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=treadftms >/dev/null 2>&1
apksigner sign --ks key.jks --ks-pass pass:treadftms --out out/TreadmillFTMS.apk out/a.apk 2>&1 | grep -v "Picked up" || true
apksigner verify -v out/TreadmillFTMS.apk 2>&1 | grep -E "Verifies|v1|v2"
aapt dump badging out/TreadmillFTMS.apk | head -3; ls -l out/TreadmillFTMS.apk
