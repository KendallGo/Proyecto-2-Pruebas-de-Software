package cr.ac.utn.helpdesk.security;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.service.AuditService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class LoginRateLimitFilter extends OncePerRequestFilter {

    private final LoginAttemptService loginAttemptService;
    private final AuditService auditService;

    public LoginRateLimitFilter(LoginAttemptService loginAttemptService, AuditService auditService) {
        this.loginAttemptService = loginAttemptService;
        this.auditService = auditService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }

        boolean esRutaLogin = "/login".equals(path) || path.startsWith("/login/") || path.startsWith("/login;");
        if ("POST".equalsIgnoreCase(request.getMethod()) && esRutaLogin) {
            String ip = AuditService.extraerIpCliente(request);
            String username = request.getParameter("username");
            String password = request.getParameter("password");

            if (loginAttemptService.estaBloqueado(ip, username)) {
                auditService.registrarEvento(
                        AuditEventType.LOGIN_FAIL,
                        username,
                        ip,
                        "Inicio de sesión bloqueado temporalmente por exceso de intentos fallidos."
                );
                response.sendRedirect(request.getContextPath() + "/login?locked=true");
                return;
            }

            if (password != null && password.length() > 128) {
                loginAttemptService.registrarFallo(ip, username);
                auditService.registrarEvento(
                        AuditEventType.LOGIN_FAIL,
                        username,
                        ip,
                        "Intento de inicio de sesión rechazado por longitud inválida de contraseña."
                );
                response.sendRedirect(request.getContextPath() + "/login?error=true");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
