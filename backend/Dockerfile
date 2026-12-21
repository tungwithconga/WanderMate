# ---- Build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests \
 && java -Djarmode=layertools -jar target/wandermate.jar extract --destination target/layers

# ---- Run: JRE Alpine, user thường, layer tách riêng để build lại nhanh ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/target/layers/dependencies/ ./
COPY --from=build /app/target/layers/spring-boot-loader/ ./
COPY --from=build /app/target/layers/snapshot-dependencies/ ./
COPY --from=build /app/target/layers/application/ ./
USER app
EXPOSE 8080
# Cho gói Free 512 MB RAM (giải thích từng cờ trong README):
#  -Xmx300m           heap tối đa 300 MB, chừa phần còn lại cho metaspace, thread, buffer
#  -Xss512k           stack mỗi thread nhỏ hơn mặc định (1 MB)
#  -XX:MaxMetaspaceSize=128m   chặn metaspace phình
#  -XX:+UseSerialGC   GC đơn luồng, ít tốn RAM nhất, hợp máy 0,1 CPU
#  -XX:TieredStopAtLevel=1     chỉ dùng trình biên dịch C1: khởi động nhanh hơn
#  -XX:+ExitOnOutOfMemoryError tắt hẳn khi hết bộ nhớ để Render khởi động lại sạch
ENV JAVA_OPTS="-Xmx300m -Xss512k -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
