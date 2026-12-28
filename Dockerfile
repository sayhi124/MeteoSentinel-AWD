FROM node:22-alpine AS frontend
WORKDIR /web
COPY Frontend/package*.json ./
RUN npm ci
COPY Frontend/ ./
RUN npm run build
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml ./
COPY Backend/ Backend/
COPY --from=frontend /Backend/api-gateway/src/main/resources/static/ Backend/api-gateway/src/main/resources/static/
RUN mvn -B -ntp package -DskipTests
FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
RUN mkdir -p /var/lib/activity/outbox && chown app:app /var/lib/activity/outbox
ARG MODULE
COPY --from=build /src/Backend/${MODULE}/target/${MODULE}-1.0.0-SNAPSHOT.jar app.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xms32m -Xmx160m -XX:MaxMetaspaceSize=144m -XX:ActiveProcessorCount=2"
ENTRYPOINT ["java","-jar","app.jar"]
