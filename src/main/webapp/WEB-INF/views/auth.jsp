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
<p class="page-intro">Access your infrastructure reports or create a resident account.</p>
<section class="auth-panel">
    <h2>Account access</h2>
    <% if (request.getAttribute("errorMessage") != null) { %>
        <p class="error"><%= Web.esc((String) request.getAttribute("errorMessage")) %></p>
    <% } %>
    <details class="demo-details">
        <summary>Show demonstration accounts</summary>
        <p class="helper">resident@example.test / resident123; worker@example.test / worker123; sidewalkworker@example.test / worker123; supervisor@example.test / supervisor123.</p>
    </details>
    <form method="post" action="<%= root %>/auth">
        <input type="hidden" name="csrf" value="<%= csrf %>">
        <label>Email<input type="email" name="email" autocomplete="username" maxlength="254" required></label>
        <label>Password<input type="password" name="password" autocomplete="current-password" maxlength="128" required></label>
        <div class="auth-actions">
            <button name="mode" value="login">Sign in</button>
            <button class="secondary" name="mode" value="register">Register as resident</button>
        </div>
    </form>
</section>
</main>
<layout:footer />
</body>
</html>
