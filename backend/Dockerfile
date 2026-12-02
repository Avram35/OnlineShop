FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
# prvo samo pom.xml: zavisnosti se skidaju ponovo samo kad se pom promeni
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:25-jre
# ne radi kao root; folder za slike pripada tom korisniku (volume "uploads" preuzima ova prava)
RUN groupadd --system app && useradd --system --gid app --no-create-home app \
    && mkdir -p /app/uploads && chown app:app /app/uploads
WORKDIR /app
COPY --from=build /src/target/backend-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
