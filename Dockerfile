# ===== Giai đoạn 1: biên dịch =====
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY lib lib
COPY src src
RUN javac --release 21 -encoding UTF-8 -cp "lib/*" -sourcepath src/main/java -d out src/main/java/com/smartparking/App.java

# ===== Giai đoạn 2: chạy (image nhỏ, chỉ có JRE) =====
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out out
COPY lib lib
COPY db db
COPY web web
ENV PORT=8080
EXPOSE 8080
# Giới hạn RAM cho gói cloud miễn phí (512MB) -> không bị kill do thiếu bộ nhớ
CMD ["sh", "-c", "java -XX:MaxRAMPercentage=70 --enable-native-access=ALL-UNNAMED -Dfile.encoding=UTF-8 -cp 'out:lib/*' com.smartparking.App"]
