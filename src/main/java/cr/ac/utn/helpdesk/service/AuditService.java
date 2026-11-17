package main.java.cr.ac.utn.helpdesk.service;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.model.AuditLog;
import cr.ac.utn.helpdesk.repository.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void registrarEvento(AuditEventType evento, String username, String ipAddress, String detalle) {
        String ip = (ipAddress != null && !ipAddress.isBlank()) ? ipAddress.trim() : obtenerIpActual();
        if (ip.length() > 45) {
            ip = ip.substring(0, 45);
        }

        String userSafe = (username != null && !username.isBlank()) ? username.trim() : "desconocido";
        if (userSafe.length() > 100) {
            userSafe = userSafe.substring(0, 100) + "...";
        }

        String detalleSafe = detalle != null ? detalle : "";
        if (detalleSafe.length() > 1000) {
            detalleSafe = detalleSafe.substring(0, 1000) + "...";
        }

        AuditLog log = new AuditLog(evento, userSafe, ip, detalleSafe);
        auditLogRepository.save(log);
    }

    @Transactional
    public void registrarEvento(AuditEventType evento, String username, String detalle) {
        registrarEvento(evento, username, obtenerIpActual(), detalle);
    }

    public List<AuditLog> obtenerRegistrosRecientes() {
        return auditLogRepository.findTop100ByOrderByTimestampDesc();
    }

    public static String extraerIpCliente(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "127.0.0.1";
    }

    private String obtenerIpActual() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                return extraerIpCliente(attrs.getRequest());
            }
        } catch (Exception ignored) {
            // Fuera de contexto HTTP (pruebas unitarias o inicializador)
        }
        return "127.0.0.1";
    }
}