package cr.ac.utn.helpdesk.security;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.repository.UserRepository;
import cr.ac.utn.helpdesk.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class AuthenticationAuditListener {

    private final AuditService auditService;
    private final UserRepository userRepository;
    private final LoginAttemptService loginAttemptService;
    private final HttpServletRequest request;

    public AuthenticationAuditListener(AuditService auditService,
                                       UserRepository userRepository,
                                       LoginAttemptService loginAttemptService,
                                       HttpServletRequest request) {
        this.auditService = auditService;
        this.userRepository = userRepository;
        this.loginAttemptService = loginAttemptService;
        this.request = request;
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        String username = event.getAuthentication().getName();
        String ipAddress = resolverIp();

        loginAttemptService.limpiarIntentos(ipAddress, username);

        userRepository.findByUsername(username).ifPresent(user -> {
            user.setLastLogin(LocalDateTime.now());
            userRepository.save(user);
        });

        auditService.registrarEvento(
                AuditEventType.LOGIN_OK,
                username,
                ipAddress,
                "Inicio de sesión exitoso desde " + ipAddress
        );
    }

    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        String username = event.getAuthentication() != null ? event.getAuthentication().getName() : "desconocido";
        String ipAddress = resolverIp();

        loginAttemptService.registrarFallo(ipAddress, username);

        auditService.registrarEvento(
                AuditEventType.LOGIN_FAIL,
                username,
                ipAddress,
                "Intento fallido de inicio de sesión desde " + ipAddress
        );
    }

    private String resolverIp() {
        try {
            return AuditService.extraerIpCliente(request);
        } catch (Exception ignored) {
            return "127.0.0.1";
        }
    }
}
