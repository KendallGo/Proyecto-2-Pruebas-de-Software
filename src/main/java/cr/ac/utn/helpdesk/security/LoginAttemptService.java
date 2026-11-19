package cr.ac.utn.helpdesk.security;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    private static final int MAX_INTENTOS_USUARIO_IP = 5;
    private static final int MAX_INTENTOS_IP = 20;
    private static final long VENTANA_BLOQUEO_MS = 60_000L;

    private final ConcurrentHashMap<String, AttemptInfo> intentos = new ConcurrentHashMap<>();

    public boolean estaBloqueado(String ip, String username) {
        long ahora = System.currentTimeMillis();
        if (estaClaveBloqueada("IP:" + normalizarIp(ip), ahora)) {
            return true;
        }
        String userKey = claveUsuario(username);
        return userKey != null && estaClaveBloqueada("USER:" + normalizarIp(ip) + ":" + userKey, ahora);
    }

    public void registrarFallo(String ip, String username) {
        long ahora = System.currentTimeMillis();
        incrementar("IP:" + normalizarIp(ip), MAX_INTENTOS_IP, ahora);
        String userKey = claveUsuario(username);
        if (userKey != null) {
            incrementar("USER:" + normalizarIp(ip) + ":" + userKey, MAX_INTENTOS_USUARIO_IP, ahora);
        }
    }

    public void limpiarIntentos(String ip, String username) {
        String userKey = claveUsuario(username);
        if (userKey != null) {
            intentos.remove("USER:" + normalizarIp(ip) + ":" + userKey);
        }
    }

    private boolean estaClaveBloqueada(String key, long ahora) {
        AttemptInfo info = intentos.get(key);
        if (info == null) {
            return false;
        }
        if (info.blockedUntil > ahora) {
            return true;
        }
        if (ahora - info.windowStart > VENTANA_BLOQUEO_MS) {
            intentos.remove(key);
        }
        return false;
    }

    private void incrementar(String key, int maxIntentos, long ahora) {
        intentos.compute(key, (k, actual) -> {
            if (actual == null || (ahora - actual.windowStart > VENTANA_BLOQUEO_MS && actual.blockedUntil <= ahora)) {
                return new AttemptInfo(1, ahora, 0L);
            }
            int nuevoConteo = actual.count + 1;
            long bloqueo = nuevoConteo >= maxIntentos ? ahora + VENTANA_BLOQUEO_MS : actual.blockedUntil;
            return new AttemptInfo(nuevoConteo, actual.windowStart, bloqueo);
        });
    }

    private String normalizarIp(String ip) {
        return (ip != null && !ip.isBlank()) ? ip.trim() : "127.0.0.1";
    }

    private String claveUsuario(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String u = username.trim().toLowerCase();
        return u.length() > 100 ? u.substring(0, 100) : u;
    }

    private static class AttemptInfo {
        final int count;
        final long windowStart;
        final long blockedUntil;

        AttemptInfo(int count, long windowStart, long blockedUntil) {
            this.count = count;
            this.windowStart = windowStart;
            this.blockedUntil = blockedUntil;
        }
    }
}
