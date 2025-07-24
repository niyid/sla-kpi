<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Measurements</title>
	</head>
	<body>
		<s:url var="newMeasurementUrl" action="measurementRecord" namespace="/measurer/ajax">
			<s:param name="locationCode" value="%{locationCode}" />
		</s:url>	
		<sjm:a href="%{newMeasurementUrl}" id="newMeasurementButton" button="true" buttonIcon="gear">New Measurement</sjm:a>
	
		<s:url var="measurementSelUrl" action="measurementRecord!select" namespace="/measurer/ajax" />
		<sjm:list
		    id="measurementListView"
		    inset="true"
		    list="measurements"
		    listKey="top.id"
		    listValue="top.notes"
		    listHref="%{measurementSelUrl}"
		    listParam="measurementId"
		/>	
	</body>
</html>
