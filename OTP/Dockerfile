# Multi-stage build: compile with Maven, run on a slim JRE as a non-root user.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml settings-central.xml ./
RUN mvn -B -ntp -q -s settings-central.xml dependency:go-offline
COPY src ./src
RUN mvn -B -ntp -q -s settings-central.xml -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 app
WORKDIR /app
COPY --from=build /src/target/otp-account-service-*.jar app.jar
RUN mkdir -p config data logs && chown -R app /app
USER app
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
