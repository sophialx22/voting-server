FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY build/libs/ktor-sample-all.jar app.jar
COPY application.conf application.conf
COPY serviceAccountKey.json serviceAccountKey.json

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar", "-config=application.conf"]