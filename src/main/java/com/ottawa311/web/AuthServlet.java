package com.ottawa311.web;


import com.ottawa311.db.UserDAO;
import com.ottawa311.db.UserDAO.Account;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.IOException;
import java.util.Locale;

/** PR0001: registration, login, logout and sessions. Authentication adapter is temporary. */


@WebServlet("/auth")
public class AuthServlet extends HttpServlet {
	
	private final UserDAO userDAO = new UserDAO();
	
	/**
	 * 
	 */
	private static final long serialVersionUID = 1L;

	// Show the sign-in and registration form.
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if(Web.user(req) != null) {
            resp.sendRedirect(req.getContextPath()+"/reports");
            return;
        }
        String error = req.getParameter("error");
        String errorMessage = null;
        if ("invalid".equals(error)) errorMessage = "Invalid email or password.";
        if ("exists".equals(error)) errorMessage = "That email is already registered.";
        if ("input".equals(error)) errorMessage = "Enter a valid email and a password between 8 and 128 characters.";
        if ("db".equals(error)) errorMessage = "Database connection error. Please try again.";
        req.setAttribute("errorMessage", errorMessage);
        req.setAttribute("pageTitle", "Sign in or register");
        req.setAttribute("formToken", Web.token(req));
        req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
    }
    
    // Process sign-in, registration, or logout.
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        if(!Web.validToken(req)) {
            resp.sendError(403,"Invalid form token");
            return;
        }
        String mode=req.getParameter("mode");
        if("logout".equals(mode)) {
            HttpSession s=req.getSession(false);
            if(s!=null)s.invalidate();
            resp.sendRedirect(req.getContextPath()+"/auth");
            return;
        }
        if(!"login".equals(mode)&&!"register".equals(mode)) {
            resp.sendError(400);
            return;
        }
        String email=req.getParameter("email"),pass=req.getParameter("password");
        if(email==null||!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")||email.length()>254||pass==null||pass.length()<8||pass.length()>128) {
            resp.sendRedirect(req.getContextPath()+"/auth?error=input");
            return;
        }
        email=email.trim().toLowerCase(Locale.ROOT);
        
        
        
        try {
        	if("register".equals(mode)&&!userDAO.register(email,pass)) {
                resp.sendRedirect(req.getContextPath()+"/auth?error=exists");
                return;
            }
        	Account a=userDAO.authenticate(email,pass);
            if(a==null) {
                resp.sendRedirect(req.getContextPath()+"/auth?error=invalid");
                return;
            }
            HttpSession old=req.getSession(false);
            if(old!=null)old.invalidate();
            HttpSession session=req.getSession(true);
            session.setAttribute("account",a);
            session.setMaxInactiveInterval(30*60);
            Web.token(req);
            resp.sendRedirect(req.getContextPath()+"/reports");
        } catch (RuntimeException e) {
            e.printStackTrace();
            resp.sendRedirect(req.getContextPath()+"/auth?error=db");
        }        
        
    }

}