<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>
			<s:if test="addressId == null">Add</s:if><s:else>Edit</s:else> Address
		</title>
	</head>
	<body>
		<s:form id="addressRecordForm" action="addressRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
			<s:hidden name="addressId" />
			<sj:textfield name="entity.areaName1" label="Area Name 1" required="true" />
			<sj:textfield name="entity.areaName2" label="Area Name 2" required="false" />
			<sj:textfield name="entity.streetName" label="Street Name" required="true" />
			<sj:textfield name="entity.propertyNumber" label="Property Number" required="true" />
			<s:select 
				name="countryStateId" 
				headerKey=""
				headerValue="----------Select-----------"
				list="countryStateLov"
				listKey="id"
				listValue="stateName"
				emptyOption="false"
				label="State" 
				labelSeparator=":"
				required="true"
			/>								
		</s:form>
		<sj:a button="true" buttonIcon="gear" formIds="addressRecordForm">Save</sj:a>
		<s:include value="/common/msg.jsp" />
	</body>
</html>