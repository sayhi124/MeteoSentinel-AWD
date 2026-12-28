FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY Backend Backend
ARG MODULE
RUN mvn -B -pl Backend/${MODULE} -am package -DskipTests
RUN cp Backend/${MODULE}/target/${MODULE}-1.0.0-SNAPSHOT.jar /application.jar
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build --chown=app:app /application.jar app.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xms32m -Xmx160m -XX:MaxMetaspaceSize=144m -XX:ActiveProcessorCount=2"
ENTRYPOINT ["java","-jar","app.jar"]
