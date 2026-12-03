# WAS(Spring Boot) 이미지
#
# 멀티 스테이지 빌드: "빌드용 컨테이너"에서 jar 를 만들고, "실행용 컨테이너"에는 jar 만 복사한다.
#   - 빌드 단계: JDK + Gradle 이 필요 (무겁다)
#   - 실행 단계: JRE 만 있으면 된다 (가볍고, 소스 코드나 빌드 도구가 서버에 남지 않는다)
#
# 빌드:  docker build -t latency-checker-was ./backend

# ---------- 1) 빌드 단계 ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Gradle 설정 파일을 먼저 복사하고 의존성만 내려받는다.
# Docker 는 줄(레이어)마다 결과를 캐시하므로, 소스만 바뀌었을 때는 이 단계를 건너뛰어 빌드가 빨라진다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon > /dev/null

# 소스를 복사하고 실행 가능한 jar 를 만든다.
# 테스트는 로컬/CI 에서 돌리므로 이미지 빌드에서는 생략한다 (-x test).
COPY src src
RUN ./gradlew bootJar -x test --no-daemon \
    && cp build/libs/*-SNAPSHOT.jar app.jar

# ---------- 2) 실행 단계 ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# root 가 아닌 전용 계정으로 실행한다 (컨테이너가 뚫려도 피해를 줄이기 위함)
RUN groupadd --system app && useradd --system --gid app app
USER app

COPY --from=build /workspace/app.jar app.jar

# 컨테이너에 주어진 메모리의 75% 까지 힙으로 쓴다. 필요하면 JAVA_OPTS 환경변수로 덮어쓴다.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"

EXPOSE 8080
# sh -c 를 거쳐야 $JAVA_OPTS 가 풀린다. exec 를 붙여 java 가 1번 프로세스가 되게 한다
# (docker stop 신호를 java 가 직접 받아 정상 종료할 수 있도록).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
