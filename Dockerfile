
# Stage 1: Build
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY settings.xml /root/.m2/settings.xml
COPY src ./src

RUN mvn clean package -DskipTests -B

# Stage 2: Run
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S swapkart && adduser -S swapkart -G swapkart

COPY --from=build /app/target/swapkart-*.jar app.jar

RUN mkdir -p /app/uploads && chown -R swapkart:swapkart /app

USER swapkart

EXPOSE 8080

ENV JAVA_OPTS="-Xms64m -Xmx384m"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
