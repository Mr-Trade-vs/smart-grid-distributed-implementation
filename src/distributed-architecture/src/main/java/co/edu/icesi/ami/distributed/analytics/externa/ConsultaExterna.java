package co.edu.icesi.ami.distributed.analytics.externa;

import java.util.List;
import java.util.Map;

/** IConsultaExterna: contrato que ven la CREG y la Superintendencia (Subject del patrón Proxy). */
public interface ConsultaExterna {

    List<Map<String, Object>> balance(String apiKey, int mes, String circuito);

    List<Map<String, Object>> indicadores(String apiKey);
}
