package co.edu.icesi.ami.distributed.common;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;

/** Convierte el timestamp del datagrama ("2025-01-01 00:00:00", con o sin milisegundos, o ISO). */
public final class Timestamps {

    private static final DateTimeFormatter FLEX = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd")
            .optionalStart().appendLiteral(' ').optionalEnd()
            .optionalStart().appendLiteral('T').optionalEnd()
            .appendPattern("HH:mm:ss")
            .optionalStart().appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true).optionalEnd()
            .toFormatter();

    private Timestamps() {
    }

    public static LocalDateTime parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDateTime.now();
        }
        return LocalDateTime.parse(raw.trim(), FLEX);
    }

    public static Timestamp sql(String raw) {
        return Timestamp.valueOf(parse(raw));
    }
}
