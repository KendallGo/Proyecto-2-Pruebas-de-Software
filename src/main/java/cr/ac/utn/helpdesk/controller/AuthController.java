package cr.ac.utn.helpdesk.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AuthController {

    @GetMapping("/")
    public String index() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login(@RequestParam(value = "error", required = false) String error,
                        @RequestParam(value = "logout", required = false) String logout,
                        @RequestParam(value = "expired", required = false) String expired,
                        @RequestParam(value = "locked", required = false) String locked,
                        Model model) {
        if (error != null) {
            model.addAttribute("errorMessage", "Credenciales incorrectas o usuario deshabilitado.");
        }
        if (locked != null) {
            model.addAttribute("errorMessage", "Demasiados intentos fallidos. Espere 60 segundos antes de volver a intentar.");
        }
        if (logout != null) {
            model.addAttribute("infoMessage", "Sesión cerrada correctamente.");
        }
        if (expired != null) {
            model.addAttribute("warningMessage", "La sesión expiró por inactividad. Por favor inicie sesión nuevamente.");
        }
        return "login";
    }

    @RequestMapping("/access-denied")
    public String accessDenied() {
        return "error/403";
    }
}
