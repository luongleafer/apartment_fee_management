FROM maven:3.9.4-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
RUN mvn clean install -DskipTests

FROM eclipse-temurin:17-jre
ENV TZ=Asia/Ho_Chi_Minh
RUN groupadd --system app && useradd --system --gid app app
WORKDIR /app
COPY --from=build --chown=app:app /app/target/*.jar app.jar
USER app
ENTRYPOINT ["java", "-jar", "app.jar"]
