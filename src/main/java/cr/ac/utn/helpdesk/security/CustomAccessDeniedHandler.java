package cr.ac.utn.helpdesk.security;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.service.AuditService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final AuditService auditService;

    public CustomAccessDeniedHandler(AuditService auditService) {
        this.auditService = auditService;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {

        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && requestUri.startsWith(contextPath))
                ? requestUri.substring(contextPath.length())
                : requestUri;

        // Si caducó el token CSRF estando en /login, reiniciar el formulario sin mostrar 403
        if ("/login".equals(path) && accessDeniedException instanceof CsrfException) {
            response.sendRedirect((contextPath != null ? contextPath : "") + "/login?expired=true");
            return;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = (auth != null) ? auth.getName() : "ANONYMOUS";
        String ipAddress = AuditService.extraerIpCliente(request);

        auditService.registrarEvento(
                AuditEventType.ACCESS_DENIED_403,
                username,
                ipAddress,
                "Acceso denegado (" + request.getMethod() + ") a la ruta: " + requestUri
        );

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        request.setAttribute("blockedUri", requestUri);
        request.getRequestDispatcher("/access-denied").forward(request, response);
    }
}
