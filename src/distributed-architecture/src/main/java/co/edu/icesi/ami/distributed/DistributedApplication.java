package co.edu.icesi.ami.distributed;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Versión distribuida (estilo basado en eventos, Hot Path / Cold Path).
 * Un mismo artefacto se despliega en tres nodos, cada uno con su perfil:
 * realtime (Nodo 4), cod (Nodo 5) y analytics (Nodo 6). Ver application.properties.
 */
@SpringBootApplication
@EnableScheduling
public class DistributedApplication {

    public static void main(String[] args) {
        SpringApplication.run(DistributedApplication.class, args);
    }
}
