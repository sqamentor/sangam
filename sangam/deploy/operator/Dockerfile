# syntax=docker/dockerfile:1.7
# SPDX-License-Identifier: Apache-2.0
#
# M-090: the Sangam operator image. Build context: sangam/.
#   docker build -f deploy/operator/Dockerfile -t sangam-operator:dev .
# Same base images as deploy/docker/scale.Dockerfile, pinned by index digest in the FROM lines (decisions 253, 261).
# Built from the reactor (-pl deploy/operator -am) because the operator depends on sangam-kube (decision 155).
# Base images are pinned by index digest in the FROM lines (decisions 253, 261; lookup in DOWNLOADS-WAVE4.md).

FROM maven:3.10.0-eclipse-temurin-27@sha256:a83dca2f65c72ace081f55a63231adbd6d88741caa4fdc68f7d5c9e450d1070c AS build
ARG MAVEN_ARGS="-B -ntp"
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn ${MAVEN_ARGS} -DskipTests -pl deploy/operator -am package \
 && cp deploy/operator/target/sangam-operator.jar /out.jar

FROM eclipse-temurin:25.0.5_8-jre-noble@sha256:e3b6f7887a50f20d8f07abf279d8a81a5953fb398a9555bd9edd56b9bd15968c AS runtime
LABEL org.opencontainers.image.title="sangam-operator" org.opencontainers.image.licenses="Apache-2.0"
RUN groupadd -g 10001 sangam && useradd -u 10001 -g sangam -M -d /opt/sangam sangam \
 && mkdir -p /opt/sangam && chown -R sangam:sangam /opt/sangam
COPY --from=build /out.jar /opt/sangam/operator.jar
USER 10001
WORKDIR /opt/sangam
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=UTC -Dfile.encoding=UTF-8 -Djava.io.tmpdir=/tmp"
ENTRYPOINT ["java", "-jar", "/opt/sangam/operator.jar"]
