<%@ include file="/common/taglibs.jsp"%>

<html>
<head>
<title>Add Comment</title>
</head>
<body>
	<s:form id="commentRecordForm" action="commentRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post">
		<s:hidden name="commentId" />
		<s:hidden name="measurementId" />
		<sj:textarea name="entity.commentText" cssStyle="width:400px; height:40px;" label="Comments" required="true" />
		<sj:submit id="commentRecordButton" button="true" value="Save" buttonIcon="gear" effect="highlight" effectDuration="500" indicator="indicator" />
	</s:form>
	<s:include value="/common/msg.jsp" />
	
	<div id="commentInnerDiv" style="border: solid 1px #4f81bd; background: #ffffff; padding: 4px; height: 250px; overflow: auto;">
							<s:if test="comments == null || comments.isEmpty()">
								No comments available at this time.
							</s:if>
							<s:else>
							<table class="data-listing">
								<thead>
									<tr>
										<td>Supervisor</td>
										<td>Comment</td>
										<td>Time</td>
									</tr>
								</thead>
								<s:iterator value="comments" var="resultRow">
									<tr>
										<td><s:property value="personnel.fullName" /></td>
										<td><s:property value="commentText" /></td>
										<td><s:date name="notedDate" format="dd/MM/yyyy HH:mm" /></td>
									</tr>
								</s:iterator>
							</table>
							</s:else>
	</div>
	
</body>
</html>