package cr.ac.utn.helpdesk.service;

import cr.ac.utn.helpdesk.model.*;
import cr.ac.utn.helpdesk.repository.TicketCommentRepository;
import cr.ac.utn.helpdesk.repository.TicketRepository;
import cr.ac.utn.helpdesk.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketCommentRepository commentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public TicketService(TicketRepository ticketRepository,
                         TicketCommentRepository commentRepository,
                         UserRepository userRepository,
                         AuditService auditService) {
        this.ticketRepository = ticketRepository;
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Ticket> listarTodos() {
        return ticketRepository.findAllByOrderByFechaCreacionDesc();
    }

    @Transactional(readOnly = true)
    public Ticket obtenerPorId(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Tiquete no encontrado."));
    }

    @Transactional
    public Ticket crearTiquete(String solicitante, String asunto, String descripcion, TicketPriority prioridad, User creador) {
        String solLimpio = validarCampo(solicitante, "El solicitante es obligatorio.", 120);
        String asuntoLimpio = validarCampo(asunto, "El asunto es obligatorio.", 180);
        String descLimpia = validarCampo(descripcion, "La descripción es obligatoria.", 2000);
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria.");
        }

        Ticket ticket = new Ticket();
        ticket.setCodigo("TCK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ticket.setSolicitante(solLimpio);
        ticket.setAsunto(asuntoLimpio);
        ticket.setDescripcion(descLimpia);
        ticket.setPrioridad(prioridad);
        ticket.setEstado(TicketStatus.ABIERTO);
        ticket.setCreadoPor(creador);
        ticket.setUltimoCambioPor(creador != null ? creador.getUsername() : "sistema");

        Ticket guardado = ticketRepository.save(ticket);
        auditService.registrarEvento(
                AuditEventType.TICKET_STATUS_CHANGE,
                creador != null ? creador.getUsername() : "SYSTEM",
                "Tiquete creado: " + guardado.getCodigo() + " (prioridad " + prioridad.name() + ")"
        );
        return guardado;
    }

    @Transactional
    public Ticket editarTiquete(Long ticketId, String solicitante, String asunto, String descripcion,
                                TicketPriority prioridad, User editor) {
        Ticket ticket = obtenerPorId(ticketId);
        validarNoCerrado(ticket);

        ticket.setSolicitante(validarCampo(solicitante, "El solicitante es obligatorio.", 120));
        ticket.setAsunto(validarCampo(asunto, "El asunto es obligatorio.", 180));
        ticket.setDescripcion(validarCampo(descripcion, "La descripción es obligatoria.", 2000));
        if (prioridad == null) {
            throw new IllegalArgumentException("La prioridad es obligatoria.");
        }
        ticket.setPrioridad(prioridad);
        ticket.setUltimoCambioPor(editor.getUsername());

        Ticket guardado = ticketRepository.save(ticket);
        auditService.registrarEvento(
                AuditEventType.TICKET_STATUS_CHANGE,
                editor.getUsername(),
                "Tiquete editado: " + guardado.getCodigo()
        );
        return guardado;
    }

    @Transactional
    public void eliminarTiquete(Long ticketId, User editor) {
        Ticket ticket = obtenerPorId(ticketId);
        validarNoCerrado(ticket);
        String codigo = ticket.getCodigo();
        ticketRepository.delete(ticket);

        auditService.registrarEvento(
                AuditEventType.TICKET_STATUS_CHANGE,
                editor.getUsername(),
                "Tiquete eliminado: " + codigo
        );
    }

    @Transactional
    public Ticket asignarAgente(Long ticketId, Long agenteId, User editor) {
        Ticket ticket = obtenerPorId(ticketId);
        validarNoCerrado(ticket);

        User agente = userRepository.findById(agenteId)
                .orElseThrow(() -> new IllegalArgumentException("Agente no encontrado."));

        if (!agente.isActive()) {
            throw new IllegalArgumentException("No se puede asignar un agente inactivo.");
        }
        String nombreRol = agente.getRole().getName();
        if (!RoleService.ROLE_AGENTE_SOPORTE.equals(nombreRol) && !RoleService.ROLE_SUPERADMIN.equals(nombreRol)) {
            throw new IllegalArgumentException("Solo se pueden asignar tiquetes a usuarios con rol Agente de Soporte.");
        }

        // Si el tiquete ya está En proceso y cambia de agente, validar límite de 5 en proceso
        boolean cambiaAgente = ticket.getAgenteAsignado() == null
                || !ticket.getAgenteAsignado().getId().equals(agente.getId());
        if (ticket.getEstado() == TicketStatus.EN_PROCESO && cambiaAgente) {
            long enProceso = ticketRepository.countByAgenteAsignadoAndEstado(agente, TicketStatus.EN_PROCESO);
            if (enProceso >= 5) {
                throw new IllegalStateException("El agente " + agente.getUsername() + " ya tiene 5 tiquetes en proceso.");
            }
        }

        ticket.setAgenteAsignado(agente);
        ticket.setUltimoCambioPor(editor.getUsername());
        Ticket guardado = ticketRepository.save(ticket);

        auditService.registrarEvento(
                AuditEventType.TICKET_STATUS_CHANGE,
                editor.getUsername(),
                "Tiquete " + ticket.getCodigo() + " asignado a " + agente.getUsername()
        );

        return guardado;
    }

    @Transactional
    public Ticket cambiarEstado(Long ticketId, TicketStatus nuevoEstado, String comentarioSolucion, User usuario) {
        Ticket ticket = obtenerPorId(ticketId);
        validarNoCerrado(ticket);

        if (nuevoEstado == null) {
            throw new IllegalArgumentException("El nuevo estado es obligatorio.");
        }

        TicketStatus estadoActual = ticket.getEstado();
        validarTransicion(estadoActual, nuevoEstado);

        if (nuevoEstado == TicketStatus.EN_PROCESO) {
            User agente = ticket.getAgenteAsignado();
            if (agente == null) {
                ticket.setAgenteAsignado(usuario);
                agente = usuario;
            }
            long tiquetesEnProceso = ticketRepository.countByAgenteAsignadoAndEstado(agente, TicketStatus.EN_PROCESO);
            if (tiquetesEnProceso >= 5) {
                throw new IllegalStateException("El agente " + agente.getUsername() + " ya alcanzó el límite de 5 tiquetes en proceso.");
            }
        }

        if (nuevoEstado == TicketStatus.RESUELTO) {
            if (comentarioSolucion == null || comentarioSolucion.trim().isEmpty()) {
                throw new IllegalArgumentException("Para resolver un tiquete debe ingresar un comentario de solución.");
            }
            String solTrim = validarCampo(comentarioSolucion, "El comentario de solución es obligatorio.", 1500);
            TicketComment comment = new TicketComment(ticket, usuario, "[SOLUCIÓN]: " + solTrim, true);
            commentRepository.save(comment);
        } else {
            TicketComment estadoComment = new TicketComment(
                    ticket,
                    usuario,
                    "[ESTADO]: " + estadoActual.getLabel() + " -> " + nuevoEstado.getLabel(),
                    false
            );
            commentRepository.save(estadoComment);
        }

        if (nuevoEstado == TicketStatus.CERRADO) {
            ticket.setFechaCierre(LocalDateTime.now());
        }

        ticket.setEstado(nuevoEstado);
        ticket.setUltimoCambioPor(usuario.getUsername());
        Ticket guardado = ticketRepository.save(ticket);

        auditService.registrarEvento(
                AuditEventType.TICKET_STATUS_CHANGE,
                usuario.getUsername(),
                "Tiquete " + ticket.getCodigo() + " cambió de " + estadoActual + " a " + nuevoEstado
        );

        return guardado;
    }

    @Transactional
    public TicketComment agregarComentario(Long ticketId, String contenido, User autor) {
        Ticket ticket = obtenerPorId(ticketId);
        validarNoCerrado(ticket);

        String limpio = validarCampo(contenido, "El comentario no puede estar vacío.", 1500);
        TicketComment comment = new TicketComment(ticket, autor, limpio, false);
        ticket.setUltimoCambioPor(autor.getUsername());
        ticketRepository.save(ticket);
        return commentRepository.save(comment);
    }

    @Transactional(readOnly = true)
    public List<Ticket> obtenerReporteCriticos() {
        return ticketRepository.findByPrioridadInAndEstadoNotInOrderByFechaCreacionDesc(
                List.of(TicketPriority.ALTA, TicketPriority.CRITICA),
                List.of(TicketStatus.RESUELTO, TicketStatus.CERRADO)
        );
    }

    private void validarNoCerrado(Ticket ticket) {
        if (ticket.getEstado() == TicketStatus.CERRADO) {
            throw new IllegalStateException("El tiquete " + ticket.getCodigo() + " está cerrado y no se puede reabrir ni modificar.");
        }
    }

    private void validarTransicion(TicketStatus actual, TicketStatus destino) {
        boolean valida = (actual == TicketStatus.ABIERTO && destino == TicketStatus.EN_PROCESO)
                || (actual == TicketStatus.EN_PROCESO && destino == TicketStatus.RESUELTO)
                || (actual == TicketStatus.RESUELTO && destino == TicketStatus.CERRADO);
        if (!valida) {
            throw new IllegalStateException("Transición de estado no permitida: " + actual.getLabel() + " -> " + destino.getLabel() + ".");
        }
    }

    private String validarCampo(String valor, String mensajeVacio, int maxLen) {
        if (valor == null || valor.trim().isEmpty()) {
            throw new IllegalArgumentException(mensajeVacio);
        }
        String limpio = valor.trim();
        if (limpio.length() > maxLen) {
            throw new IllegalArgumentException("El texto excede el límite de " + maxLen + " caracteres.");
        }
        return limpio;
    }
}
