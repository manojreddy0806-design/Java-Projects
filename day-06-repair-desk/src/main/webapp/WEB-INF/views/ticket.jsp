<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="Ticket ${ticket.id()}">
  <c:if test="${not empty problem}">
    <p class="error" role="alert"><c:out value="${problem}"/></p>
  </c:if>
  <dl>
    <dt>Status</dt>
    <dd><span class="status ${ticket.status()}"><c:out value="${ticket.status().label()}"/></span></dd>
    <dt>Customer</dt>
    <dd><c:out value="${ticket.customer()}"/>, <c:out value="${ticket.phone()}"/></dd>
    <dt>Device</dt>
    <dd><c:out value="${ticket.device()}"/></dd>
    <dt>Problem</dt>
    <dd class="typed"><c:out value="${ticket.problem()}"/></dd>
    <dt>Quote</dt>
    <dd><fmt:formatNumber value="${ticket.quote()}" type="currency" currencyCode="USD"/></dd>
  </dl>

  <c:if test="${ticket.status().isOpen()}">
    <form method="post" action="<c:url value='/tickets/${ticket.id()}'/>">
      <input type="hidden" name="token" value="${sessionScope.formToken}">
      <input type="hidden" name="from" value="${ticket.status()}">
      <div class="field">
        <label for="note">Note (optional)</label>
        <input id="note" name="note" maxlength="500" value="<c:out value='${note}'/>">
      </div>
      <c:forEach var="next" items="${ticket.status().next()}">
        <button name="to" value="${next}"><c:out value="${next.label()}"/></button>
      </c:forEach>
    </form>
  </c:if>

  <h2>History</h2>
  <ol class="history">
    <c:forEach var="change" items="${history}">
      <li>
        <strong><c:out value="${change.status().label()}"/></strong>
        <time><c:out value="${change.changed()}"/></time>
        <c:if test="${not empty change.note()}"><p class="typed"><c:out value="${change.note()}"/></p></c:if>
      </li>
    </c:forEach>
  </ol>
</t:page>
