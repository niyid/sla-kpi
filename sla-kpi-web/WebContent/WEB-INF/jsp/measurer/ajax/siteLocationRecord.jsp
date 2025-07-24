<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>
			<s:if test="locationCode == null">Add</s:if><s:else>Edit</s:else> Location
		</title>
	</head>
	<body>
		<s:form id="siteLocationRecordForm" action="siteLocationRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
			<s:hidden name="locationCode" />
			<s:hidden name="siteId" />
			<sj:textfield name="entity.locationCode" label="Code" required="true" />
			<sj:textfield name="entity.locationName" label="Name" required="false" />
		</s:form>
		<sj:a button="true" buttonIcon="gear" formIds="siteLocationRecordForm">Save</sj:a>
		
		<s:include value="/common/msg.jsp" />
	</body>
</html>