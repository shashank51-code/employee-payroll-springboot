FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd -r payroll && useradd -r -g payroll payroll
COPY --from=build /app/target/payroll-1.0.0.jar /app/app.jar
USER payroll
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:InitialRAMPercentage=15 -XX:+UseSerialGC"
ENTRYPOINT ["java","-jar","/app/app.jar"]
