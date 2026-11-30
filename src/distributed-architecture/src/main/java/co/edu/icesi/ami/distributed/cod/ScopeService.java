package co.edu.icesi.ami.distributed.cod;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * C6 Gestión de Ámbito: qué circuitos ve cada operador y qué operadores están conectados por WebSocket.
 * QAW-4: 0 notificaciones fuera del ámbito del operador.
 */
@Service
@Profile("cod")
public class ScopeService {

    private final Map<String, Set<String>> scopes = new ConcurrentHashMap<>();
    private final Map<String, Integer> sessions = new ConcurrentHashMap<>();

    public void connected(String user, Set<String> circuits) {
        scopes.put(user, circuits);
        sessions.merge(user, 1, Integer::sum);
    }

    public void disconnected(String user) {
        sessions.computeIfPresent(user, (u, n) -> n <= 1 ? null : n - 1);
        if (!sessions.containsKey(user)) {
            scopes.remove(user);
        }
    }

    /** Se dispara también si el navegador se cierra sin enviar DISCONNECT. */
    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        if (event.getUser() != null) {
            disconnected(event.getUser().getName());
        }
    }

    public Map<String, Set<String>> connectedScopes() {
        return scopes;
    }

    public static boolean allowed(Set<String> circuits, String circuitId) {
        return circuits != null && circuits.contains(circuitId);
    }
}
