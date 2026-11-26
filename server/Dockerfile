# 서버 이미지 (docker-compose.yml, M8-4): JDK에서 빌드 → JRE에서 실행
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
# 의존성 층을 먼저 만들어 두면 소스만 바뀔 때 다시 내려받지 않는다
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
# sh로 실행: git에 실행 권한 없이 들어간 gradlew도 macOS·Linux에서 돌게
RUN sh ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN sh ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre
# root가 아닌 사용자로 실행 (컨테이너가 뚫려도 권한을 덜 준다)
RUN groupadd --system novarium && useradd --system --gid novarium novarium
WORKDIR /app
COPY --from=build /src/build/libs/server-*.jar app.jar
USER novarium
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
