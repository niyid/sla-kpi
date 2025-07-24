<%@ include file="/common/taglibs.jsp"%>
<html>
<head>
<title>Incident Details</title>
</head>
<body>
	<table>
		<tr>
			<td><h2>Notes</h2></td>
		</tr>
		<tr>
			<td><h3><s:property value="entity.notes" /></h3></td>
		</tr>
		<tr>
			<td><h2>Location</h2></td>
		</tr>
		<tr>
			<td><h3><s:property value="entity.kpi.locationSpec.siteLocation.locationName" /></h3></td>
		</tr>
		<tr>
			<td>
				<table>
					<tr>
						<td><h2>Measurement</h2></td>
						<td><h2>Field Agent</h2></td>
						<td><h2>Date</h2></td>
						<td><h2>Signature</h2></td>
					</tr>
					<tr>
						<td><h3><s:property value="entity.measurement" />%</h3></td>
						<td><h3><s:property value="entity.measurer.fullName" /></h3></td>
						<td><h3><s:date name="entity.measureDate" format="dd/MM/yyyy HH:mm" /></h3></td>
						<td>
							<s:if test="entity.signature != null">
								<img style='border: solid 1px #4f81bd;' src='<s:url action="imageDisplay" namespace="/download"><s:param name="fileId" value="%{entity.signature.id}" /></s:url>' />
							</s:if>
						</td>
					</tr>
				</table>
			</td>
		</tr>
		<s:if test="entity.photo != null">
		<tr>
			<td><h2>Photos</h2></td>
		</tr>
		<tr>
			<td>
				<img style='border: solid 1px #4f81bd;' src='<s:url action="imageDisplay" namespace="/download"><s:param name="fileId" value="%{entity.photo.id}" /></s:url>' />
			</td>
		</tr>
		</s:if>

	</table>
</body>
</html>

