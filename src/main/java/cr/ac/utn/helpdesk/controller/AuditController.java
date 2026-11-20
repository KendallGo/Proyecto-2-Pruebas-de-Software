package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.service.AuditService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public String verAuditoria(Model model) {
        model.addAttribute("logs", auditService.obtenerRegistrosRecientes());
        return "admin/audit";
    }
}
