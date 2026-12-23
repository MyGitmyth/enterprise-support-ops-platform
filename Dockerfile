FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /code
ARG SERVICE
COPY pom.xml ./
COPY ops-core ops-core
COPY ops-security ops-security
COPY incident-api incident-api
COPY monitoring-api monitoring-api
RUN mvn -B -ntp -pl "${SERVICE}" -am package -DskipTests
FROM eclipse-temurin:21-jre
ARG SERVICE
WORKDIR /app
COPY --from=build /code/${SERVICE}/target/${SERVICE}-0.1.0.jar app.jar
USER 10001
ENTRYPOINT ["java","-jar","app.jar"]
