#!/usr/bin/env sh
# ==== SmartParking - bien dich va chay tren Linux/macOS (can JDK 21+) ====
set -e
cd "$(dirname "$0")"
rm -rf out
# Thieu driver SQLite (vd tai ma nguon tu GitHub) => tu tai tu Maven Central
JAR=lib/sqlite-jdbc-3.49.1.0.jar
if [ ! -f "$JAR" ]; then
  echo "[0/2] Dang tai thu vien sqlite-jdbc 3.49.1.0 tu Maven Central..."
  mkdir -p lib
  URL=https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar
  if command -v curl >/dev/null 2>&1; then curl -fL -o "$JAR" "$URL"; else wget -O "$JAR" "$URL"; fi
fi
echo "[1/2] Dang bien dich ma nguon Java..."
javac --release 21 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/com/smartparking/App.java
echo "[2/2] Dang khoi dong may chu..."
exec java --enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -cp "out:lib/*" com.smartparking.App
