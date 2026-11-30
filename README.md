# smart-grid-distributed-implementation

### Members

- Stevan Andrade Becerra (Mr-Trade-vs)
- Juan David Soriano Ortiz (Sorihh)
- Juan Camilo Vargas Muñoz (camilomunos)
## Estructura

| Carpeta | Qué es (nombre del enunciado) |
| --- | --- |
| `src/ami-shared` | Contrato común: datagrama R12 (`DatagramAMI`), `EventCode` y topología (4 circuitos, 80 transformadores con macromedidor, 640 medidores) |
| `src/ami-simulator` | `simulador-ami`: medidores, macromedidores y terminales de campo; mide latencia y Success/Missing rate |
| `src/monolith-baseline` | `monolito-base`: versión síncrona (línea base de los experimentos) |
| `src/distributed-architecture` | `arquitectura-distribuida`: versión con los patrones (un artefacto, tres perfiles = tres nodos) |

## Requisitos

Java 17, Maven 3.9 y Docker Desktop.

```bash
mvn clean package -DskipTests
docker compose up -d          # RabbitMQ, PostgreSQL + TimescaleDB y Redis
```

## Monolito (puerto 8080)

```bash
# H2 en memoria (rápido para probar)
java -jar src/monolith-baseline/target/monolith-baseline-1.0.0.jar
# Misma base que la distribuida (para los experimentos)
java -jar src/monolith-baseline/target/monolith-baseline-1.0.0.jar --spring.profiles.active=postgres
```

Análisis anual de la línea base (12 pasadas, 1 hilo), en la máquina del dataset:
`curl -X POST "http://localhost:8080/api/batch/process-year?dir=~/ingesoft_iv_proyecto_final_datos/dataset_anual_completo"`

## Arquitectura distribuida

Cada nodo del diagrama de despliegue es el mismo jar con un perfil:

```bash
JAR=src/distributed-architecture/target/distributed-architecture-1.0.0.jar
java -jar $JAR --spring.profiles.active=realtime    # Nodo 4: ingesta, eventos, topología (8081)
java -jar $JAR --spring.profiles.active=cod         # Nodo 5: mapa del COD (8082) → http://localhost:8082
java -jar $JAR --spring.profiles.active=analytics   # Nodo 6: balance Fork/Join, indicadores, API CREG (8083)
# Segundo Nodo 4 (escalado horizontal, Competing Consumers sobre la misma cola):
java -jar $JAR --spring.profiles.active=realtime --server.port=8091
```

| Patrón | Dónde está |
| --- | --- |
| Broker | `config/AmqpConfig`, `realtime/TelemetryPublisher` (los productores solo conocen exchanges) |
| Asynchronous Queuing (+ Thread Pool, Producer-Consumer) | `IngestionController` responde 202; `TelemetryBatchConsumer` consume `telemetria.q` por lotes con `ami.consumers` hilos |
| Reliable Messaging | `publishCriticalConfirmed` (publisher confirms, persistente, prioridad); `CriticalEventConsumer` (ack manual tras el commit, inserción idempotente, 3 reintentos y `eventos.dlq`); `ReliableTransmitter` del simulador |
| Observer | `CriticalEventConsumer` y `LiveFlowPublisher` publican en el topic `ami.estado`; `cod/MapaNotifier` se suscribe y notifica por WebSocket solo a los operadores del ámbito |
| MVC | Model `cod/MapaModel`, Controller `cod/MapaController` + `MapaNotifier`, View `static/index.html` + `mapa.js` |
| Proxy | `analytics/externa/ConsultaExternaProxy` (API key, límite de tasa, caché) delante de `ConsultaExternaReal` |
| Fork/Join | `analytics/ForkJoinBalanceAnalyzer` (también se puede correr solo, ver abajo) |

Usuarios del mapa: `operador1` … `operador30` (un circuito cada uno) y `supervisor`; clave `ami2026`.
API externa: `curl -H "X-API-Key: creg-demo-key" "http://localhost:8083/api/v1/externa/balance?mes=3"`.

## Simulador

```bash
SIM=src/ami-simulator/target/ami-simulator-1.0.0.jar
# Carga sostenida (experimento A)
java -jar $SIM --target=http://localhost:8080/api/ingestion --stats-url=http://localhost:8080/api/stats --rate=500 --duration=60 --label=mono-500
java -jar $SIM --target=http://localhost:8081/api/ingestion --stats-url=http://localhost:8081/api/stats --rate=500 --duration=60 --label=dist-500
# Ráfaga Last Gasp (6.700 en 10 s)
java -jar $SIM --target=http://localhost:8081/api/ingestion --stats-url=http://localhost:8081/api/stats --mode=lastgasp --label=dist-lastgasp
```

Cada corrida agrega una fila a `resultados_experimentos.csv` (p50/p95/p99, throughput, Success y Missing rate).
Otras opciones: `--senders`, `--meters`, `--event-rate`, `--retries`, `--count`, `--window`, `--mode=burst --event=TAMPER`.
Para no medir los límites del propio cliente, correr el simulador en otra máquina o con pocos núcleos ocupados.

## Análisis anual con Fork/Join (experimento B)

```bash
java -Xmx4g -cp $JAR -Dloader.main=co.edu.icesi.ami.distributed.analytics.ForkJoinBalanceAnalyzer org.springframework.boot.loader.launch.PropertiesLauncher \
  --dir=~/ingesoft_iv_proyecto_final_datos/dataset_anual_completo --threads=8 --out=balance_fj_8.csv
```

O por REST desde el Nodo 6: `curl -X POST "http://localhost:8083/api/analitica/balance?threads=8"`.
Repetir con 1, 2, 4 y 8 hilos y comparar contra `process-year` del monolito. La salida valida contra `balance_mensual_referencia.csv`.
