package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/users")
public class UserDirectoryController {

    private final UserService userService;

    public UserDirectoryController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String listarSoloLectura(Model model) {
        model.addAttribute("usuarios", userService.listarTodos());
        return "users/list";
    }
}
