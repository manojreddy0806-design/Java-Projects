<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="Repair tickets">
  <form class="search" method="get" action="<c:url value='/tickets'/>">
    <input name="q" aria-label="Search" placeholder="Customer, phone or device" value="<c:out value='${text}'/>">
    <select name="status" aria-label="Status">
      <option value="OPEN" ${filter == 'OPEN' ? 'selected' : ''}>Still in the store (${openCount})</option>
      <c:forEach var="entry" items="${counts}">
        <option value="${entry.key}" ${entry.key.name() == filter ? 'selected' : ''}>
          <c:out value="${entry.key.label()}"/> (${entry.value})
        </option>
      </c:forEach>
      <option value="ALL" ${filter == 'ALL' ? 'selected' : ''}>All tickets</option>
    </select>
    <button>Search</button>
  </form>
  <c:choose>
    <c:when test="${empty tickets}">
      <p>No tickets found.</p>
    </c:when>
    <c:otherwise>
      <table>
        <thead>
          <tr><th>Ticket</th><th>Customer</th><th>Device</th><th>Status</th><th>Taken in</th></tr>
        </thead>
        <tbody>
          <c:forEach var="ticket" items="${tickets}">
            <tr>
              <td><a href="<c:url value='/tickets/${ticket.id()}'/>">${ticket.id()}</a></td>
              <td><c:out value="${ticket.customer()}"/></td>
              <td><c:out value="${ticket.device()}"/></td>
              <td><span class="status ${ticket.status()}"><c:out value="${ticket.status().label()}"/></span></td>
              <td><c:out value="${ticket.opened()}"/></td>
            </tr>
          </c:forEach>
        </tbody>
      </table>
      <c:if test="${full}">
        <p>Only the first ${tickets.size()} are shown. Search to find the rest.</p>
      </c:if>
    </c:otherwise>
  </c:choose>
</t:page>
