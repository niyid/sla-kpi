<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Incidents</title>
	</head>
	<body>
		<s:url var="newIncidentUrl" action="incidentRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>	
		<sj:a href="%{newIncidentUrl}" id="newIncidentButton" button="true" buttonIcon="gear">New Incident</sj:a>
	
		<s:url var="incidentSelUrl" action="incidentDetails" namespace="/measurer/ajax" />
		<sj:list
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
