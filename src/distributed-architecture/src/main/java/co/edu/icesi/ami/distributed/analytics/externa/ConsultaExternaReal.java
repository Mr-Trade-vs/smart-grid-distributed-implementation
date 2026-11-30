package co.edu.icesi.ami.distributed.analytics.externa;

import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import co.edu.icesi.ami.distributed.analytics.BalanceService;
import co.edu.icesi.ami.distributed.analytics.IndicadoresService;

/** RealSubject: consulta los resultados ya calculados (nunca la base de la ingesta en vivo). */
@Component("consultaExternaReal")
@Profile("analytics")
public class ConsultaExternaReal implements ConsultaExterna {

    private final BalanceService balance;
    private final IndicadoresService indicadores;

    public ConsultaExternaReal(BalanceService balance, IndicadoresService indicadores) {
        this.balance = balance;
        this.indicadores = indicadores;
    }

    @Override
    public List<Map<String, Object>> balance(String apiKey, int mes, String circuito) {
        return balance.query(mes, circuito);
    }

    @Override
    public List<Map<String, Object>> indicadores(String apiKey) {
        return indicadores.porCircuito();
    }
}
