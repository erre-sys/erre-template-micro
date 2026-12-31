# syntax=docker/dockerfile:1

# --- Etapa 1: separar en capas el .jar que compiló y probó el CI (compilar-y-probar). ---
# La imagen no compila nada: no descarga Maven ni dependencias (Maven Central responde 429 a los
# runners) y lleva exactamente el mismo .jar que pasó las pruebas, ArchUnit, Spotless y Sonar.
# En local: ./mvnw package antes de docker build.
FROM eclipse-temurin:25-jre@sha256:daac5882d913911e9e6a8636545b89fa774963a97a2f18f57825d288246ff15a AS capas
WORKDIR /capas
COPY target/erre-template-micro-*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extraido

# --- Etapa 2: ejecutar. Solo el JRE y la aplicación separada en capas. ---
FROM eclipse-temurin:25-jre@sha256:daac5882d913911e9e6a8636545b89fa774963a97a2f18f57825d288246ff15a
# Los parches de seguridad del sistema salen antes que una imagen nueva de Temurin: se aplican al
# construir, para que Trivy no frene un despliegue por un paquete ya corregido (como apk upgrade en erre-web).
RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    # pebble (un gestor de servicios en Go) viene en la imagen base y no se usa: se quita para que
    # Trivy no frene el despliegue por las vulnerabilidades de su Go.
    && rm -f /usr/bin/pebble \
    && groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
# De lo que menos cambia a lo que más: si solo cambia el código, se reutilizan las capas de dependencias.
COPY --from=capas /capas/extraido/dependencies/ ./
COPY --from=capas /capas/extraido/spring-boot-loader/ ./
COPY --from=capas /capas/extraido/snapshot-dependencies/ ./
COPY --from=capas /capas/extraido/application/ ./
USER 10001:10001
EXPOSE 8080
# La JVM usa como máximo el 75 % de la memoria del contenedor, y se cierra si se queda sin memoria
# (Kubernetes la reinicia limpia, en lugar de dejarla viva pero rota).
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
