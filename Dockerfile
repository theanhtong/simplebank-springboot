# Build the jar
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -DskipTests package

# Run it on a small image without the JDK and the source code
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S -D -H app
COPY --from=build /app/target/simplebank-*.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
