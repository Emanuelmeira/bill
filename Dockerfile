FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -DskipDocker=true dependency:go-offline
COPY src ./src
RUN mvn -B -DskipDocker=true -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S bill && adduser -S bill -G bill
COPY --from=build --chown=bill:bill /build/target/bill-*.jar /app/app.jar
USER bill
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
