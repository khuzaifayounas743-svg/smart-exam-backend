FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline -DskipTests || true
COPY src ./src
RUN mvn -q clean package -DskipTests

FROM eclipse-temurin:17-jre
ENV TZ=Asia/Karachi
WORKDIR /app
RUN groupadd -r app && useradd -r -g app app && mkdir -p /app/uploads/materials && chown -R app:app /app
COPY --from=build /build/target/*.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
