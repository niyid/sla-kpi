<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Addresses</title>
	</head>
	<body>
		<s:url var="newAddressUrl" action="addressRecord" namespace="/measurer/ajax" />	
		<sj:a href="%{newAddressUrl}" id="newAddressButton" button="true" buttonIcon="gear">New Address</sj:a>
	
		<s:url var="addressSelUrl" action="addressRecord!select" namespace="/measurer/ajax" />
		<sj:list
		    id="addressListView"
		    inset="true"
		    list="siteAddresses"
		    listKey="top.id"
		    listValue="top.areaName1 + ', ' + top.streetName + ', ' + top.propertyNumber + ', ' + top.countryState.stateName + ', ' + top.countryState.country.countryName"
		    listHref="%{addressSelUrl}"
		    listParam="addressId"
		/>	
	</body>
</html>
