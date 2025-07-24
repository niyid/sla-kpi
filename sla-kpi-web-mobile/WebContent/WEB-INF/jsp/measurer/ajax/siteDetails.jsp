<%@ include file="/common/taglibs.jsp"%>
<html>
<head>
<title>Site Details</title>
</head>
<body>
	<table>
		<tr>
			<td><h2>Name</h2></td>
			<td><h3><s:property value="entity.siteName" /></h3></td>
		</tr>
		<tr>
			<td><h2>Client</h2></td>
			<td><h3><s:property value="entity.client.clientName" /></h3></td>
		</tr>
		<tr>
			<td><h2>Address</h2></td>
			<td>
				<table>
					<tr>
						<td><h3><s:property value="entity.siteAddress.areaName1" /></h3></td>
					</tr>
					<tr>
						<td><h3><s:property value="entity.siteAddress.areaName2" /></h3></td>
					</tr>
					<tr>
						<td><h3><s:property value="entity.siteAddress.propertyNumber" /></h3></td>
					</tr>
					<tr>
						<td><h3><s:property value="entity.siteAddress.countryState.stateName" />, <s:property value="entity.siteAddress.countryState.country.countryName" /></h3></td>
					</tr>
				</table>
			</td>	
		</tr>
		<tr>
			<td colspan="2">
				<s:url var="siteLocationListUrl" action="searchLocationList" namespace="/measurer/ajax">
					<s:param name="siteId" value="%{entity.id}" />
				</s:url> 
				<sjm:a button="true" buttonIcon="gear" href="%{siteLocationListUrl}">Site Locations</sjm:a>
			</td>
		</tr>	
	</table>
</body>
</html>

