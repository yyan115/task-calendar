FROM eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b
LABEL org.opencontainers.image.source="https://github.com/yyan115/task-calendar" \
    org.opencontainers.image.licenses="Apache-2.0"
RUN useradd --system --uid 10001 app \
    && mkdir /data \
    && chown app /data
ENV DATA_DIR=/data WEB_DIR=/app/web PORT=8080
# The number of the app user, so that the host can tell that it is not root.
USER 10001
VOLUME /data
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --start-interval=2s \
    CMD ["curl", "-fsS", "http://localhost:8080/api/health"]
ENTRYPOINT ["/app/bin/server"]
