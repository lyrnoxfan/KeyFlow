#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-arm64}
export PATH="$JAVA_HOME/bin:$PATH"
K=${KOTLIN_HOME:-../lspd_work/kotlin/kotlinc}
SDK=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-36/android.jar}
R8=${R8_JAR:-../lspd_work/r8.jar}
AAPT=${AAPT2:-/opt/aapt2-new/aapt2-run}
mkdir -p build
lib="$K/lib/kotlin-stdlib.jar"
bash "$K/bin/kotlinc" -jvm-target 17 -cp "$SDK:libs/api.jar:libs/service.jar:libs/interface.jar" src/*.kt -d build/code.jar
java -Xmx1g -cp "$R8" com.android.tools.r8.D8 --min-api 33 --lib "$SDK" --classpath libs/api.jar --output build build/code.jar libs/interface.jar libs/service.jar "$lib"
"$AAPT" compile --dir res -o build/res.zip
"$AAPT" link -I "$SDK" -A assets --manifest AndroidManifest.xml -o build/base.apk build/res.zip
zip -q build/base.apk META-INF/xposed/*
(cd build && zip -q base.apk classes.dex)
zipalign -f 4 build/base.apk build/aligned.apk
if [ ! -e signing.p12 ]; then
  umask 077
  openssl rand -hex 24 > signing.pass
  keytool -genkeypair -keystore signing.p12 -storepass:file signing.pass -alias keyflow -keyalg RSA -keysize 3072 -validity 9000 -dname CN=KeyFlow
fi
apksigner sign --ks signing.p12 --ks-pass file:signing.pass --out build/KeyFlow.apk build/aligned.apk
apksigner verify --verbose build/KeyFlow.apk
