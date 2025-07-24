<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>
			<s:if test="clientId == null">Add</s:if><s:else>Edit</s:else> Client
		</title>
	</head>
	<body>
		<s:form id="clientRecordForm" action="clientRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
			<s:hidden name="clientId" />
			<sj:textfield name="entity.clientName" label="Name" required="true" />	
			<s:if test="clientId != null">
				<sj:checkbox name="entity.active" label="Active?" labelposition="right" labelSeparator="" />
			</s:if>	
		</s:form>
		<sj:a button="true" buttonIcon="gear" formIds="clientRecordForm">Save</sj:a>
		<s:include value="/common/msg.jsp" />
	</body>
</html>