<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>
			<s:if test="siteId == null">Add</s:if><s:else>Edit</s:else> Site
		</title>
	</head>
	<body>
		<div id="siteRecordFormDiv">
			<s:url var="newAddressUrl" action="addressRecord" namespace="/measurer/ajax" />	
			<sj:a href="%{newAddressUrl}" id="newAddressButton" button="true" buttonIcon="gear">Add Address</sj:a>
				
			<s:url var="newClientUrl" action="clientRecord" namespace="/measurer/ajax" />	
			<sj:a href="%{newClientUrl}" id="newClientButton" button="true" buttonIcon="gear">Add Client</sj:a>
		
			<s:form id="siteRecordForm" action="siteRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
				<s:hidden name="siteId" />
				<s:if test="siteId == null">
					<s:hidden id="lat" name="lat" />
					<s:hidden id="lon" name="lon" />
					<s:hidden id="locn" name="locn" />
				</s:if>
				
				<sj:textfield name="entity.siteName" label="Name" required="true" />
				<s:select 
					name="clientId" 
					headerKey=""
					headerValue="----------Select-----------"
					list="clientLov"
					listKey="id"
					listValue="clientName"
					emptyOption="false"
					label="Client" 
					labelSeparator=":"
					required="true"
				/>						
				<s:select 
					name="addressId" 
					headerKey=""
					headerValue="----------Select-----------"
					list="siteAddressLov"
					listKey="id"
					listValue="areaName1 + ' ' + streetName + ' ' + propertyNumber + ' ' + countryState.stateName + ' ' + countryState.country.countryName"
					emptyOption="false"
					label="Address" 
					labelSeparator=":"
					required="false"
				/>						
				<s:if test="siteId != null">
					<sj:checkbox name="entity.active" label="Active?" labelposition="right" labelSeparator="" />
				</s:if>	
			</s:form>
			<sj:a button="true" buttonIcon="gear" formIds="siteRecordForm" listenTopics="siteSiteCategoryChangeTopic">Save</sj:a>
			<s:if test="siteId != null">
				<s:url var="newLocationUrl" action="siteLocationRecord" namespace="/measurer/ajax">
					<s:param name="siteId" value="%{siteId}" />
				</s:url>
				<sj:a button="true" href="%{newLocationUrl}" data-rel="dialog" data-transition="flip">Add Location</sj:a>
			</s:if>	
		</div>
		<s:if test="siteId == null">
			<s:include value="geolocator.jsp" />
		</s:if>
		<s:include value="/common/msg.jsp" />
	</body>
</html>