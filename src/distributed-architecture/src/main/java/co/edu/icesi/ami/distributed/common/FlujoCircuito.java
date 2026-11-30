package co.edu.icesi.ami.distributed.common;

/** Flujo de lecturas por circuito en la última ventana (lo publica cada Nodo 4 cada 2 s). */
public record FlujoCircuito(String circuitId, long lecturas, double lecturasPorSegundo, double potenciaKw,
        long emitidoEnMs) {
}
