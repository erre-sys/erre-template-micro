# syntax=docker/dockerfile:1

# --- Etapa 1: compilar. Las pruebas ya corrieron en el CI (compilar-y-probar). ---
FROM eclipse-temurin:25-jdk@sha256:eb239215d8ac266fa3bee3a79b24274dcfb53ce7e762d24d2147685435b1aaec AS construccion
WORKDIR /construccion
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp package -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true \
    && cp target/erre-template-micro-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extraido

# --- Etapa 2: ejecutar. Solo el JRE y la aplicación separada en capas. ---
FROM eclipse-temurin:25-jre@sha256:9d77fb5aea608a432ba5d27f56955e785b8f7f2f646672f702d1c662d4de556c
# Los parches de seguridad del sistema salen antes que una imagen nueva de Temurin: se aplican al
# construir, para que Trivy no frene un despliegue por un paquete ya corregido (como apk upgrade en erre-web).
RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
# De lo que menos cambia a lo que más: si solo cambia el código, se reutilizan las capas de dependencias.
COPY --from=construccion /construccion/extraido/dependencies/ ./
COPY --from=construccion /construccion/extraido/spring-boot-loader/ ./
COPY --from=construccion /construccion/extraido/snapshot-dependencies/ ./
COPY --from=construccion /construccion/extraido/application/ ./
USER 10001:10001
EXPOSE 8080
# La JVM usa como máximo el 75 % de la memoria del contenedor, y se cierra si se queda sin memoria
# (Kubernetes la reinicia limpia, en lugar de dejarla viva pero rota).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
