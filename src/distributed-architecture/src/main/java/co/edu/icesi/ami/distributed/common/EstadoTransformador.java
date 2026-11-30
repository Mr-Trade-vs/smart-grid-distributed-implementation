package co.edu.icesi.ami.distributed.common;

/**
 * Cambio de estado de un transformador. Lo publica C2 en el exchange ami.estado (Observer)
 * y lo consume C5 para actualizar el mapa del COD.
 */
public record EstadoTransformador(String transformerId, String circuitId, double lat, double lon, String estado,
        String evento, String meterId, String timestamp, long emitidoEnMs) {

    public static String estadoDe(String evento) {
        return switch (evento) {
            case "LAST_GASP" -> "SIN_SERVICIO";
            case "TAMPER" -> "FRAUDE";
            case "OVERLOAD" -> "SOBRECARGA";
            case "VOLTAGE_SAG" -> "BAJA_TENSION";
            default -> "NORMAL";
        };
    }
}
