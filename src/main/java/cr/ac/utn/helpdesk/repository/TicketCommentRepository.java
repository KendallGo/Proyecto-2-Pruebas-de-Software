package cr.ac.utn.helpdesk.repository;

import cr.ac.utn.helpdesk.model.Ticket;
import cr.ac.utn.helpdesk.model.TicketComment;
import cr.ac.utn.helpdesk.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {
    List<TicketComment> findByTicketOrderByFechaCreacionAsc(Ticket ticket);
    long countByAutor(User autor);
}
