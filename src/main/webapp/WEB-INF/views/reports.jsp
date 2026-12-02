<%@ page import="com.ottawa311.db.UserDAO.Account,com.ottawa311.db.ReportDAO.Report,java.time.format.DateTimeFormatter,java.util.List,java.util.Locale" %>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="com.ottawa311.web.Web" %>
<%@ taglib prefix="layout" tagdir="/WEB-INF/tags" %>
<%
    String root = Web.esc(request.getContextPath());
    String csrf = Web.esc((String) request.getAttribute("formToken"));
    String pageTitle = Web.esc((String) request.getAttribute("pageTitle"));
%>
<!doctype html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width,initial-scale=1">
    <title><%= pageTitle %> | Ottawa 311</title>
    <link rel="stylesheet" href="<%= root %>/assets/site.css">
</head>
<body>
<layout:header />
<main>
    <p class="eyebrow">Infrastructure reporting portal</p>
    <h1><%= pageTitle %></h1>
<%
    Account account = (Account) request.getAttribute("signedInAccount");
    boolean resident = "RESIDENT".equals(account.role);
    boolean worker = "WORKER".equals(account.role);
    boolean supervisor = "SUPERVISOR".equals(account.role);
    String heading = resident ? "My reports" : worker ? "Department queue" : "Supervisor queue (urgent first, then oldest)";
    List<?> reports = (List<?>) request.getAttribute("reports");
%>
<p class="page-intro">Submit and track local infrastructure concerns, or manage assigned work.</p>
<p class="muted">Signed in as <%= Web.esc(account.email) %> — <%= Web.esc(account.role) %><% if (worker) { %> (<%= Web.esc(account.department) %>)<% } %></p>
<% if (request.getAttribute("feedback") != null) { %>
    <p class="success"><%= Web.esc((String) request.getAttribute("feedback")) %></p>
<% } %>
<% if (resident) { %>
    <section>
        <div class="section-heading"><h2>File a report</h2></div>
        <p class="helper">Required fields are marked by your browser. You may attach one JPEG or PNG image.</p>
        <form class="field-grid" method="post" action="<%= root %>/reports" enctype="multipart/form-data">
            <input type="hidden" name="csrf" value="<%= csrf %>">
            <input type="hidden" name="action" value="create">
            <label>Location / address<input name="location" maxlength="200" placeholder="Street address or nearby intersection" required></label>
            <label>Category<select name="category"><option>Road</option><option>Sidewalk</option></select></label>
            <label class="field-full">Description<textarea name="description" rows="4" maxlength="1000" placeholder="Describe the issue and any useful landmarks" required></textarea></label>
            <label>Urgency<select name="urgency"><option>Routine</option><option>Urgent</option></select></label>
            <label class="field-full">Optional photo (JPEG/PNG, max 3 MB)<input type="file" name="photo" accept="image/jpeg,image/png"></label>
            <div class="field-full"><button type="submit">Submit report</button></div>
        </form>
    </section>
<% } %>
<section>
    <div class="section-heading"><h2><%= heading %></h2></div>
    <div class="table-wrap">
        <table>
            <thead>
                <tr>
                    <th>Tracking</th><th>Location / issue</th><th>Category / department</th><th>Urgency</th>
                    <th>Status</th><th>Submitted / closed</th><th>Notes</th><th>Actions</th>
                </tr>
            </thead>
            <tbody>
                <% if (Boolean.TRUE.equals(request.getAttribute("reportsUnavailable"))) { %>
                    <tr><td colspan="8" class="error">Error loading reports from database.</td></tr>
                <% } else if (reports.isEmpty()) { %>
                    <tr><td colspan="8" class="empty-state">No reports to display yet.</td></tr>
                <% } %>
                <% for (Object row : reports) {
                    Report report = (Report) row;
                    String id = Web.esc(report.id);
                    String status = report.status;
                    String note = Web.esc(report.note);
                %>
                    <tr>
                        <td><strong><%= id %></strong></td>
                        <td>
                            <span class="report-location"><%= Web.esc(report.location) %></span>
                            <p class="report-description"><%= Web.esc(report.description) %></p>
                            <% if (!report.photoName.isEmpty()) { %>
                                <a href="<%= root %>/photo?id=<%= id %>" target="_blank" rel="noopener">View photo</a>
                            <% } %>
                        </td>
                        <td><%= Web.esc(report.category) %> / <%= Web.esc(report.department) %></td>
                        <td>
                            <% if ("Urgent".equals(report.urgency)) { %>
                                <span class="priority-urgent">Urgent</span>
                            <% } else { %>
                                <%= Web.esc(report.urgency) %>
                            <% } %>
                        </td>
                        <td><span class="status status-<%= Web.esc(status.toLowerCase(Locale.ROOT).replace('_', '-')) %>"><%= Web.esc(status.replace('_', ' ')) %></span></td>
                        <td>
                            <%= Web.esc(DateTimeFormatter.ISO_INSTANT.format(report.submitted)) %>
                            <% if (report.closed != null) { %>
                                <p>Closed: <%= Web.esc(report.closed.toString()) %></p>
                            <% } %>
                        </td>
                        <td><%= note %></td>
                        <td>
                            <% if (!resident) { %>
                                <form method="post" action="<%= root %>/reports">
                                    <input type="hidden" name="csrf" value="<%= csrf %>">
                                    <input type="hidden" name="action" value="update">
                                    <input type="hidden" name="id" value="<%= id %>">
                                    <label>Status<select name="status">
                                        <% for (Object option : (Iterable<?>) request.getAttribute("statuses")) {
                                            String value = Web.esc((String) option);
                                        %>
                                            <option value="<%= value %>"<%= option.equals(status) ? " selected" : "" %>><%= value %></option>
                                        <% } %>
                                    </select></label>
                                    <label>Note<input name="note" maxlength="500" value="<%= note %>"></label>
                                    <button>Save update</button>
                                </form>
                            <% } %>
                            <% if (supervisor) { %>
                                <form method="post" action="<%= root %>/reports">
                                    <input type="hidden" name="csrf" value="<%= csrf %>">
                                    <input type="hidden" name="action" value="reassign">
                                    <input type="hidden" name="id" value="<%= id %>">
                                    <label>Assign to<select name="department">
                                        <% for (Object option : (Iterable<?>) request.getAttribute("departments")) {
                                            String value = Web.esc((String) option);
                                        %>
                                            <option value="<%= value %>"<%= option.equals(report.department) ? " selected" : "" %>><%= value %></option>
                                        <% } %>
                                    </select></label>
                                    <button class="secondary">Reassign</button>
                                </form>
                            <% } %>
                        </td>
                    </tr>
                <% } %>
            </tbody>
        </table>
    </div>
</section>
</main>
<layout:footer />
</body>
</html>
