package cr.ac.utn.helpdesk.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class CustomErrorController implements ErrorController {

    @RequestMapping("/error")
    public String handleError(HttpServletRequest request, Model model) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);

        if (status != null) {
            int statusCode = Integer.parseInt(status.toString());

            if (statusCode == HttpStatus.FORBIDDEN.value()) {
                return "error/403";
            } else if (statusCode == HttpStatus.BAD_REQUEST.value()) {
                model.addAttribute("errorCode", "400");
                model.addAttribute("errorMessage", "Los datos de la solicitud no son válidos.");
                return "error/error";
            } else if (statusCode == HttpStatus.NOT_FOUND.value()) {
                model.addAttribute("errorCode", "404");
                model.addAttribute("errorMessage", "El recurso o página solicitada no existe.");
                return "error/error";
            } else if (statusCode == HttpStatus.METHOD_NOT_ALLOWED.value()) {
                model.addAttribute("errorCode", "405");
                model.addAttribute("errorMessage", "Método HTTP no permitido para esta operación.");
                return "error/error";
            }
        }

        model.addAttribute("errorCode", "500");
        model.addAttribute("errorMessage", "Ocurrió un error al procesar la solicitud.");
        return "error/error";
    }
}
