<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Incidents</title>
	</head>
	<body>
		<s:url var="newIncidentUrl" action="incidentRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>	
		<sjm:a href="%{newIncidentUrl}" id="newIncidentButton" button="true" buttonIcon="gear">New Incident</sjm:a>
	
		<s:url var="incidentSelUrl" action="incidentDetails" namespace="/measurer/ajax" />
		<sjm:list
		    id="incidentListView"
		    inset="true"
		    list="incidents"
		    listKey="top.id"
		    listValue="(top.comments.length() <= 10 ? top.comments : top.comments.substring(0, 11) + '...') + ' [' + formatDateTime(top.notedDate) + ']'"
		    listHref="%{incidentSelUrl}"
		    listParam="incidentId"
		/>	
	</body>
</html>
