FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml backend/pom.xml
COPY frontend frontend
COPY backend/src backend/src
RUN mvn -B -f backend/pom.xml -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN mkdir -p /app/data && chown -R 10001:10001 /app
COPY --from=build /src/backend/target/labflow-1.0.0.jar /app/labflow.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/labflow.jar"]
