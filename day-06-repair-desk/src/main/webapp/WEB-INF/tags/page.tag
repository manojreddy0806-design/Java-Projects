<%@ tag pageEncoding="UTF-8" body-content="scriptless" trimDirectiveWhitespaces="true" %>
<%@ attribute name="title" required="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- The frame around every page. --%>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><c:out value="${title}"/> - Repair Desk</title>
  <link rel="stylesheet" href="<c:url value='/styles.css'/>">
</head>
<body>
<header>
  <a class="name" href="<c:url value='/tickets'/>">Repair Desk</a>
  <a class="button" href="<c:url value='/tickets/new'/>">New ticket</a>
</header>
<main>
  <h1><c:out value="${title}"/></h1>
  <c:if test="${not empty sessionScope.message}">
    <p class="message" role="status"><c:out value="${sessionScope.message}"/></p>
    <c:remove var="message" scope="session"/>
  </c:if>
  <jsp:doBody/>
</main>
</body>
</html>
