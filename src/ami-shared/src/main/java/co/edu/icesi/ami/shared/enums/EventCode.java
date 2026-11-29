package co.edu.icesi.ami.shared.enums;

public enum EventCode {
    NORMAL(0),
    LAST_GASP(101),
    TAMPER(201),
    OVERLOAD(301);

    private final int code;

    private EventCode(int code) {
        this.code = code;
    }

    public int getCode() {
        return this.code;
    }
}
