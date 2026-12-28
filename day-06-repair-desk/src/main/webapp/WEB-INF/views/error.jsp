<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<c:set var="code" value="${requestScope['jakarta.servlet.error.status_code']}"/>
<c:set var="reason" value="${requestScope['jakarta.servlet.error.message']}"/>
<t:page title="That did not work">
  <%-- The details of a 500 go to Tomcat's log. They could show a visitor how the app works inside. --%>
  <c:choose>
    <c:when test="${code < 500 and not empty reason}"><p><c:out value="${reason}"/>.</p></c:when>
    <c:when test="${code == 404}"><p>There is no such page.</p></c:when>
    <c:otherwise><p>Something went wrong. Check the ticket before you try again.</p></c:otherwise>
  </c:choose>
  <p><a href="<c:url value='/tickets'/>">Back to the tickets</a></p>
</t:page>
