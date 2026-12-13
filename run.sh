#!/usr/bin/env sh
# ==== SmartParking - bien dich va chay tren Linux/macOS (can JDK 21+) ====
set -e
cd "$(dirname "$0")"
rm -rf out
echo "[1/2] Dang bien dich ma nguon Java..."
javac --release 21 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/com/smartparking/App.java
echo "[2/2] Dang khoi dong may chu..."
exec java --enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -cp "out:lib/*" com.smartparking.App
