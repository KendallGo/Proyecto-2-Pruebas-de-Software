package cr.ac.utn.helpdesk.service;

import cr.ac.utn.helpdesk.model.AuditEventType;
import cr.ac.utn.helpdesk.model.Permission;
import cr.ac.utn.helpdesk.model.Role;
import cr.ac.utn.helpdesk.model.User;
import cr.ac.utn.helpdesk.repository.RoleRepository;
import cr.ac.utn.helpdesk.repository.UserRepository;
import cr.ac.utn.helpdesk.security.SecurityConfig;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
public class RoleService {

    public static final String ROLE_SUPERADMIN = "ROLE_SUPERADMIN";
    public static final String ROLE_AUDITOR = "ROLE_AUDITOR";
    public static final String ROLE_AGENTE_SOPORTE = "ROLE_AGENTE_SOPORTE";

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final SessionRegistry sessionRegistry;

    public RoleService(RoleRepository roleRepository,
                       UserRepository userRepository,
                       AuditService auditService,
                       SessionRegistry sessionRegistry) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.sessionRegistry = sessionRegistry;
    }

    @Transactional(readOnly = true)
    public List<Role> listarTodos() {
        return roleRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public Role obtenerPorId(Long id) {
        return roleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Rol no encontrado."));
    }

    @Transactional(readOnly = true)
    public Role obtenerPorNombre(String name) {
        return roleRepository.findByName(name)
                .orElseThrow(() -> new IllegalArgumentException("Rol no encontrado: " + name));
    }

    @Transactional
    public Role crearRol(String rawName, String descripcion, Set<Permission> permissions, String operadorUsername) {
        String nombreNormalizado = normalizarNombreRol(rawName);
        String descLimpia = validarTexto(descripcion, "La descripción del rol es obligatoria.", 100);

        if (roleRepository.existsByName(nombreNormalizado)) {
            throw new IllegalArgumentException("Ya existe un rol con el código " + nombreNormalizado + ".");
        }

        Role role = new Role(nombreNormalizado, descLimpia, permissions != null ? permissions : Set.of());
        Role guardado = roleRepository.save(role);

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Rol creado: " + guardado.getName() + " con permisos " + guardado.getPermissions()
        );
        return guardado;
    }

    @Transactional
    public Role actualizarRol(Long id, String rawName, String descripcion, Set<Permission> permissions, String operadorUsername) {
        Role role = obtenerPorId(id);
        String descLimpia = validarTexto(descripcion, "La descripción del rol es obligatoria.", 100);

        if (!esRolBaseDelSistema(role.getName())) {
            String nombreNormalizado = normalizarNombreRol(rawName);
            if (!role.getName().equals(nombreNormalizado) && roleRepository.existsByName(nombreNormalizado)) {
                throw new IllegalArgumentException("Ya existe un rol con el código " + nombreNormalizado + ".");
            }
            role.setName(nombreNormalizado);
        }

        role.setDescripcion(descLimpia);
        if (ROLE_SUPERADMIN.equals(role.getName())) {
            role.setPermissions(EnumSet.allOf(Permission.class));
        } else {
            role.setPermissions(permissions != null ? permissions : Set.of());
        }
        Role guardado = roleRepository.save(role);

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Rol actualizado: " + guardado.getName() + " -> permisos " + guardado.getPermissions()
        );

        List<String> afectados = userRepository.findByRole(guardado).stream()
                .map(User::getUsername)
                .toList();
        SecurityConfig.expirarSesionesDeUsuarios(sessionRegistry, afectados);

        return guardado;
    }

    @Transactional
    public void eliminarRol(Long id, String operadorUsername) {
        Role role = obtenerPorId(id);

        if (esRolBaseDelSistema(role.getName())) {
            throw new IllegalStateException("Los roles base del sistema no pueden ser eliminados.");
        }
        if (userRepository.countByRole(role) > 0) {
            throw new IllegalStateException("No se puede eliminar un rol que tiene usuarios asignados.");
        }

        String nombre = role.getName();
        roleRepository.delete(role);

        auditService.registrarEvento(
                AuditEventType.ROLE_PERMISSION_CHANGE,
                operadorUsername,
                "Rol eliminado: " + nombre
        );
    }

    public long contarUsuariosPorRol(Role role) {
        return userRepository.countByRole(role);
    }

    private boolean esRolBaseDelSistema(String roleName) {
        return ROLE_SUPERADMIN.equals(roleName)
                || ROLE_AUDITOR.equals(roleName)
                || ROLE_AGENTE_SOPORTE.equals(roleName);
    }

    private String normalizarNombreRol(String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) {
            throw new IllegalArgumentException("El código del rol es obligatorio.");
        }
        String limpio = rawName.trim().toUpperCase().replace(" ", "_");
        if (!limpio.startsWith("ROLE_")) {
            limpio = "ROLE_" + limpio;
        }
        if (!limpio.matches("^ROLE_[A-Z0-9_]{2,45}$")) {
            throw new IllegalArgumentException("El código del rol solo puede contener letras, números y guiones bajos.");
        }
        return limpio;
    }

    private String validarTexto(String valor, String mensajeVacio, int maxLen) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException(mensajeVacio);
        }
        String limpio = valor.trim();
        if (limpio.length() > maxLen) {
            throw new IllegalArgumentException("El texto excede el máximo de " + maxLen + " caracteres.");
        }
        return limpio;
    }
}
