package com.ottawa311.web;

import com.ottawa311.db.DataAccessException;
import com.ottawa311.service.AccountService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;

/**
 * Dedicated controller for password recovery token requests and password resets.
 */
@WebServlet("/forgot-password")
public class ForgotPasswordServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final AccountService accountService = new AccountService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (Web.user(req) != null) {
            resp.sendRedirect(req.getContextPath() + "/reports");
            return;
        }

        String statusMessage = null;
        String errorMessage = null;

        String info = req.getParameter("info");
        String error = req.getParameter("error");

        if ("sent".equals(info)) {
            statusMessage = "If the account exists, a recovery token has been printed to the server console.";
        }
        if ("email_input".equals(error)) {
            errorMessage = "Enter a valid email address.";
        }
        if ("reset_invalid".equals(error)) {
            errorMessage = "Invalid or expired recovery token, or password is not 8-128 characters.";
        }
        if ("db".equals(error)) {
            errorMessage = "Database connection error. Please try again.";
        }

        String resetToken = req.getParameter("resetToken");
        req.setAttribute("prefillToken", resetToken != null ? resetToken.trim() : "");
        req.setAttribute("statusMessage", statusMessage);
        req.setAttribute("errorMessage", errorMessage);
        req.setAttribute("pageTitle", "Forgot password");
        req.setAttribute("formToken", Web.token(req));
        req.getRequestDispatcher("/WEB-INF/views/forgot-password.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        if (!Web.validToken(req)) {
            resp.sendError(403, "Invalid form token");
            return;
        }

        String action = req.getParameter("action");
        try {
            if ("request_token".equals(action)) {
                String email = req.getParameter("email");
                if (email == null || email.trim().isEmpty() || email.trim().length() > 254
                        || !email.trim().matches(EMAIL_REGEX)) {
                    resp.sendRedirect(req.getContextPath() + "/forgot-password?error=email_input");
                    return;
                }
                accountService.initiatePasswordRecovery(email, req.getRequestURL().toString());
                resp.sendRedirect(req.getContextPath() + "/forgot-password?info=sent");
                return;
            }

            if ("reset".equals(action)) {
                String token = req.getParameter("token");
                String newPass = req.getParameter("newPassword");
                if (token == null || token.trim().isEmpty()
                        || newPass == null || newPass.length() < 8 || newPass.length() > 128) {
                    resp.sendRedirect(req.getContextPath() + "/forgot-password?error=reset_invalid");
                    return;
                }
                boolean updated = accountService.resetPassword(token.trim(), newPass);
                if (!updated) {
                    resp.sendRedirect(req.getContextPath() + "/forgot-password?error=reset_invalid");
                    return;
                }
                resp.sendRedirect(req.getContextPath() + "/auth?info=password_updated");
                return;
            }

            resp.sendError(400);
        } catch (DataAccessException e) {
            log("Forgot password error", e);
            resp.sendRedirect(req.getContextPath() + "/forgot-password?error=db");
        }
    }
}