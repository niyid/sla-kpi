<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Site Locations</title>
	</head>
	<body>
		<s:url var="newSiteLocationUrl" action="siteLocationRecord" namespace="/measurer/ajax" />	
		<sj:a href="%{newSiteLocationUrl}" id="newSiteLocationButton" button="true" buttonIcon="gear">New Location</sj:a>
	
		<s:url var="siteLocationSelUrl" action="siteLocationRecord!select" namespace="/measurer/ajax" />
		<sj:list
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
