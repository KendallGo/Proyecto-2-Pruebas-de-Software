package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.model.TicketStatus;
import cr.ac.utn.helpdesk.model.User;
import cr.ac.utn.helpdesk.repository.TicketRepository;
import cr.ac.utn.helpdesk.service.TicketService;
import cr.ac.utn.helpdesk.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final TicketRepository ticketRepository;
    private final TicketService ticketService;
    private final UserService userService;

    public DashboardController(TicketRepository ticketRepository, TicketService ticketService, UserService userService) {
        this.ticketRepository = ticketRepository;
        this.ticketService = ticketService;
        this.userService = userService;
    }

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal UserDetails userDetails, Model model) {
        User user = userService.obtenerPorUsername(userDetails.getUsername());
        model.addAttribute("currentUser", user);

        model.addAttribute("totalTickets", ticketRepository.count());
        model.addAttribute("abiertos", ticketRepository.countByEstado(TicketStatus.ABIERTO));
        model.addAttribute("enProceso", ticketRepository.countByEstado(TicketStatus.EN_PROCESO));
        model.addAttribute("resueltos", ticketRepository.countByEstado(TicketStatus.RESUELTO));
        model.addAttribute("cerrados", ticketRepository.countByEstado(TicketStatus.CERRADO));
        model.addAttribute("criticos", ticketService.obtenerReporteCriticos().size());

        return "dashboard";
    }
}
