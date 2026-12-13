FROM maven:3.9.12-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S acvs && adduser -S acvs -G acvs \
    && mkdir -p /app/keystore /var/log/acvs \
    && chown -R acvs:acvs /app /var/log/acvs
COPY --from=build /app/target/*.jar app.jar
USER acvs
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar", "--spring.profiles.active=prod"]
