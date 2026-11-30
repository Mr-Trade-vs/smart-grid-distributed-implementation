package co.edu.icesi.ami.distributed.analytics.externa;

/** Rechazo del Proxy: 401 (credencial) o 429 (límite de tasa). */
public class AccesoExternoException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private final int status;

    public AccesoExternoException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
