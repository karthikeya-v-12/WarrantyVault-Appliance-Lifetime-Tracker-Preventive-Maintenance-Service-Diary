package com.warrantyvault.exception;

import com.warrantyvault.controller.AlertWebController;
import com.warrantyvault.controller.ApplianceWebController;
import com.warrantyvault.controller.AuthController;
import com.warrantyvault.controller.DashboardController;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@Order(Ordered.LOWEST_PRECEDENCE)
@ControllerAdvice(assignableTypes = {
        AuthController.class,
        DashboardController.class,
        ApplianceWebController.class,
        AlertWebController.class
})
public class GlobalWebExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public String handleNotFound(
            ResourceNotFoundException ex,
            Model model,
            HttpServletResponse response
    ) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute("statusCode", HttpStatus.NOT_FOUND.value());
        model.addAttribute("errorTitle", "Resource Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler(UnauthorizedException.class)
    public String handleUnauthorized(
            UnauthorizedException ex,
            Model model,
            HttpServletResponse response
    ) {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        model.addAttribute("statusCode", HttpStatus.UNAUTHORIZED.value());
        model.addAttribute("errorTitle", "Authentication Required");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSize(
            MaxUploadSizeExceededException ex,
            Model model,
            HttpServletResponse response
    ) {
        response.setStatus(HttpStatus.CONTENT_TOO_LARGE.value());
        model.addAttribute("statusCode", HttpStatus.CONTENT_TOO_LARGE.value());
        model.addAttribute("errorTitle", "File Too Large");
        model.addAttribute("errorMessage", "Uploaded receipt image must be 10MB or smaller.");
        return "error";
    }

    @ExceptionHandler(Exception.class)
    public String handleGeneric(
            Exception ex,
            Model model,
            HttpServletResponse response
    ) {
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("statusCode", HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("errorTitle", "Something Went Wrong");
        model.addAttribute("errorMessage", "An unexpected error occurred while processing your request.");
        return "error";
    }
}
