FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /app
# Use Google Cloud's publicly documented Maven Central mirror for cloud builds.
RUN mkdir -p /root/.m2 && printf '%s\n' '<settings><mirrors><mirror><id>google-maven-central</id><name>Cloud Storage Maven Central mirror</name><url>https://maven-central.storage-download.googleapis.com/maven2/</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>' > /root/.m2/settings.xml
COPY pom.xml .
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
