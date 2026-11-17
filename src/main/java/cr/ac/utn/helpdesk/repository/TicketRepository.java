package cr.ac.utn.helpdesk.repository;

import cr.ac.utn.helpdesk.model.Ticket;
import cr.ac.utn.helpdesk.model.TicketPriority;
import cr.ac.utn.helpdesk.model.TicketStatus;
import cr.ac.utn.helpdesk.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findByCodigo(String codigo);
    List<Ticket> findAllByOrderByFechaCreacionDesc();
    long countByAgenteAsignadoAndEstado(User agenteAsignado, TicketStatus estado);
    List<Ticket> findByPrioridadInAndEstadoNotInOrderByFechaCreacionDesc(
            List<TicketPriority> prioridades, List<TicketStatus> estados);
    long countByEstado(TicketStatus estado);
    long countByCreadoPorOrAgenteAsignado(User creadoPor, User agenteAsignado);
}
