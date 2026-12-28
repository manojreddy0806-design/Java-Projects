<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="t" tagdir="/WEB-INF/tags" %>
<t:page title="New ticket">
  <form method="post" action="<c:url value='/tickets/new'/>">
    <input type="hidden" name="token" value="${sessionScope.formToken}">
    <t:field name="customer" label="Customer" value="${form.customer()}" error="${errors.customer}"/>
    <t:field name="phone" label="Phone number to call" value="${form.phone()}" error="${errors.phone}"/>
    <t:field name="device" label="Device" value="${form.device()}" error="${errors.device}"/>
    <t:field name="problem" label="What is wrong" value="${form.problem()}" error="${errors.problem}" large="true"/>
    <t:field name="quote" label="Quoted price in dollars" value="${form.quote()}" error="${errors.quote}"/>
    <button>Open ticket</button>
  </form>
</t:page>
