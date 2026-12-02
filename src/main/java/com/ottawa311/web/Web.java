package com.ottawa311.web;

import com.ottawa311.db.UserDAO.Account;
import javax.servlet.http.*;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.*;


public final class Web {
	
	 private Web() {
	 }
	 
	 private static final SecureRandom RANDOM = new SecureRandom();
	 
	// Escape user-provided text before displaying it in HTML.
	 public static String esc(String s) {
	  if(s == null) return "";
	  return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
	 }
	 
	 static Account user(HttpServletRequest req) {
	        HttpSession s = req.getSession(false);
	        return s == null?null:(Account)s.getAttribute("account");
	 }
	 
	// Check that a user is logged in and has an allowed role.
	static boolean require(HttpServletRequest req,HttpServletResponse resp,String...roles)throws IOException {
		Account a = user(req);
	    if(a == null) {
	        resp.sendRedirect(req.getContextPath()+"/auth");
	        return false;
	    }
	    for(String role:roles)if(role.equals(a.role))return true;
	     resp.sendError(403,"Access denied");
	     return false;
	   }
	
	static String token(HttpServletRequest req) {
        HttpSession s = req.getSession(true);
        String t = (String)s.getAttribute("csrf");
        if(t == null) {
            byte[] b = new byte[24];
            RANDOM.nextBytes(b);
            t = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            s.setAttribute("csrf",t);
        }
        return t;
    }
	
    static boolean validToken(HttpServletRequest req) {
	        HttpSession s = req.getSession(false);
	        if(s == null)return false;
	        String expected = (String)s.getAttribute("csrf"),given=req.getParameter("csrf");
	        return expected != null&&given!=null&&java.security.MessageDigest.isEqual(expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),given.getBytes(java.nio.charset.StandardCharsets.UTF_8));
	    }
}
