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
		<sj:a button="true" href="%{newMeasurementUrl}" data-rel="dialog" data-transition="flip">Add Measurement</sj:a>
		<s:url var="listMeasurementUrl" action="measurementList" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sj:a button="true" href="%{listMeasurementUrl}" data-rel="dialog" data-transition="flip">List Measurements</sj:a>
	</s:if>
	
	<h1>Incidents</h1>
	<s:if test="locationCode != null && !locationCode.isEmpty()">
		<s:url var="newIncidentUrl" action="incidentRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sj:a button="true" href="%{newIncidentUrl}" data-rel="dialog" data-transition="flip">Add Incident</sj:a>
		<s:url var="listIncidentUrl" action="incidentList" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>
		<sj:a button="true" href="%{listIncidentUrl}" data-rel="dialog" data-transition="flip">List Incidents</sj:a>
	</s:if>
	
</body>
</html>

