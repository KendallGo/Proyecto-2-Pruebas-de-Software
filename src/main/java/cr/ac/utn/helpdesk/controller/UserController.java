package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.service.RoleService;
import cr.ac.utn.helpdesk.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/users")
public class UserController {

    private final UserService userService;
    private final RoleService roleService;

    public UserController(UserService userService, RoleService roleService) {
        this.userService = userService;
        this.roleService = roleService;
    }

    @GetMapping
    public String listarUsuarios(Model model) {
        model.addAttribute("usuarios", userService.listarTodos());
        model.addAttribute("roles", roleService.listarTodos());
        return "admin/users";
    }

    @PostMapping("/create")
    public String crearUsuario(@RequestParam String username,
                               @RequestParam String password,
                               @RequestParam String identificacion,
                               @RequestParam String email,
                               @RequestParam String nombreCompleto,
                               @RequestParam Long roleId,
                               @AuthenticationPrincipal UserDetails userDetails,
                               RedirectAttributes redirectAttributes) {
        try {
            userService.crearUsuario(
                    username,
                    password,
                    identificacion,
                    email,
                    nombreCompleto,
                    roleId,
                    userDetails.getUsername()
            );
            redirectAttributes.addFlashAttribute("successMessage", "Usuario creado exitosamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo crear el usuario. Verifique los datos.");
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/edit")
    public String editarUsuario(@PathVariable Long id,
                                @RequestParam String identificacion,
                                @RequestParam String email,
                                @RequestParam String nombreCompleto,
                                @RequestParam(required = false) String password,
                                @RequestParam Long roleId,
                                @RequestParam(defaultValue = "false") boolean active,
                                @AuthenticationPrincipal UserDetails userDetails,
                                RedirectAttributes redirectAttributes) {
        try {
            userService.actualizarUsuario(
                    id,
                    identificacion,
                    email,
                    nombreCompleto,
                    password,
                    roleId,
                    active,
                    userDetails.getUsername()
            );
            redirectAttributes.addFlashAttribute("successMessage", "Usuario actualizado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo actualizar el usuario.");
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/{id}/delete")
    public String eliminarUsuario(@PathVariable Long id,
                                  @AuthenticationPrincipal UserDetails userDetails,
                                  RedirectAttributes redirectAttributes) {
        try {
            userService.eliminarUsuario(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Usuario eliminado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo eliminar el usuario.");
        }
        return "redirect:/admin/users";
    }
}
