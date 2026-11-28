FROM maven:3.9.11-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B package -DskipTests
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 campus
COPY --from=build /app/target/orbita-integracion-1.0.0.jar app.jar
USER campus
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
