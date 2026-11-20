package cr.ac.utn.helpdesk.service;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.model.Role;
import cr.ac.utn.helpdesk.model.User;
import cr.ac.utn.helpdesk.repository.TicketCommentRepository;
import cr.ac.utn.helpdesk.repository.TicketRepository;
import cr.ac.utn.helpdesk.repository.UserRepository;
import cr.ac.utn.helpdesk.security.SecurityConfig;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private final UserRepository userRepository;
    private final RoleService roleService;
    private final TicketRepository ticketRepository;
    private final TicketCommentRepository commentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final SessionRegistry sessionRegistry;

    public UserService(UserRepository userRepository,
                       RoleService roleService,
                       TicketRepository ticketRepository,
                       TicketCommentRepository commentRepository,
                       PasswordEncoder passwordEncoder,
                       AuditService auditService,
                       SessionRegistry sessionRegistry) {
        this.userRepository = userRepository;
        this.roleService = roleService;
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.sessionRegistry = sessionRegistry;
    }

    @Transactional(readOnly = true)
    public List<User> listarTodos() {
        return userRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public List<User> listarAgentes() {
        return userRepository.findByRoleNameAndActiveTrue(RoleService.ROLE_AGENTE_SOPORTE);
    }

    @Transactional(readOnly = true)
    public User obtenerPorUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));
    }

    @Transactional(readOnly = true)
    public User obtenerPorId(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado."));
    }

    @Transactional
    public User crearUsuario(String username, String rawPassword, String identificacion, String email,
                             String nombreCompleto, Long roleId, String operadorUsername) {
        String userLimpio = validarUsername(username);
        String idLimpio = validarCampo(identificacion, "La identificación es obligatoria.", 30);
        String emailLimpio = validarEmail(email);
        String nombreLimpio = validarCampo(nombreCompleto, "El nombre completo es obligatorio.", 120);
        validarPassword(rawPassword);

        if (userRepository.existsByUsername(userLimpio)) {
            throw new IllegalArgumentException("El nombre de usuario ya está registrado.");
        }
        if (userRepository.existsByIdentificacion(idLimpio)) {
            throw new IllegalArgumentException("La identificación ya está registrada.");
        }
        if (userRepository.existsByEmail(emailLimpio)) {
            throw new IllegalArgumentException("El correo electrónico ya está registrado.");
        }

        Role role = roleService.obtenerPorId(roleId);
        String hashedPassword = passwordEncoder.encode(rawPassword);

        User user = new User(userLimpio, hashedPassword, idLimpio, emailLimpio, nombreLimpio, role);
        User guardado = userRepository.save(user);

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Usuario creado: " + userLimpio + " con rol " + role.getName()
        );

        return guardado;
    }

    @Transactional
    public User actualizarUsuario(Long id, String identificacion, String email, String nombreCompleto,
                                  String rawPassword, Long roleId, boolean active, String operadorUsername) {
        User user = obtenerPorId(id);
        String idLimpio = validarCampo(identificacion, "La identificación es obligatoria.", 30);
        String emailLimpio = validarEmail(email);
        String nombreLimpio = validarCampo(nombreCompleto, "El nombre completo es obligatorio.", 120);

        if (!user.getIdentificacion().equalsIgnoreCase(idLimpio) && userRepository.existsByIdentificacion(idLimpio)) {
            throw new IllegalArgumentException("La identificación ya pertenece a otro usuario.");
        }
        if (!user.getEmail().equalsIgnoreCase(emailLimpio) && userRepository.existsByEmail(emailLimpio)) {
            throw new IllegalArgumentException("El correo ya pertenece a otro usuario.");
        }

        Role nuevoRol = roleService.obtenerPorId(roleId);
        Role rolAnterior = user.getRole();

        if (user.getUsername().equals(operadorUsername) && !active) {
            throw new IllegalStateException("No puede desactivar su propia cuenta.");
        }
        if (RoleService.ROLE_SUPERADMIN.equals(rolAnterior.getName())
                && (!RoleService.ROLE_SUPERADMIN.equals(nuevoRol.getName()) || !active)
                && userRepository.countByRoleNameAndActiveTrue(RoleService.ROLE_SUPERADMIN) <= 1) {
            throw new IllegalStateException("Debe existir al menos un Super Administrador activo en el sistema.");
        }

        user.setIdentificacion(idLimpio);
        user.setEmail(emailLimpio);
        user.setNombreCompleto(nombreLimpio);
        user.setRole(nuevoRol);
        user.setActive(active);

        if (rawPassword != null && !rawPassword.isBlank()) {
            validarPassword(rawPassword);
            user.setPassword(passwordEncoder.encode(rawPassword));
        }

        User guardado = userRepository.save(user);

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Usuario actualizado: " + user.getUsername() + " (rol: " + rolAnterior.getName() + " -> " + nuevoRol.getName() + ", activo=" + active + ")"
        );

        if (!active || !rolAnterior.getId().equals(nuevoRol.getId())) {
            SecurityConfig.expirarSesionesDeUsuarios(sessionRegistry, List.of(user.getUsername()));
        }

        return guardado;
    }

    @Transactional
    public void eliminarUsuario(Long id, String operadorUsername) {
        User user = obtenerPorId(id);

        if (user.getUsername().equals(operadorUsername)) {
            throw new IllegalStateException("No puede eliminar su propia cuenta mientras tiene sesión activa.");
        }
        if (RoleService.ROLE_SUPERADMIN.equals(user.getRole().getName())
                && userRepository.countByRoleNameAndActiveTrue(RoleService.ROLE_SUPERADMIN) <= 1) {
            throw new IllegalStateException("No se puede eliminar al único Super Administrador activo.");
        }
        if (ticketRepository.countByCreadoPorOrAgenteAsignado(user, user) > 0
                || commentRepository.countByAutor(user) > 0) {
            throw new IllegalStateException("El usuario tiene tiquetes o comentarios registrados; desactívelo en lugar de eliminarlo.");
        }

        String username = user.getUsername();
        userRepository.delete(user);
        SecurityConfig.expirarSesionesDeUsuarios(sessionRegistry, List.of(username));

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Usuario eliminado: " + username
        );
    }

    private String validarUsername(String username) {
        String limpio = validarCampo(username, "El nombre de usuario es obligatorio.", 50);
        if (!limpio.matches("^[a-zA-Z0-9._-]{3,50}$")) {
            throw new IllegalArgumentException("El usuario debe tener entre 3 y 50 caracteres alfanuméricos, punto o guion.");
        }
        return limpio;
    }

    private String validarEmail(String email) {
        String limpio = validarCampo(email, "El correo electrónico es obligatorio.", 120).toLowerCase();
        if (!EMAIL_PATTERN.matcher(limpio).matches()) {
            throw new IllegalArgumentException("El correo electrónico no tiene un formato válido.");
        }
        return limpio;
    }

    private void validarPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank() || rawPassword.length() < 8 || rawPassword.length() > 72) {
            throw new IllegalArgumentException("La contraseña debe tener entre 8 y 72 caracteres y no estar en blanco.");
        }
        boolean tieneLetra = rawPassword.chars().anyMatch(Character::isLetter);
        boolean tieneNumero = rawPassword.chars().anyMatch(Character::isDigit);
        if (!tieneLetra || !tieneNumero) {
            throw new IllegalArgumentException("La contraseña debe combinar al menos letras y números.");
        }
    }

    private String validarCampo(String valor, String mensajeVacio, int maxLen) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException(mensajeVacio);
        }
        String limpio = valor.trim();
        if (limpio.length() > maxLen) {
            throw new IllegalArgumentException("El campo excede el máximo de " + maxLen + " caracteres.");
        }
        return limpio;
    }
}
