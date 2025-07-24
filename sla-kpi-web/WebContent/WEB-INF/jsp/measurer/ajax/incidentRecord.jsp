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
		<sj:textarea name="entity.comments" cssStyle="width:400px; height:40px;" label="Comments" required="true" />
		<s:file name="incidentPhoto" label="Photo" accept="image/*"
			required="true" />
		<sj:submit id="incidentRecordButton" button="true" value="Save" buttonIcon="gear" effect="highlight" effectDuration="500" indicator="indicator" />
	</s:form>
	<s:include value="/common/msg.jsp" />
</body>
</html>