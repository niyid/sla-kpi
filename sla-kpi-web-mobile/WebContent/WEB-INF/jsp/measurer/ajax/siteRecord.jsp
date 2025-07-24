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
			<sjm:a href="%{newAddressUrl}" id="newAddressButton" button="true" buttonIcon="gear">Add Address</sjm:a>
				
			<s:url var="newClientUrl" action="clientRecord" namespace="/measurer/ajax" />	
			<sjm:a href="%{newClientUrl}" id="newClientButton" button="true" buttonIcon="gear">Add Client</sjm:a>
		
			<s:form id="siteRecordForm" action="siteRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
				<s:hidden name="siteId" />
				<s:if test="siteId == null">
					<s:hidden id="lat" name="lat" />
					<s:hidden id="lon" name="lon" />
					<s:hidden id="locn" name="locn" />
				</s:if>
				
				<sjm:textfield name="entity.siteName" label="Name" required="true" />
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
					<sjm:checkbox name="entity.active" label="Active?" labelposition="right" labelSeparator="" />
				</s:if>	
			</s:form>
			<sjm:a button="true" buttonIcon="gear" formIds="siteRecordForm" listenTopics="siteSiteCategoryChangeTopic">Save</sjm:a>
			<s:if test="siteId != null">
				<s:url var="newLocationUrl" action="siteLocationRecord" namespace="/measurer/ajax">
					<s:param name="siteId" value="%{siteId}" />
				</s:url>
				<sjm:a button="true" href="%{newLocationUrl}" data-rel="dialog" data-transition="flip">Add Location</sjm:a>
			</s:if>	
		</div>
		<s:if test="siteId == null">
			<s:include value="geolocator.jsp" />
		</s:if>
		<s:include value="/common/msg.jsp" />
	</body>
</html>