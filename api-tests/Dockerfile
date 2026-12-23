FROM maven:3.10.0-eclipse-temurin-21
WORKDIR /api-tests

# The libraries come before the tests, so changing a test does not download them again.
COPY pom.xml .
RUN mvn --batch-mode --quiet org.apache.maven.plugins:maven-dependency-plugin:3.8.1:go-offline

COPY src ./src

ENTRYPOINT ["mvn", "--batch-mode", "verify"]
