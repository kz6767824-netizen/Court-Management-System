# Used only for hosting (Render, Railway, Fly...). Not needed for local development.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
# Hosting services pass the port in PORT; the app reads SERVER_PORT.
CMD ["sh", "-c", "SERVER_PORT=${PORT:-8080} java -jar app.jar"]
