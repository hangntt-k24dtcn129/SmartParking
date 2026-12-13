@echo off
REM ==== SmartParking - bien dich va chay tren Windows (can JDK 21+) ====
chcp 65001 >nul
cd /d "%~dp0"
if exist out rmdir /s /q out
REM Thieu driver SQLite (vd tai ma nguon tu GitHub) => tu tai tu Maven Central
if not exist "lib\sqlite-jdbc-3.49.1.0.jar" (
  echo [0/2] Dang tai thu vien sqlite-jdbc 3.49.1.0 tu Maven Central...
  if not exist lib mkdir lib
  curl -fL -o "lib\sqlite-jdbc-3.49.1.0.jar" https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar
  if errorlevel 1 (
    echo Khong tai duoc. Tai thu cong file tren va dat vao thu muc lib\
    pause
    exit /b 1
  )
)
echo [1/2] Dang bien dich ma nguon Java...
javac --release 21 -encoding UTF-8 -cp "lib\*" -sourcepath src\main\java -d out src\main\java\com\smartparking\App.java
if errorlevel 1 (
  echo Bien dich that bai. Kiem tra JDK 21+ da cai dat chua: java -version
  pause
  exit /b 1
)
echo [2/2] Dang khoi dong may chu...
java --enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "out;lib\*" com.smartparking.App
pause
