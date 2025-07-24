<%@ include file="/common/taglibs.jsp"%>

<html>
<head>
<title><s:if test="incidentId == null">Add</s:if>
	<s:else>Edit</s:else> Incident</title>
</head>
<body>
	<s:form id="incidentRecordForm" action="incidentRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post"	enctype="multipart/form-data" data-ajax="false">
		<s:hidden name="incidentId" />
		<s:hidden name="locationCode" />
		<sjm:textarea name="entity.comments" label="Comments" required="true" />
		<s:file name="incidentPhoto" label="Photo" accept="image/*"
			required="true" />
	</s:form>
	<sjm:a button="true" buttonIcon="gear" formIds="incidentRecordForm">Save</sjm:a>
	<s:include value="/common/msg.jsp" />
</body>
</html>