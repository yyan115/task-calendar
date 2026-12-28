FROM node:26-alpine AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/tsconfig.json web/vite.config.ts web/index.html ./
COPY web/public ./public
COPY web/src ./src
RUN npm run build

FROM eclipse-temurin:21-jdk AS server
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY core ./core
COPY server ./server
RUN ./gradlew --no-daemon -PskipAndroid :server:installDist

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 app && mkdir /data && chown app /data
COPY --from=server /src/server/build/install/server /app
COPY --from=web /web/dist /app/web
ENV DATA_DIR=/data WEB_DIR=/app/web PORT=8080
# The number of the app user, so that the host can tell that it is not root.
USER 10001
VOLUME /data
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --start-interval=2s \
    CMD ["curl", "-fsS", "http://localhost:8080/api/health"]
ENTRYPOINT ["/app/bin/server"]
