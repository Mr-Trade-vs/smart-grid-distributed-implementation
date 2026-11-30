package co.edu.icesi.ami.shared.model;

import java.io.IOException;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import co.edu.icesi.ami.shared.enums.EventCode;

/** Permite recibir "event_code" como texto ("LAST_GASP") o como número (101). */
public class EventCodeDeserializer extends JsonDeserializer<String> {

    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        JsonToken t = p.currentToken();
        if (t == JsonToken.VALUE_NUMBER_INT) {
            return EventCode.fromCode(p.getIntValue()).name();
        }
        return EventCode.parse(p.getValueAsString()).name();
    }
}
