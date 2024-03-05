FROM openjdk:21
ENV PROFILE $PROFILE
COPY /target/*.jar /app/
RUN chmod +x /app/teryt-1.0.0.jar
USER 1000
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-Dspring.profiles.active=${PROFILE}", "-jar", "/app/teryt-1.0.0.jar"]
STOPSIGNAL SIGTERM
