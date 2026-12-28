<%@ tag pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="name" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="value" required="true" %>
<%@ attribute name="error" required="true" %>
<%@ attribute name="large" type="java.lang.Boolean" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%-- One form field with its label and, if the value was wrong, the reason. --%>
<div class="field">
  <label for="${name}"><c:out value="${label}"/></label>
  <c:choose>
    <c:when test="${large}">
      <textarea id="${name}" name="${name}" rows="4"><c:out value="${value}"/></textarea>
    </c:when>
    <c:otherwise>
      <input id="${name}" name="${name}" value="<c:out value='${value}'/>">
    </c:otherwise>
  </c:choose>
  <c:if test="${not empty error}">
    <p class="error"><c:out value="${error}"/></p>
  </c:if>
</div>
