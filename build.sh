#!/bin/bash
# 用法: ANDROID_JAR=... ./build.sh  (需要 rustc+android 目标, javac, aapt, dx, zipalign, apksigner)
set -e
: ${RUSTC:=rustc} ${ANDROID_JAR:?}
rm -rf out; mkdir -p out/classes out/apk
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I $ANDROID_JAR 2>/dev/null || { mkdir -p out/gen; aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -I $ANDROID_JAR; }
javac -encoding utf-8 -nowarn -source 8 -target 8 -XDstringConcat=inline -XDlambdaToMethod -classpath $ANDROID_JAR -d out/classes $(find java out/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=out/apk/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -I $ANDROID_JAR -F out/u.apk out/apk
zipalign -f -p 4 out/u.apk out/a.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias k -keyalg RSA -validity 10000 -dname CN=alarm
apksigner sign --ks debug.keystore --ks-pass pass:android --out out/cloudnote.apk out/a.apk
