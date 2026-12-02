package com.ottawa311.web;

import com.ottawa311.db.ReportDAO;
import com.ottawa311.db.ReportDAO.Report;
import com.ottawa311.db.UserDAO.Account;
import com.ottawa311.router.ReportRouter;
import com.ottawa311.service.StatusChangePublisher;

import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.*;
import java.io.*;
import java.sql.SQLException;
import java.util.*;
/**
 * Presentation layer controller handling infrastructure reports.
 * Integrates ReportRouter (Strategy Pattern) for department routing and
 * ResidentNotificationService (Observer Pattern) for async notifications.
 * Implements PR0002, PR0003, PR0005-PR0009, PR0011, PR0012.
 */
@WebServlet("/reports")
@MultipartConfig(maxFileSize=3*1024*1024,maxRequestSize=4*1024*1024)
public class ReportServlet extends HttpServlet {
  
	private final ReportDAO reportDAO = new ReportDAO();
	private static final long serialVersionUID = 1L;
	private static final List<String> STATUSES = Collections.unmodifiableList(
            Arrays.asList("SUBMITTED", "IN_PROGRESS", "RESOLVED"));
    
    private boolean visible(Account a,Report r) {
        return "SUPERVISOR".equals(a.role)||("RESIDENT".equals(a.role)&&r.owner.equals(a.email))||("WORKER".equals(a.role)&&r.department.equals(a.department));
    }
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        if (!Web.require(req, resp, "RESIDENT", "WORKER", "SUPERVISOR")) return;

        Account account = Web.user(req);
        List<Report> visibleReports = new ArrayList<>();
        try {
            for (Report report : reportDAO.list()) {
                if (visible(account, report)) visibleReports.add(report);
            }
        } catch (SQLException exception) {
            log("Unable to load reports", exception);
            req.setAttribute("reportsUnavailable", true);
        }

        String message = req.getParameter("message");
        String feedback = null;
        if ("created".equals(message)) feedback = "Report submitted. Your tracking number appears below.";
        if ("updated".equals(message)) feedback = "Report updated.";
        if ("reassigned".equals(message)) feedback = "Report reassigned.";

        req.setAttribute("pageTitle", "Infrastructure reports");
        req.setAttribute("formToken", Web.token(req));
        req.setAttribute("signedInAccount", account);
        req.setAttribute("reports", visibleReports);
        req.setAttribute("statuses", STATUSES);
        req.setAttribute("departments", ReportRouter.getValidDepartments());
        req.setAttribute("feedback", feedback);
        req.getRequestDispatcher("/WEB-INF/views/reports.jsp").forward(req, resp);
    }

    @Override
    // Handle creating, updating, and reassigning reports.
    protected void doPost(HttpServletRequest req,HttpServletResponse resp)throws IOException,ServletException {
        if(!Web.require(req,resp,"RESIDENT","WORKER","SUPERVISOR"))return;
        req.setCharacterEncoding("UTF-8");
        if(!Web.validToken(req)) {
            resp.sendError(403,"Invalid form token");
            return;
        }
        Account a=Web.user(req);
        String action=req.getParameter("action"),message;
        if("create".equals(action)) {
            if(!"RESIDENT".equals(a.role)) {
                resp.sendError(403);
                return;
            }
            String loc=req.getParameter("location"),cat=req.getParameter("category"),desc=req.getParameter("description"),urg=req.getParameter("urgency");
            if(loc==null||loc.trim().isEmpty()||loc.length()>200||desc==null||desc.trim().isEmpty()||desc.length()>1000||!Arrays.asList("Road","Sidewalk").contains(cat)||!Arrays.asList("Routine","Urgent").contains(urg)) {
                resp.sendError(400,"Invalid report details");
                return;
            }
            
         // Strategy Pattern: Resolve assigned department dynamically via ReportRouter
            String assignedDepartment = ReportRouter.route(cat);
            
            Part photo=req.getPart("photo");
            byte[] bytes=null;
            String ext="";
            if(photo!=null&&photo.getSize()>0) {
                if(photo.getSize()>3*1024*1024) {
                    resp.sendError(400,"Photo exceeds 3 MB");
                    return;
                }
                try(InputStream in=photo.getInputStream()) {
                    bytes=readUpTo(in,3*1024*1024+1);
                }
                if(bytes.length>3*1024*1024) {
                    resp.sendError(400,"Photo exceeds 3 MB");
                    return;
                }
                if(isJpeg(bytes)&&"image/jpeg".equalsIgnoreCase(photo.getContentType()))ext="jpg";
                else if(isPng(bytes)&&"image/png".equalsIgnoreCase(photo.getContentType()))ext="png";
                else {
                    resp.sendError(400,"Photo must be JPEG or PNG");
                    return;
                }
            }
            // First save the photo, then create the report.
            // This prevents a report from pointing to a photo that failed to save.
            String storedPhotoName = "";
            if (bytes != null) {
                try {
                    storedPhotoName = PhotoStorage.save(getServletContext(), ext, bytes);
                } catch (IOException exception) {
                    exception.printStackTrace();
                    resp.sendError(500, "Unable to save photo");
                    return;
                }
            }

            try {
            	reportDAO.create(a.email, loc.trim(), cat, desc.trim(), urg, storedPhotoName, assignedDepartment);
            } catch (RuntimeException exception) {
                // Only remove the photo created by THIS request, if report creation fails.
                if (!storedPhotoName.isEmpty()) {
                    PhotoStorage.delete(getServletContext(), storedPhotoName);
                }
                throw exception;
            }
            message="created";
        } else if("update".equals(action)) {
            if("RESIDENT".equals(a.role)) {
                resp.sendError(403);
                return;
            }
            Report r=reportDAO.get(req.getParameter("id"));
            if(r==null) {
                resp.sendError(404);
                return;
            }
            if(!visible(a,r)) {
                resp.sendError(403);
                return;
            }
            String status=req.getParameter("status"),note=req.getParameter("note");
            if(!STATUSES.contains(status)||note==null||note.length()>500) {
                resp.sendError(400,"Invalid update");
                return;
            }
            String oldStatus=r.status;
            reportDAO.update(r,status,note.trim());
            // Observer pattern (PR0010): tell the resident, on a background thread, if the status changed.
            StatusChangePublisher.publish(r.id,r.owner,oldStatus,status,note.trim());
            message="updated";
        } else if("reassign".equals(action)) {
            if(!"SUPERVISOR".equals(a.role)) {
                resp.sendError(403);
                return;
            }
            Report r=reportDAO.get(req.getParameter("id"));
            if(r==null) {
                resp.sendError(404);
                return;
            }
            String department=req.getParameter("department");
            if (!ReportRouter.isValidDepartment(department)) {
                resp.sendError(400, "Invalid department");
                return;
            }
            reportDAO.reassign(r,department);
            message="reassigned";
        } else {
            resp.sendError(400);
            return;
        }
        resp.sendRedirect(req.getContextPath()+"/reports?message="+message);
    }
    private static byte[] readUpTo(InputStream in,int max)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];
        int n;
        while((n=in.read(buf))!=-1) {
            out.write(buf,0,n);
            if(out.size()>max)break;
        }
        return out.toByteArray();
    }
    private static boolean isJpeg(byte[] b) {
        return b.length>=4&&(b[0]&255)==0xff&&(b[1]&255)==0xd8&&(b[b.length-2]&255)==0xff&&(b[b.length-1]&255)==0xd9;
    }
    private static boolean isPng(byte[] b) {
        return b.length>=8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10;
    }
    
}