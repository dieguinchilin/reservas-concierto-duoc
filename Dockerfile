
FROM eclipse-temurin:21-jre

WORKDIR /app

COPY target/ms-administracion-archivos-1.0.0.jar /app/app.jar

RUN mkdir -p /app/efs

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]