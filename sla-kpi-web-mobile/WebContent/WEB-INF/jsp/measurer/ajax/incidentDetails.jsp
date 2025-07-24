<%@ include file="/common/taglibs.jsp"%>
<html>
<head>
<title>Incident Details</title>
</head>
<body>
	<table>
		<tr>
			<td><h2>Comments</h2></td>
		</tr>
		<tr>
			<td><h3><s:property value="entity.comments" /></h3></td>
		</tr>
		<s:if test="entity.photo != null">
		<tr>
			<td><h2>Photo</h2></td>
		</tr>
		<tr>
			<td>
				<img style='border: solid 1px #4f81bd;' src='<s:url action="incidentPhoto" namespace="/download"><s:param name="incidentId" value="%{incidentId}" /></s:url>' />
			</td>
		</tr>
		</s:if>

	</table>
</body>
</html>

