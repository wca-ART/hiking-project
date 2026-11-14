# 后端镜像：多阶段构建（构建期用 maven:3.9-eclipse-temurin-17，运行期只带 JRE）
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build

# 先只拷 pom，利用 Docker 层缓存，改代码不必重下依赖
COPY pom.xml ./
COPY common/pom.xml common/
COPY account-filing-warning/pom.xml account-filing-warning/
COPY route-track/pom.xml route-track/
COPY anomaly/pom.xml anomaly/
COPY boot/pom.xml boot/
RUN mvn -B -q -DskipTests dependency:go-offline

COPY . .
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseG1GC"

RUN groupadd -r hiking && useradd -r -g hiking hiking && mkdir -p /app/logs && chown -R hiking:hiking /app
COPY --from=builder /build/boot/target/hiking-backend.jar /app/app.jar
USER hiking

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]