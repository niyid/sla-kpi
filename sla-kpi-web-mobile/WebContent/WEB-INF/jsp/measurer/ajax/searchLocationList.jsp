<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Site Locations</title>
	</head>
	<body>
		<s:url var="siteLocationSelUrl" action="siteLocationDetails" namespace="/measurer/ajax" />
		<sjm:list
		    id="siteLocationListView"
		    inset="true"
		    list="siteLocations"
		    listKey="top.locationCode"
		    listValue="top.locationCode + ' - ' + top.locationName"
		    listHref="%{siteLocationSelUrl}"
		    listParam="locationCode"
		/>	
	</body>
</html>
