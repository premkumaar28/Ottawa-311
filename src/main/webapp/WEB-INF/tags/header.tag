<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ tag import="com.ottawa311.web.Web" %>
<%
    String root = Web.esc(request.getContextPath());
    String csrf = Web.esc((String) request.getAttribute("formToken"));
%>
<header>
    <strong>Ottawa 311 | Infrastructure Reporting</strong>
    <nav>
        <% if (request.getAttribute("signedInAccount") == null) { %>
            <a href="<%= root %>/auth">Sign in</a>
        <% } else { %>
            <a href="<%= root %>/reports">Reports</a>
            <form class="nav-form" method="post" action="<%= root %>/auth">
                <input type="hidden" name="csrf" value="<%= csrf %>">
                <button name="mode" value="logout">Log out</button>
            </form>
        <% } %>
    </nav>
</header>
