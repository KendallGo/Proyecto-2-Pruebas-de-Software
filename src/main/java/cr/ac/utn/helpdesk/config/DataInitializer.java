package cr.ac.utn.helpdesk.config;

import cr.ac.utn.helpdesk.model.*;
import cr.ac.utn.helpdesk.repository.RoleRepository;
import cr.ac.utn.helpdesk.repository.TicketCommentRepository;
import cr.ac.utn.helpdesk.repository.TicketRepository;
import cr.ac.utn.helpdesk.repository.UserRepository;
import cr.ac.utn.helpdesk.service.RoleService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final TicketCommentRepository commentRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(RoleRepository roleRepository,
                           UserRepository userRepository,
                           TicketRepository ticketRepository,
                           TicketCommentRepository commentRepository,
                           PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (roleRepository.count() > 0 || userRepository.count() > 0) {
            return;
        }

        Role superadminRole = roleRepository.save(new Role(
                RoleService.ROLE_SUPERADMIN,
                "Super Administrador",
                Set.of(Permission.TICKET_CREATE, Permission.TICKET_EDIT, Permission.TICKET_DELETE, Permission.VIEW_REPORTS)
        ));

        Role auditorRole = roleRepository.save(new Role(
                RoleService.ROLE_AUDITOR,
                "Auditor",
                Set.of()
        ));

        Role agenteRole = roleRepository.save(new Role(
                RoleService.ROLE_AGENTE_SOPORTE,
                "Agente de Soporte",
                Set.of(Permission.TICKET_CREATE, Permission.TICKET_EDIT, Permission.TICKET_DELETE, Permission.VIEW_REPORTS)
        ));

        User superadmin = new User(
                "superadmin",
                passwordEncoder.encode("Admin123!"),
                "1-0001-0001",
                "admin@helpdesk.utn.ac.cr",
                "Administrador General",
                superadminRole
        );

        User auditor = new User(
                "auditor",
                passwordEncoder.encode("Auditor123!"),
                "1-0002-0002",
                "auditor@helpdesk.utn.ac.cr",
                "Auditor de Seguridad",
                auditorRole
        );

        User agente1 = new User(
                "agente1",
                passwordEncoder.encode("Agente123!"),
                "1-0003-0003",
                "soporte@helpdesk.utn.ac.cr",
                "Carlos Soporte Técnico",
                agenteRole
        );

        userRepository.save(superadmin);
        userRepository.save(auditor);
        userRepository.save(agente1);

        Ticket t1 = new Ticket();
        t1.setCodigo("TCK-CRIT01");
        t1.setSolicitante("María López (Finanzas)");
        t1.setAsunto("Falla crítica en servidor de base de datos contable");
        t1.setDescripcion("El servicio PostgreSQL no responde a peticiones. Se sospecha saturación de conexiones.");
        t1.setPrioridad(TicketPriority.CRITICA);
        t1.setEstado(TicketStatus.ABIERTO);
        t1.setCreadoPor(superadmin);
        t1.setUltimoCambioPor(superadmin.getUsername());

        Ticket t2 = new Ticket();
        t2.setCodigo("TCK-ALT002");
        t2.setSolicitante("Pedro Gómez (Recursos Humanos)");
        t2.setAsunto("Error en sincronización de nómina y accesos biométricos");
        t2.setDescripcion("El sistema biométrico no valida ingresos de personal nuevo.");
        t2.setPrioridad(TicketPriority.ALTA);
        t2.setEstado(TicketStatus.EN_PROCESO);
        t2.setAgenteAsignado(agente1);
        t2.setCreadoPor(agente1);
        t2.setUltimoCambioPor(agente1.getUsername());

        Ticket t3 = new Ticket();
        t3.setCodigo("TCK-MED003");
        t3.setSolicitante("Lucía Ramírez (Admisiones)");
        t3.setAsunto("Solicitud de mantenimiento de impresora de carnés");
        t3.setDescripcion("Impresora de tarjetas plásticas requiere calibración.");
        t3.setPrioridad(TicketPriority.MEDIA);
        t3.setEstado(TicketStatus.RESUELTO);
        t3.setAgenteAsignado(agente1);
        t3.setCreadoPor(agente1);
        t3.setUltimoCambioPor(agente1.getUsername());

        ticketRepository.save(t1);
        ticketRepository.save(t2);
        Ticket t3Guardado = ticketRepository.save(t3);

        TicketComment c1 = new TicketComment(t3Guardado, agente1, "[SOLUCIÓN]: Se limpiaron rodillos y se calibró el sensor térmico. Pruebas exitosas.", true);
        commentRepository.save(c1);
    }
}
