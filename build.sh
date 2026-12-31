#!/usr/bin/env bash
# Offline APK build with distro tools (no Gradle, no Google Maven).
# Needs: aapt2, dalvik-exchange (dx), zipalign, apksigner, an android.jar, a JDK and kotlinc.
set -euo pipefail
cd "$(dirname "$0")"
ANDROID_JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
KOTLIN_HOME=${KOTLIN_HOME:-/tmp/kt/kotlinc}
KEYSTORE=${KEYSTORE:-debug.keystore}
VERSION_NAME=${VERSION_NAME:-0.2.0} VERSION_CODE=${VERSION_CODE:-2}
O=build/local; rm -rf $O; mkdir -p $O/classes $O/dex dist
aapt2 compile --dir app/src/main/res -o $O/res.zip
sed 's|<manifest |<manifest package="com.marwin.littlecatkeyboard" |' app/src/main/AndroidManifest.xml > $O/AndroidManifest.xml
aapt2 link -o $O/base.apk -I "$ANDROID_JAR" --manifest $O/AndroidManifest.xml -A app/src/main/assets \
  --min-sdk-version 26 --target-sdk-version 34 --version-code $VERSION_CODE --version-name $VERSION_NAME $O/res.zip
"$KOTLIN_HOME/bin/kotlinc" app/src/main/java -cp "$ANDROID_JAR" -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class \
  -Xstring-concat=inline -no-jdk -no-reflect -d $O/classes
(cd $O/classes && unzip -qo "$KOTLIN_HOME/lib/kotlin-stdlib.jar" 'kotlin/*' && rm -rf META-INF)
dalvik-exchange --dex --min-sdk-version=26 --output=$O/dex/classes.dex $O/classes
(cd $O/dex && zip -q ../base.apk classes.dex)
zipalign -f -p 4 $O/base.apk $O/aligned.apk
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias androiddebugkey \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --out dist/LittleCatKeyboard-$VERSION_NAME-debug.apk $O/aligned.apk
rm -f dist/*.idsig
echo "Built dist/LittleCatKeyboard-$VERSION_NAME-debug.apk"
