package co.edu.icesi.ami.shared.enums;

/**
 * Códigos de evento del datagrama R12.
 * El dataset anual los trae como texto (NORMAL, VOLTAGE_SAG, ...); versiones anteriores
 * del simulador usaban números (0, 1, 101, 201, 301). {@link #parse(Object)} acepta ambos.
 */
public enum EventCode {
    NORMAL(0, "Lectura normal", 0),
    VOLTAGE_SAG(1, "Caída de tensión", 5),
    LAST_GASP(101, "Last Gasp (pérdida de alimentación)", 9),
    TAMPER(201, "Fraude / manipulación del medidor", 8),
    OVERLOAD(301, "Sobrecarga", 6);

    private final int code;
    private final String description;
    private final int priority;

    EventCode(int code, String description, int priority) {
        this.code = code;
        this.description = description;
        this.priority = priority;
    }

    public int getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /** Prioridad para la cola de eventos críticos (0 = sin prioridad, 9 = máxima). */
    public int getPriority() {
        return priority;
    }

    public boolean isCritical() {
        return this != NORMAL;
    }

    public static EventCode fromCode(int code) {
        for (EventCode e : values()) {
            if (e.code == code) {
                return e;
            }
        }
        throw new IllegalArgumentException("Código de evento desconocido: " + code);
    }

    /** Acepta el nombre (texto), el código numérico o un número escrito como texto. */
    public static EventCode parse(Object raw) {
        if (raw == null) {
            return NORMAL;
        }
        if (raw instanceof Number n) {
            return fromCode(n.intValue());
        }
        String s = raw.toString().trim();
        if (s.isEmpty()) {
            return NORMAL;
        }
        if (s.chars().allMatch(Character::isDigit)) {
            return fromCode(Integer.parseInt(s));
        }
        return valueOf(s.toUpperCase());
    }
}
