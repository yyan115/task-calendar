FROM node:26-alpine@sha256:5f34ae846dc28d3666d2929d94301a3cf79ca946c36f467525ee869dfb171e33 AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/tsconfig.json web/vite.config.ts web/index.html ./
COPY web/public ./public
COPY web/src ./src
RUN npm run build

FROM eclipse-temurin:21-jdk@sha256:a23dfdaf46f0fed2a5332565fe504fc02cfe0149ca68f6a58722ab96020cf68d AS server
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY core/build.gradle.kts ./core/
COPY server/build.gradle.kts ./server/
# The dependencies are fetched before the sources are copied, so that a change of code keeps them.
RUN ./gradlew --no-daemon -PskipAndroid :server:dependencies \
    --configuration runtimeClasspath
COPY core/src ./core/src
COPY server/src ./server/src
RUN ./gradlew --no-daemon -PskipAndroid :server:installDist

FROM eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b
LABEL org.opencontainers.image.source="https://github.com/yyan115/task-calendar" \
    org.opencontainers.image.licenses="Apache-2.0"
RUN apt-get update \
    && apt-get install -y jq
RUN useradd --system --uid 10001 app \
    && mkdir /data \
    && chown app /data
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
