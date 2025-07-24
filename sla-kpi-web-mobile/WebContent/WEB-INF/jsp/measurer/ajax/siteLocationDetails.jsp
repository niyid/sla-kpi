<%@ include file="/common/taglibs.jsp"%>
<html>
<head>
<title>Site Details</title>
</head>
<body>
	<table>
		<tr>
			<td><h2>Code</h2></td>
			<td><h3><s:property value="entity.locationCode" /></h3></td>
		</tr>
		<tr>
			<td><h2>Name</h2></td>
			<td><h3><s:property value="entity.locationName" /></h3></td>
		</tr>
		<tr>
			<td><h2>Site Name</h2></td>
			<td><h3><s:property value="entity.site.siteName" /></h3></td>
		</tr>
	</table>
	<h1>Measurements</h1>
	<s:if test="locationCode != null && !locationCode.isEmpty()">
		<s:url var="newMeasurementUrl" action="measurementRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sjm:a button="true" href="%{newMeasurementUrl}" data-rel="dialog" data-transition="flip">Add Measurement</sjm:a>
		<s:url var="listMeasurementUrl" action="measurementList" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sjm:a button="true" href="%{listMeasurementUrl}" data-rel="dialog" data-transition="flip">List Measurements</sjm:a>
	</s:if>
	
	<h1>Incidents</h1>
	<s:if test="locationCode != null && !locationCode.isEmpty()">
		<s:url var="newIncidentUrl" action="incidentRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sjm:a button="true" href="%{newIncidentUrl}" data-rel="dialog" data-transition="flip">Add Incident</sjm:a>
		<s:url var="listIncidentUrl" action="incidentList" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sjm:a button="true" href="%{listIncidentUrl}" data-rel="dialog" data-transition="flip">List Incidents</sjm:a>
	</s:if>
	
</body>
</html>

