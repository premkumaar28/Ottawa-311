package com.ottawa311.web;


import com.ottawa311.db.DataAccessException;
import com.ottawa311.db.UserDAO;
import com.ottawa311.db.UserDAO.Account;
import com.ottawa311.service.AccountService;
import com.ottawa311.service.AccountService.LoginResult;
import com.ottawa311.service.AccountService.LoginStatus;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.Locale;

/** PR0001: registration, login, logout and sessions. Authentication adapter is temporary. */


@WebServlet("/auth")
public class AuthServlet extends HttpServlet {
	
	//private final UserDAO userDAO = new UserDAO();
	
	private static final long serialVersionUID = 1L;
    private static final String EMAIL_REGEX = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private final AccountService accountService = new AccountService();

	// Show the sign-in and registration form.
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (Web.user(req) != null) {
            resp.sendRedirect(req.getContextPath() + "/reports");
            return;
        }

        String statusMessage = null;
        String errorMessage = null;
        boolean requireVerificationToken = "1".equals(req.getParameter("verifyPrompt"));

        String verifyTokenParam = req.getParameter("verifyToken");
        if (verifyTokenParam != null && !verifyTokenParam.trim().isEmpty()) {
            try {
                if (accountService.verifyEmailToken(verifyTokenParam)) {
                    statusMessage = "Email verified. Sign in with your email and password.";
                } else {
                    errorMessage = "Invalid or already-used verification token.";
                }
            } catch (DataAccessException e) {
                log("Email verification error", e);
                errorMessage = "Database connection error. Please try again.";
            }
        }

        String error = req.getParameter("error");
        String info = req.getParameter("info");

        if ("invalid".equals(error)) errorMessage = "Invalid email or password.";
        if ("exists".equals(error)) errorMessage = "Email already registered.";
        if ("input".equals(error)) errorMessage = "Enter a valid email and a password between 8 and 128 characters.";
        if ("verify_failed".equals(error)) {
            errorMessage = "Email is not verified yet. Enter the verification token from the server console to sign in.";
            requireVerificationToken = true;
        }
        if ("db".equals(error)) errorMessage = "Database connection error. Please try again.";

        if ("registered".equals(info)) {
            statusMessage = "Registration complete. A verification token was printed to the server console—enter it when you sign in.";
            requireVerificationToken = true;
        } else if ("password_updated".equals(info)) {
            statusMessage = "Password reset complete. Sign in with your new password.";
        }

        String prefillEmail = req.getParameter("email");
        req.setAttribute("prefillEmail", prefillEmail != null ? prefillEmail : "");
        req.setAttribute("requireVerificationToken", requireVerificationToken);
        req.setAttribute("errorMessage", errorMessage);
        req.setAttribute("statusMessage", statusMessage);
        req.setAttribute("pageTitle", "Sign in or register");
        req.setAttribute("formToken", Web.token(req));
        req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
    }
    
    // Process sign-in, registration, or logout.
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        if (!Web.validToken(req)) {
            resp.sendError(403, "Invalid form token");
            return;
        }

        String mode = req.getParameter("mode");
        if ("logout".equals(mode)) {
            HttpSession session = req.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            resp.sendRedirect(req.getContextPath() + "/auth");
            return;
        }

        if (!"login".equals(mode) && !"register".equals(mode)) {
            resp.sendError(400);
            return;
        }

        String email = req.getParameter("email");
        String pass = req.getParameter("password");
        if (!isValidEmail(email) || !isValidPassword(pass)) {
            resp.sendRedirect(req.getContextPath() + "/auth?error=input");
            return;
        }

        try {
            if ("register".equals(mode)) {
                boolean created = accountService.registerResident(email, pass, req.getRequestURL().toString());
                if (!created) {
                    resp.sendRedirect(req.getContextPath() + "/auth?error=exists");
                    return;
                }
                resp.sendRedirect(req.getContextPath() + "/auth?info=registered");
                return;
            }

            String verificationToken = req.getParameter("verificationToken");
            LoginResult result = accountService.login(email, pass, verificationToken, req.getRequestURL().toString());
            if (result.status == LoginStatus.INVALID_CREDENTIALS) {
                resp.sendRedirect(req.getContextPath() + "/auth?error=invalid");
                return;
            }
            if (result.status == LoginStatus.UNVERIFIED_EMAIL) {
                resp.sendRedirect(req.getContextPath() + "/auth?error=verify_failed");
                return;
            }

            Account account = result.account;
            HttpSession oldSession = req.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = req.getSession(true);
            session.setAttribute("account", account);
            session.setMaxInactiveInterval(30 * 60);
            Web.token(req);
            resp.sendRedirect(req.getContextPath() + "/reports");
        } catch (DataAccessException e) {
            log("Authentication/registration failed", e);
            resp.sendRedirect(req.getContextPath() + "/auth?error=db");
        }
    }

    private static boolean isValidEmail(String email) {
        if (email == null) return false;
        String trimmed = email.trim();
        return !trimmed.isEmpty() && trimmed.length() <= 254 && trimmed.matches(EMAIL_REGEX);
    }

    private static boolean isValidPassword(String pass) {
        return pass != null && pass.length() >= 8 && pass.length() <= 128;
    }

}