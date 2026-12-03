#!/data/data/com.termux/files/usr/bin/bash
set -e

mkdir -p res/values src/com/chess/overlay build/gen build/obj

ANDROID_JAR="${ANDROID_JAR:-$HOME/android-sdk/android.jar}"
AAPT2="${AAPT2:-$(command -v aapt2 || true)}"
JAVAC="${JAVAC:-$(command -v javac || true)}"
DX="${DX:-$(command -v dx || true)}"
JARSIGNER="${JARSIGNER:-$(command -v jarsigner || true)}"
KEYTOOL="${KEYTOOL:-$(command -v keytool || true)}"

if [ ! -f "$ANDROID_JAR" ]; then
  echo "Ошибка: не найден android.jar по пути: $ANDROID_JAR"
  echo "Положи его в ~/android-sdk/android.jar или запусти:"
  echo "  ANDROID_JAR=/путь/к/android.jar ./build.sh"
  exit 1
fi

for tool in "$AAPT2" "$JAVAC" "$DX" "$JARSIGNER" "$KEYTOOL"; do
  if [ -z "$tool" ]; then
    echo "Ошибка: не найден один из инструментов (aapt2 / javac / dx / jarsigner / keytool)."
    exit 1
  fi
done

KT_COUNT=$(find src -name "*.kt" 2>/dev/null | wc -l | tr -d ' ')
JAVA_COUNT=$(find src -name "*.java" 2>/dev/null | wc -l | tr -d ' ')

if [ "$KT_COUNT" -gt 0 ] && [ "$JAVA_COUNT" -eq 0 ]; then
  echo "Ошибка: в src/ найдены .kt файлы ($KT_COUNT), но нет kotlinc."
  echo "Переведи исходники в .java (src/com/chess/overlay/*.java) и запусти снова."
  exit 1
fi

rm -rf build/gen/* build/obj/* build/res.zip build/classes.dex build/unsigned.apk chess-overlay.apk

echo "[1/5] Компиляция ресурсов через aapt2..."
"$AAPT2" compile --dir res -o build/res.zip

echo "[2/5] Линковка ресурсов и генерация R.java..."
"$AAPT2" link \
  -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java build/gen \
  build/res.zip

echo "[3/5] Компиляция Java-исходников через javac..."
JAVA_SOURCES=$(find src build/gen -name "*.java")
if [ -z "$JAVA_SOURCES" ]; then
  echo "Ошибка: не найдено ни одного .java файла для компиляции."
  exit 1
fi

"$JAVAC" \
  -source 1.8 \
  -target 1.8 \
  -encoding UTF-8 \
  -cp "$ANDROID_JAR" \
  -d build/obj \
  $JAVA_SOURCES

echo "[4/5] Сборка classes.dex через dx и упаковка в APK..."
"$DX" --dex --output=build/classes.dex build/obj
(cd build && zip -q -u unsigned.apk classes.dex)

if [ ! -f build/debug.keystore ]; then
  echo "Создание debug keystore..."
  "$KEYTOOL" -genkeypair -v \
    -keystore build/debug.keystore \
    -alias androiddebugkey \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -storepass android \
    -keypass android \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

echo "[5/5] Подпись APK через jarsigner..."
cp build/unsigned.apk chess-overlay.apk
"$JARSIGNER" \
  -verbose \
  -sigalg SHA256withRSA \
  -digestalg SHA-256 \
  -keystore build/debug.keystore \
  -storepass android \
  -keypass android \
  chess-overlay.apk \
  androiddebugkey

echo "Готово: $(pwd)/chess-overlay.apk"
