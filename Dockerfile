FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /project
COPY pom.xml .
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir -p /app/data && chown -R 10001:10001 /app
COPY --from=build /project/target/imssdarm-backend-1.0.0.jar /app/backend.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/backend.jar"]
