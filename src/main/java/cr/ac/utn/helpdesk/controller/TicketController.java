package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.model.*;
import cr.ac.utn.helpdesk.service.TicketService;
import cr.ac.utn.helpdesk.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final UserService userService;

    public TicketController(TicketService ticketService, UserService userService) {
        this.ticketService = ticketService;
        this.userService = userService;
    }

    @GetMapping
    public String listarTickets(Model model) {
        model.addAttribute("tickets", ticketService.listarTodos());
        return "tickets/list";
    }

    @GetMapping("/new")
    public String nuevoTicketForm(Model model) {
        model.addAttribute("ticket", new Ticket());
        model.addAttribute("modoEdicion", false);
        model.addAttribute("prioridades", TicketPriority.values());
        return "tickets/form";
    }

    @PostMapping("/create")
    public String crearTicket(@RequestParam String solicitante,
                              @RequestParam String asunto,
                              @RequestParam String descripcion,
                              @RequestParam TicketPriority prioridad,
                              @AuthenticationPrincipal UserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            User creador = userService.obtenerPorUsername(userDetails.getUsername());
            Ticket creado = ticketService.crearTiquete(solicitante, asunto, descripcion, prioridad, creador);
            redirectAttributes.addFlashAttribute("successMessage", "Tiquete " + creado.getCodigo() + " creado exitosamente.");
            return "redirect:/tickets/" + creado.getId();
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/tickets/new";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo crear el tiquete. Verifique los datos.");
            return "redirect:/tickets/new";
        }
    }

    @GetMapping("/{id}")
    public String verDetalle(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Ticket ticket = ticketService.obtenerPorId(id);
            model.addAttribute("ticket", ticket);
            model.addAttribute("estados", TicketStatus.values());
            model.addAttribute("agentes", userService.listarAgentes());
            return "tickets/detail";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/tickets";
        }
    }

    @GetMapping("/{id}/edit")
    public String editarTicketForm(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Ticket ticket = ticketService.obtenerPorId(id);
            if (ticket.getEstado() == TicketStatus.CERRADO) {
                redirectAttributes.addFlashAttribute("errorMessage", "Un tiquete cerrado no puede editarse.");
                return "redirect:/tickets/" + id;
            }
            model.addAttribute("ticket", ticket);
            model.addAttribute("modoEdicion", true);
            model.addAttribute("prioridades", TicketPriority.values());
            return "tickets/form";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/tickets";
        }
    }

    @PostMapping("/{id}/edit")
    public String editarTicket(@PathVariable Long id,
                               @RequestParam String solicitante,
                               @RequestParam String asunto,
                               @RequestParam String descripcion,
                               @RequestParam TicketPriority prioridad,
                               @AuthenticationPrincipal UserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            User editor = userService.obtenerPorUsername(userDetails.getUsername());
            ticketService.editarTiquete(id, solicitante, asunto, descripcion, prioridad, editor);
            redirectAttributes.addFlashAttribute("successMessage", "Tiquete actualizado correctamente.");
            return "redirect:/tickets/" + id;
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/tickets/" + id + "/edit";
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo actualizar el tiquete.");
            return "redirect:/tickets/" + id + "/edit";
        }
    }

    @PostMapping("/{id}/delete")
    public String eliminarTicket(@PathVariable Long id,
                                 @AuthenticationPrincipal UserDetails userDetails,
                                 RedirectAttributes redirectAttributes) {
        try {
            User editor = userService.obtenerPorUsername(userDetails.getUsername());
            ticketService.eliminarTiquete(id, editor);
            redirectAttributes.addFlashAttribute("successMessage", "Tiquete eliminado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo eliminar el tiquete.");
        }
        return "redirect:/tickets";
    }

    @PostMapping("/{id}/assign")
    public String asignarAgente(@PathVariable Long id,
                                @RequestParam Long agenteId,
                                @AuthenticationPrincipal UserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            User editor = userService.obtenerPorUsername(userDetails.getUsername());
            ticketService.asignarAgente(id, agenteId, editor);
            redirectAttributes.addFlashAttribute("successMessage", "Agente asignado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo asignar el agente.");
        }
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/{id}/status")
    public String cambiarEstado(@PathVariable Long id,
                                @RequestParam TicketStatus estado,
                                @RequestParam(required = false) String comentarioSolucion,
                                @AuthenticationPrincipal UserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            User usuario = userService.obtenerPorUsername(userDetails.getUsername());
            ticketService.cambiarEstado(id, estado, comentarioSolucion, usuario);
            redirectAttributes.addFlashAttribute("successMessage", "Estado del tiquete actualizado a: " + estado.getLabel());
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo actualizar el estado del tiquete.");
        }
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/{id}/comment")
    public String agregarComentario(@PathVariable Long id,
                                    @RequestParam String contenido,
                                    @AuthenticationPrincipal UserDetails userDetails,
                                    RedirectAttributes redirectAttributes) {
        try {
            User autor = userService.obtenerPorUsername(userDetails.getUsername());
            ticketService.agregarComentario(id, contenido, autor);
            redirectAttributes.addFlashAttribute("successMessage", "Comentario registrado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo registrar el comentario.");
        }
        return "redirect:/tickets/" + id;
    }

    @GetMapping("/report/critical")
    public String reporteCriticos(Model model) {
        model.addAttribute("ticketsCriticos", ticketService.obtenerReporteCriticos());
        return "tickets/report-critical";
    }
}
