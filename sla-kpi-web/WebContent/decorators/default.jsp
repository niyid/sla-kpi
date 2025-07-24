<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Transitional//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-transitional.dtd">

<%@ include file="/common/taglibs.jsp"%>
<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="en">
<head>
<sj:head jqueryui="true" jquerytheme="flick" />
        <!-- This files are needed for AJAX Validation of XHTML Forms -->
        <script language="JavaScript" src="${pageContext.request.contextPath}/struts/utils.js" type="text/javascript"></script>
        <script language="JavaScript" src="${pageContext.request.contextPath}/struts/xhtml/validation.js" type="text/javascript"></script>
        <title><decorator:title default="Untitled page" /> | <fmt:message key="webapp.name" /></title>
<%@ include file="/common/meta.jsp"%>
<decorator:head />
</head>
<body <decorator:getProperty property="body.id" writeEntireProperty="true"/> <decorator:getProperty property="body.class" writeEntireProperty="true"/>>

<div style="margin-bottom: 10px;" class="noprint">
	<div style="margin: 0px 10px 0px 10px;">
		<div class="noprint" style="border-top: solid 1px black; background-color: #4f81bd; color: #ffffff; min-height: 16px; padding: 3px 10px 2px 10px; font-weight: bold;">
			<table width="100%">
				<tr>
					<td>
						<table>
							<tr>
								<td style="vertical-align: top;">
									<a href="<c:url value="/" />"><img src="<c:url value='/img/logo.png'/>" alt="Logo" style="float: left; width: 100px; height: 69px;" /></a>
								</td>
							</tr>
						</table>
					</td>
					<td>
						<table>
							<tr>
								<td style="vertical-align: top;">
									<h1 style="margin: 0px 0px 3px 0px; padding: 0px; font-size: 3.5em;"><decorator:title default="Untitled page" /> | <fmt:message key="webapp.name" /></h1>
								</td>	
								<td align="right">
									<security:authorize access="hasRole('ROLE_SUPERVISOR')">
										<a href="<c:url value="/j_spring_security_logout" />"><img src="<c:url value='/img/logout.png'/>" alt="Logout" style="float: left; width: 48px; height: 48px;" /></a>
									</security:authorize>
								</td>		
							</tr>
							<tr>
								<td align="right">
									<div>
										<table>
											<tr>
												<td>
													<div style="float: left; font-size: medium;">
														<s:if test="user != null">
															Logged in as <s:property value="user.fullName" />
														</s:if>
													</div>
												</td>
											</tr>
										</table>
									</div>
								</td>
							</tr>
						</table>
					</td>
				</tr>
			</table>		
		</div>
		<div id="main" style="margin: 20px 0px 0px 20px;">
			<%@ include file="/common/messages.jsp"%>
			<decorator:body />
		</div>	
	</div>
</div>
<jsp:include page="/common/footer.jsp" />
</body>
</html>
