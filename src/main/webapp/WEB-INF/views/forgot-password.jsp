<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<%@ page import="com.ottawa311.web.Web" %>
<%@ taglib prefix="layout" tagdir="/WEB-INF/tags" %>
<%
    String root = Web.esc(request.getContextPath());
    String csrf = Web.esc((String) request.getAttribute("formToken"));
    String pageTitle = Web.esc((String) request.getAttribute("pageTitle"));
    String statusMessage = (String) request.getAttribute("statusMessage");
    String errorMessage = (String) request.getAttribute("errorMessage");
    String prefillToken = (String) request.getAttribute("prefillToken");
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
    <p class="eyebrow">Account recovery</p>
    <h1><%= pageTitle %></h1>
    <p class="page-intro">Request a recovery token from the server console and set a new password.</p>

    <section class="auth-panel">
        <h2>Step 1: Request recovery token</h2>
        <% if (statusMessage != null) { %>
            <p class="success"><%= Web.esc(statusMessage) %></p>
        <% } %>
        <% if (errorMessage != null) { %>
            <p class="error"><%= Web.esc(errorMessage) %></p>
        <% } %>

        <form method="post" action="<%= root %>/forgot-password">
            <input type="hidden" name="csrf" value="<%= csrf %>">
            <input type="hidden" name="action" value="request_token">
            <label>Account email<input type="email" name="email" autocomplete="email" maxlength="254" required></label>
            <div class="auth-actions">
                <button type="submit">Send recovery token</button>
                <a class="secondary" href="<%= root %>/auth" style="display:inline-flex;align-items:center;padding:11px 16px;border-radius:8px;text-decoration:none;font-weight:700;">Back to sign in</a>
            </div>
        </form>
    </section>

    <section class="auth-panel">
        <h2>Step 2: Reset password</h2>
        <form method="post" action="<%= root %>/forgot-password">
            <input type="hidden" name="csrf" value="<%= csrf %>">
            <input type="hidden" name="action" value="reset">
            <label>Recovery token<input type="text" name="token" maxlength="100" value="<%= prefillToken != null ? Web.esc(prefillToken) : "" %>" required></label>
            <label>New password (8–128 characters)<input type="password" name="newPassword" autocomplete="new-password" minlength="8" maxlength="128" required></label>
            <div class="auth-actions">
                <button type="submit">Reset password</button>
            </div>
        </form>
    </section>
</main>
<layout:footer />
</body>
</html>