-- Esquema de la versión distribuida. Se ejecuta al arrancar (spring.sql.init.mode=always).
-- Si la base no tiene TimescaleDB, las dos sentencias de Timescale fallan y se ignoran (continue-on-error).
CREATE EXTENSION IF NOT EXISTS timescaledb;

CREATE TABLE IF NOT EXISTS lecturas (
    meter_id        TEXT             NOT NULL,
    transformer_id  TEXT             NOT NULL,
    ts              TIMESTAMP        NOT NULL,
    voltage_rms     DOUBLE PRECISION,
    active_power    DOUBLE PRECISION,
    cumulative_kwh  DOUBLE PRECISION,
    event_code      TEXT             NOT NULL,
    received_at     TIMESTAMP        NOT NULL DEFAULT now()
);
-- Idempotencia (Reliable Messaging): un reintento no crea duplicados
CREATE UNIQUE INDEX IF NOT EXISTS ux_lecturas ON lecturas (meter_id, ts, event_code);
SELECT create_hypertable('lecturas', 'ts', if_not_exists => TRUE, migrate_data => TRUE);

CREATE TABLE IF NOT EXISTS alertas (
    id              BIGSERIAL PRIMARY KEY,
    meter_id        TEXT        NOT NULL,
    transformer_id  TEXT        NOT NULL,
    circuit_id      TEXT,
    ts              TIMESTAMP   NOT NULL,
    event_code      TEXT        NOT NULL,
    prioridad       INT         NOT NULL,
    estado          TEXT        NOT NULL DEFAULT 'REGISTRADA',
    received_at     TIMESTAMP   NOT NULL DEFAULT now(),
    CONSTRAINT ux_alertas UNIQUE (meter_id, ts, event_code)
);
CREATE INDEX IF NOT EXISTS ix_alertas_circuito ON alertas (circuit_id, event_code);

-- Catálogo de eventos (DRV9): se modifica por API, sin recompilar
CREATE TABLE IF NOT EXISTS catalogo_eventos (
    code        TEXT PRIMARY KEY,
    numero      INT,
    descripcion TEXT,
    prioridad   INT  NOT NULL,
    critico     BOOLEAN NOT NULL DEFAULT TRUE,
    activo      BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO catalogo_eventos (code, numero, descripcion, prioridad, critico) VALUES
    ('NORMAL', 0, 'Lectura normal', 0, FALSE),
    ('VOLTAGE_SAG', 1, 'Caída de tensión', 5, TRUE),
    ('LAST_GASP', 101, 'Last Gasp (pérdida de alimentación)', 9, TRUE),
    ('TAMPER', 201, 'Fraude / manipulación del medidor', 8, TRUE),
    ('OVERLOAD', 301, 'Sobrecarga', 6, TRUE)
ON CONFLICT (code) DO NOTHING;

-- Resultado del análisis anual (C3, Fork/Join)
CREATE TABLE IF NOT EXISTS balance_mensual (
    mes             INT  NOT NULL,
    circuit_id      TEXT NOT NULL,
    transformer_id  TEXT NOT NULL,
    inyectada_kwh   DOUBLE PRECISION,
    registrada_kwh  DOUBLE PRECISION,
    perdidas_kwh    DOUBLE PRECISION,
    porcentaje      DOUBLE PRECISION,
    clasificacion   TEXT,
    calculado_en    TIMESTAMP NOT NULL DEFAULT now(),
    PRIMARY KEY (mes, transformer_id)
);
