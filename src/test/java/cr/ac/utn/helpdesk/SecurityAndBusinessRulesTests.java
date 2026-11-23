package cr.ac.utn.helpdesk;

import cr.ac.utn.helpdesk.model.*;
import cr.ac.utn.helpdesk.repository.AuditLogRepository;
import cr.ac.utn.helpdesk.repository.RoleRepository;
import cr.ac.utn.helpdesk.repository.TicketRepository;
import cr.ac.utn.helpdesk.repository.UserRepository;
import cr.ac.utn.helpdesk.service.RoleService;
import cr.ac.utn.helpdesk.service.TicketService;
import cr.ac.utn.helpdesk.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndBusinessRulesTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private UserService userService;

    @Autowired
    private ServerProperties serverProperties;

    @Test
    @DisplayName("SQLi en login es rechazado (' OR '1'='1 y admin'--)")
    void testSqlInjectionLoginBypass() throws Exception {
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "admin' OR '1'='1")
                        .param("password", "cualquiera"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "superadmin'--")
                        .param("password", "cualquiera"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));
    }

    @Test
    @WithMockUser(username = "agente1", authorities = {"ROLE_AGENTE_SOPORTE", "TICKET_CREATE", "TICKET_EDIT"})
    @DisplayName("XSS almacenado en tiquete y comentario se escapa correctamente en HTML")
    void testXssStoredProtection() throws Exception {
        String payloadTicket = "<script>alert('XSS')</script>";
        String payloadComment = "<img src=x onerror=alert('XSS2')>";

        MvcResult created = mockMvc.perform(post("/tickets/create")
                        .with(csrf())
                        .param("solicitante", "Usuario Prueba")
                        .param("asunto", "Prueba XSS")
                        .param("prioridad", "MEDIA")
                        .param("descripcion", payloadTicket))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirectUrl = created.getResponse().getRedirectedUrl();
        assertNotNull(redirectUrl);

        mockMvc.perform(post(redirectUrl + "/comment")
                        .with(csrf())
                        .param("contenido", payloadComment))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/tickets"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(payloadTicket))));

        mockMvc.perform(get(redirectUrl))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(payloadTicket))))
                .andExpect(content().string(not(containsString(payloadComment))));
    }

    @Test
    @DisplayName("XSS reflejado en parámetros de login no se ejecuta")
    void testXssReflectedProtection() throws Exception {
        mockMvc.perform(get("/login").param("error", "<script>alert(1)</script>"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test
    @WithMockUser(username = "agente1", authorities = {"ROLE_AGENTE_SOPORTE", "TICKET_CREATE"})
    @DisplayName("Petición POST sin token CSRF responde HTTP 403")
    void testCsrfProtectionWithoutToken() throws Exception {
        mockMvc.perform(post("/tickets/create")
                        .param("solicitante", "Test")
                        .param("asunto", "Incidente")
                        .param("prioridad", "BAJA")
                        .param("descripcion", "Sin token"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "agente1", authorities = {"ROLE_AGENTE_SOPORTE", "TICKET_CREATE"})
    @DisplayName("Petición POST con token CSRF válido es procesada")
    void testCsrfProtectionWithValidToken() throws Exception {
        mockMvc.perform(post("/tickets/create")
                        .with(csrf())
                        .param("solicitante", "Usuario Legítimo")
                        .param("asunto", "Solicitud válida")
                        .param("prioridad", "BAJA")
                        .param("descripcion", "Con token CSRF"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "auditor", authorities = {"ROLE_AUDITOR"})
    @DisplayName("Auditor tiene solo lectura en tiquetes y usuarios, y recibe 403 al escribir o entrar a admin")
    void testAuditorReadOnlyAndForbiddenWrites() throws Exception {
        mockMvc.perform(get("/tickets")).andExpect(status().isOk());
        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("$2a$"))));

        mockMvc.perform(get("/admin/roles")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        mockMvc.perform(get("/tickets/report/critical")).andExpect(status().isForbidden());

        mockMvc.perform(post("/tickets/create")
                        .with(csrf())
                        .param("solicitante", "Auditor")
                        .param("asunto", "No permitido")
                        .param("prioridad", "BAJA")
                        .param("descripcion", "Intento"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));

        // El forward de POST a /access-denied debe responder 200 al invocarse directamente sin error 405
        mockMvc.perform(post("/access-denied").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("error/403"));
    }

    @Test
    @WithMockUser(username = "agente1", authorities = {"ROLE_AGENTE_SOPORTE", "TICKET_CREATE", "TICKET_EDIT"})
    @DisplayName("Agente bloqueado de módulos exclusivos de SuperAdmin (403) y registrado en auditoría")
    void testAgentCannotAccessAdminModules() throws Exception {
        mockMvc.perform(get("/admin/audit")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/roles")).andExpect(status().isForbidden());

        List<AuditLog> logs = auditLogRepository.findTop100ByOrderByTimestampDesc();
        assertTrue(logs.stream().anyMatch(l -> l.getEvento() == AuditEventType.ACCESS_DENIED_403
                && "agente1".equals(l.getUsername())));
    }

    @Test
    @DisplayName("Permisos granulares asignados al rol gobiernan el acceso real (403 si falta permiso)")
    void testGranularPermissionsEnforcedByRole() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Role rolLimitado = roleService.crearRol(
                "SOPORTE_BASICO_" + suffix,
                "Soporte solo edición",
                Set.of(Permission.TICKET_EDIT),
                "superadmin"
        );
        String username = "limitado_" + suffix.toLowerCase();
        User u = userService.crearUsuario(
                username,
                "ClaveSegura123!",
                "ID-" + suffix,
                username + "@helpdesk.utn.ac.cr",
                "Usuario Limitado",
                rolLimitado.getId(),
                "superadmin"
        );

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", u.getUsername())
                        .param("password", "ClaveSegura123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        // Sin TICKET_CREATE ni VIEW_REPORTS debe recibir 403 aunque tenga rol operativo
        mockMvc.perform(get("/tickets/new").session(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/tickets/report/critical").session(session)).andExpect(status().isForbidden());

        // Limpieza
        userService.eliminarUsuario(u.getId(), "superadmin");
        roleService.eliminarRol(rolLimitado.getId(), "superadmin");
    }

    @Test
    @WithMockUser(username = "superadmin", authorities = {"ROLE_SUPERADMIN", "TICKET_CREATE", "TICKET_EDIT", "TICKET_DELETE", "VIEW_REPORTS"})
    @DisplayName("SuperAdmin realiza CRUD de roles y mantiene protección sobre ROLE_SUPERADMIN")
    void testSuperAdminRoleCrud() throws Exception {
        mockMvc.perform(get("/admin/roles")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/users")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/audit")).andExpect(status().isOk());

        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        mockMvc.perform(post("/admin/roles/create")
                        .with(csrf())
                        .param("name", "QA_TEST_" + suffix)
                        .param("descripcion", "Rol de Prueba")
                        .param("permissions", "VIEW_REPORTS"))
                .andExpect(status().is3xxRedirection());

        Role creado = roleRepository.findByName("ROLE_QA_TEST_" + suffix).orElseThrow();
        assertTrue(creado.getPermissions().contains(Permission.VIEW_REPORTS));

        mockMvc.perform(post("/admin/roles/" + creado.getId() + "/edit")
                        .with(csrf())
                        .param("name", creado.getName())
                        .param("descripcion", "Rol Editado")
                        .param("permissions", "TICKET_CREATE", "VIEW_REPORTS"))
                .andExpect(status().is3xxRedirection());

        Role editado = roleRepository.findById(creado.getId()).orElseThrow();
        assertEquals("Rol Editado", editado.getDescripcion());
        assertTrue(editado.getPermissions().contains(Permission.TICKET_CREATE));

        mockMvc.perform(post("/admin/roles/" + creado.getId() + "/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertTrue(roleRepository.findById(creado.getId()).isEmpty());

        Role superRole = roleRepository.findByName(RoleService.ROLE_SUPERADMIN).orElseThrow();
        assertThrows(IllegalStateException.class, () -> roleService.eliminarRol(superRole.getId(), "superadmin"));

        // Editar ROLE_SUPERADMIN sin checkboxes no debe borrar sus permisos
        roleService.actualizarRol(superRole.getId(), RoleService.ROLE_SUPERADMIN, "Super Administrador", Set.of(), "superadmin");
        Role superActualizado = roleRepository.findByName(RoleService.ROLE_SUPERADMIN).orElseThrow();
        assertEquals(Permission.values().length, superActualizado.getPermissions().size());
    }

    @Test
    @WithMockUser(username = "superadmin", authorities = {"ROLE_SUPERADMIN"})
    @DisplayName("SuperAdmin realiza CRUD completo de usuarios con identificación y BCrypt")
    void testSuperAdminUserCrud() throws Exception {
        Role auditorRole = roleRepository.findByName(RoleService.ROLE_AUDITOR).orElseThrow();
        String suffix = UUID.randomUUID().toString().substring(0, 6).toLowerCase();
        String uname = "usr_" + suffix;

        mockMvc.perform(post("/admin/users/create")
                        .with(csrf())
                        .param("nombreCompleto", "Usuario Prueba")
                        .param("identificacion", "ID-" + suffix)
                        .param("username", uname)
                        .param("email", uname + "@helpdesk.utn.ac.cr")
                        .param("password", "Clave12345!")
                        .param("roleId", auditorRole.getId().toString()))
                .andExpect(status().is3xxRedirection());

        User creado = userRepository.findByUsername(uname).orElseThrow();
        assertEquals("ID-" + suffix, creado.getIdentificacion());
        assertTrue(creado.getPassword().startsWith("$2a$12$") || creado.getPassword().startsWith("$2b$12$"));

        mockMvc.perform(post("/admin/users/" + creado.getId() + "/edit")
                        .with(csrf())
                        .param("nombreCompleto", "Usuario Editado")
                        .param("identificacion", "ID-ED-" + suffix)
                        .param("email", uname + "_edit@helpdesk.utn.ac.cr")
                        .param("password", "")
                        .param("roleId", auditorRole.getId().toString())
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection());

        User editado = userRepository.findById(creado.getId()).orElseThrow();
        assertEquals("Usuario Editado", editado.getNombreCompleto());

        mockMvc.perform(post("/admin/users/" + creado.getId() + "/delete")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertTrue(userRepository.findById(creado.getId()).isEmpty());
    }

    @Test
    @DisplayName("CRUD completo de tiquetes exige TICKET_EDIT y TICKET_DELETE")
    void testTicketEditAndDeletePermissions() throws Exception {
        User admin = userRepository.findByUsername("superadmin").orElseThrow();
        Ticket t = ticketService.crearTiquete("Cliente CRUD", "Asunto inicial", "Detalle inicial", TicketPriority.MEDIA, admin);

        // Editar tiquete con permiso TICKET_EDIT
        mockMvc.perform(post("/tickets/" + t.getId() + "/edit")
                        .with(user("agente1").authorities(() -> "ROLE_AGENTE_SOPORTE", () -> "TICKET_EDIT"))
                        .with(csrf())
                        .param("solicitante", "Cliente Actualizado")
                        .param("asunto", "Asunto actualizado")
                        .param("descripcion", "Descripción actualizada")
                        .param("prioridad", "ALTA"))
                .andExpect(status().is3xxRedirection());

        Ticket actualizado = ticketService.obtenerPorId(t.getId());
        assertEquals("Asunto actualizado", actualizado.getAsunto());
        assertEquals(TicketPriority.ALTA, actualizado.getPrioridad());

        // Sin TICKET_DELETE debe recibir 403
        mockMvc.perform(post("/tickets/" + t.getId() + "/delete")
                        .with(user("auditor").authorities(() -> "ROLE_AUDITOR"))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        // Con TICKET_DELETE elimina correctamente
        mockMvc.perform(post("/tickets/" + t.getId() + "/delete")
                        .with(user("agente1").authorities(() -> "ROLE_AGENTE_SOPORTE", () -> "TICKET_DELETE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        assertTrue(ticketRepository.findById(t.getId()).isEmpty());
    }

    @Test
    @DisplayName("Encabezados HTTP de seguridad presentes y CSP sin unsafe-inline")
    void testSecurityHeadersPresent() throws Exception {
        MvcResult result = mockMvc.perform(get("/login").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Strict-Transport-Security"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andReturn();

        String csp = result.getResponse().getHeader("Content-Security-Policy");
        assertNotNull(csp);
        assertFalse(csp.contains("unsafe-inline"), "CSP no debe permitir unsafe-inline");
        assertTrue(csp.contains("form-action 'self'"), "CSP debe restringir form-action");
    }

    @Test
    @DisplayName("Sesión segura: configuración de 60s, HttpOnly, SameSite=Strict y bloqueo sin sesión")
    void testSessionSecurityAndTimeout() throws Exception {
        // Verificar configuración del contenedor para timeout y cookie de sesión
        assertEquals(60L, serverProperties.getServlet().getSession().getTimeout().getSeconds());
        assertEquals(Boolean.TRUE, serverProperties.getServlet().getSession().getCookie().getHttpOnly());
        assertEquals(SameSite.STRICT, serverProperties.getServlet().getSession().getCookie().getSameSite());

        // Ninguna ruta protegida accesible sin sesión válida
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "superadmin")
                        .param("password", "Admin123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);

        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().isOk());

        // Al invalidar la sesión tras expirar o cerrar sesión, el acceso vuelve a ser bloqueado
        session.invalidate();
        mockMvc.perform(get("/dashboard").session(session))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Contraseñas almacenadas usan BCrypt con costo mínimo 12")
    void testPasswordHashingBCryptCost12() {
        User admin = userRepository.findByUsername("superadmin").orElseThrow();
        String hash = admin.getPassword();
        assertTrue(hash.startsWith("$2a$12$") || hash.startsWith("$2b$12$"),
                "El hash debe usar BCrypt costo 12");
    }

    @Test
    @DisplayName("Reglas de negocio: RN-8.1 cierre definitivo y flujo, RN-8.2 solución obligatoria, RN-8.3 límite 5")
    void testBusinessRules() {
        User admin = userRepository.findByUsername("superadmin").orElseThrow();
        Ticket t = ticketService.crearTiquete("Cliente RN", "Falla", "Prueba", TicketPriority.BAJA, admin);

        // No se puede saltar directamente de ABIERTO a CERRADO sin resolver (RN-8.2)
        assertThrows(IllegalStateException.class, () ->
                ticketService.cambiarEstado(t.getId(), TicketStatus.CERRADO, null, admin));

        ticketService.cambiarEstado(t.getId(), TicketStatus.EN_PROCESO, null, admin);

        // RN-8.2: exige comentario de solución para pasar a RESUELTO
        assertThrows(IllegalArgumentException.class, () ->
                ticketService.cambiarEstado(t.getId(), TicketStatus.RESUELTO, "   ", admin));

        ticketService.cambiarEstado(t.getId(), TicketStatus.RESUELTO, "Servicio reiniciado correctamente", admin);
        ticketService.cambiarEstado(t.getId(), TicketStatus.CERRADO, null, admin);

        // RN-8.1: cerrado no se puede reabrir, editar ni eliminar
        assertThrows(IllegalStateException.class, () ->
                ticketService.cambiarEstado(t.getId(), TicketStatus.ABIERTO, null, admin));
        assertThrows(IllegalStateException.class, () ->
                ticketService.editarTiquete(t.getId(), "Otro", "Otro", "Otro", TicketPriority.ALTA, admin));
        assertThrows(IllegalStateException.class, () ->
                ticketService.eliminarTiquete(t.getId(), admin));

        // RN-8.3: máximo 5 en proceso por agente (en cambio de estado y reasignación)
        Role rolAgente = roleRepository.findByName(RoleService.ROLE_AGENTE_SOPORTE).orElseThrow();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        User agenteTemp = userService.crearUsuario(
                "agente_rn_" + suffix,
                "Agente1234!",
                "ID-RN-" + suffix,
                "agente_rn_" + suffix + "@helpdesk.utn.ac.cr",
                "Agente RN",
                rolAgente.getId(),
                "superadmin"
        );

        for (int i = 1; i <= 5; i++) {
            Ticket ti = ticketService.crearTiquete("Sol " + i, "Asunto " + i, "Detalle", TicketPriority.BAJA, agenteTemp);
            ticketService.asignarAgente(ti.getId(), agenteTemp.getId(), admin);
            ticketService.cambiarEstado(ti.getId(), TicketStatus.EN_PROCESO, null, agenteTemp);
        }

        Ticket t6 = ticketService.crearTiquete("Sol 6", "Asunto 6", "Detalle", TicketPriority.BAJA, admin);
        ticketService.asignarAgente(t6.getId(), agenteTemp.getId(), admin);
        assertThrows(IllegalStateException.class, () ->
                ticketService.cambiarEstado(t6.getId(), TicketStatus.EN_PROCESO, null, agenteTemp));

        // Tampoco debe permitir saltarse el límite reasignando un tiquete que ya está EN_PROCESO
        Ticket tOtro = ticketService.crearTiquete("Sol 7", "Asunto 7", "Detalle", TicketPriority.BAJA, admin);
        ticketService.cambiarEstado(tOtro.getId(), TicketStatus.EN_PROCESO, null, admin);
        assertThrows(IllegalStateException.class, () ->
                ticketService.asignarAgente(tOtro.getId(), agenteTemp.getId(), admin));
    }

    @Test
    @DisplayName("Login con usuario largo, cabecera X-Forwarded-For falsa y bloqueo por fuerza bruta")
    void testLoginBruteForceAndInvalidInputs() throws Exception {
        String longUser = "atacante_" + "a".repeat(320);
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .header("X-Forwarded-For", "ip-falsa-prueba")
                        .param("username", longUser)
                        .param("password", "ClaveFalsa123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .header("X-Forwarded-For", "999.999.999.999")
                        .param("username", "prueba_ip_invalida")
                        .param("password", "ClaveFalsa123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));

        List<AuditLog> logs = auditLogRepository.findTop100ByOrderByTimestampDesc();
        assertTrue(logs.stream().anyMatch(l -> l.getEvento() == AuditEventType.LOGIN_FAIL
                && l.getUsername() != null && l.getUsername().startsWith("atacante_") && l.getUsername().length() <= 105
                && "127.0.0.1".equals(l.getIpAddress())));
        assertFalse(logs.stream().anyMatch(l -> "ip-falsa-prueba".equals(l.getIpAddress())
                || "999.999.999.999".equals(l.getIpAddress())));

        // Fuerza bruta: rotar X-Forwarded-For no evade el bloqueo tras 5 intentos fallidos
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/login")
                            .with(csrf())
                            .header("X-Forwarded-For", "198.51.100." + (i + 1))
                            .param("username", "usuario_bruteforce")
                            .param("password", "Falsa1234"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?error=true"));
        }

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .header("X-Forwarded-For", "203.0.113.99")
                        .param("username", "usuario_bruteforce")
                        .param("password", "Falsa1234"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?locked=true"));

        // Si caduca el token CSRF en /login, reinicia login en vez de mostrar 403
        mockMvc.perform(post("/login")
                        .param("username", "superadmin")
                        .param("password", "Admin123!"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?expired=true"));
    }

    @Test
    @DisplayName("Solución de 1500 caracteres con prefijo se guarda correctamente sin desbordar validación")
    void testMaxLengthSolutionComment() {
        User admin = userRepository.findByUsername("superadmin").orElseThrow();
        Ticket t = ticketService.crearTiquete("Cliente Límite", "Asunto Límite", "Detalle", TicketPriority.MEDIA, admin);
        ticketService.cambiarEstado(t.getId(), TicketStatus.EN_PROCESO, null, admin);

        String sol1500 = "x".repeat(1500);
        Ticket resuelto = ticketService.cambiarEstado(t.getId(), TicketStatus.RESUELTO, sol1500, admin);
        assertEquals(TicketStatus.RESUELTO, resuelto.getEstado());
    }

    @Test
    @DisplayName("Validación de correo y contraseña débil/en blanco en creación de usuarios")
    void testUserValidationRejectsBlankPasswordAndInvalidEmail() {
        Role auditorRole = roleRepository.findByName(RoleService.ROLE_AUDITOR).orElseThrow();
        String suffix = UUID.randomUUID().toString().substring(0, 6).toLowerCase();

        assertThrows(IllegalArgumentException.class, () ->
                userService.crearUsuario("val_" + suffix, "        ", "ID-V1-" + suffix,
                        "val_" + suffix + "@helpdesk.utn.ac.cr", "Usuario Test", auditorRole.getId(), "superadmin"));

        assertThrows(IllegalArgumentException.class, () ->
                userService.crearUsuario("val_" + suffix, "12345678", "ID-V2-" + suffix,
                        "val_" + suffix + "@helpdesk.utn.ac.cr", "Usuario Test", auditorRole.getId(), "superadmin"));

        assertThrows(IllegalArgumentException.class, () ->
                userService.crearUsuario("val_" + suffix, "ClaveSegura123", "ID-V3-" + suffix,
                        "correo_malo", "Usuario Test", auditorRole.getId(), "superadmin"));
    }
}
