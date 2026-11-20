package cr.ac.utn.helpdesk.controller;

import cr.ac.utn.helpdesk.model.Permission;
import cr.ac.utn.helpdesk.model.Role;
import cr.ac.utn.helpdesk.service.RoleService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
@RequestMapping("/admin/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public String listarRoles(Model model) {
        List<Role> roles = roleService.listarTodos();
        Map<Long, Long> usuariosPorRol = new HashMap<>();
        for (Role r : roles) {
            usuariosPorRol.put(r.getId(), roleService.contarUsuariosPorRol(r));
        }

        model.addAttribute("roles", roles);
        model.addAttribute("usuariosPorRol", usuariosPorRol);
        model.addAttribute("todosLosPermisos", Permission.values());
        return "admin/roles";
    }

    @PostMapping("/create")
    public String crearRol(@RequestParam String name,
                           @RequestParam String descripcion,
                           @RequestParam(required = false) Set<Permission> permissions,
                           @AuthenticationPrincipal UserDetails userDetails,
                           RedirectAttributes redirectAttributes) {
        try {
            roleService.crearRol(name, descripcion, permissions, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Rol creado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo crear el rol.");
        }
        return "redirect:/admin/roles";
    }

    @PostMapping("/{id}/edit")
    public String editarRol(@PathVariable Long id,
                            @RequestParam String name,
                            @RequestParam String descripcion,
                            @RequestParam(required = false) Set<Permission> permissions,
                            @AuthenticationPrincipal UserDetails userDetails,
                            RedirectAttributes redirectAttributes) {
        try {
            roleService.actualizarRol(id, name, descripcion, permissions, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Rol y permisos actualizados correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo actualizar el rol.");
        }
        return "redirect:/admin/roles";
    }

    @PostMapping("/{id}/delete")
    public String eliminarRol(@PathVariable Long id,
                              @AuthenticationPrincipal UserDetails userDetails,
                              RedirectAttributes redirectAttributes) {
        try {
            roleService.eliminarRol(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("successMessage", "Rol eliminado correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "No se pudo eliminar el rol.");
        }
        return "redirect:/admin/roles";
    }
}
