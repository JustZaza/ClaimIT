FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src src
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/insureflow-*.jar app.jar
RUN useradd -r app && mkdir storage && chown app storage
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
