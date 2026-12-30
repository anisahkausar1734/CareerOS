# Same-origin closed synthetic pilot. Never pass database or API secrets as build args.
FROM node:22-bookworm-slim AS frontend-build
WORKDIR /src
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --ignore-scripts
COPY frontend/index.html frontend/vite.config.js ./
COPY frontend/src ./src
COPY frontend/public ./public
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend-build
WORKDIR /build
COPY backend/pom.xml ./
COPY backend/src/main/java ./src/main/java
COPY backend/src/main/resources/application.yml backend/src/main/resources/application-hosted-pilot.yml backend/src/main/resources/github-analysis.yml backend/src/main/resources/technology-registry.json backend/src/main/resources/interview-practice-bank.json ./src/main/resources/
COPY --from=frontend-build /src/dist ./src/main/resources/static
RUN mvn --batch-mode -DskipTests package && cp target/careeros-backend-*.jar /build/careeros.jar \
    && jar tf /build/careeros.jar | grep -Fx "BOOT-INF/classes/interview-practice-bank.json"

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app --home-dir /app --no-create-home app
COPY --from=backend-build --chown=app:app /build/careeros.jar /app/careeros.jar
USER app
EXPOSE 10000
# Keep profile explicitly opt-in in host config. Conservative memory cap; validate 512MB separately.
ENTRYPOINT ["java","-Xms64m","-Xmx224m","-XX:MaxMetaspaceSize=128m","-XX:MaxDirectMemorySize=32m","-XX:ActiveProcessorCount=1","-jar","/app/careeros.jar"]
