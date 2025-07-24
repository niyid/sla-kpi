<!DOCTYPE html>

<%@ include file="/common/taglibs.jsp"%>
<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="en">
<head>
	<sj:head jqueryui="true" jquerytheme="flick" />
	<script src="http://maps.google.com/maps/api/js?sensor=false" type="text/javascript"></script>
	<script type="text/javascript" charset="utf-8" src="${pageContext.request.contextPath}/script/jquery.ui.map.min.js"></script>
	<script type="text/javascript" charset="utf-8" src="${pageContext.request.contextPath}/script/jquery.ui.map.services.min.js"></script>
	<script type="text/javascript" charset="utf-8" src="${pageContext.request.contextPath}/script/jquery.ui.map.extensions.js"></script>
    <title><decorator:title default="Untitled page" /> | <fmt:message key="webapp.name" /></title>
        <!-- This files are needed for AJAX Validation of XHTML Forms -->
        <script language="JavaScript" src="${pageContext.request.contextPath}/struts/utils.js" type="text/javascript"></script>
        <script language="JavaScript" src="${pageContext.request.contextPath}/struts/xhtml/validation.js" type="text/javascript"></script>
	<%@ include file="/common/meta.jsp"%>
	<decorator:head />
</head>
<body <decorator:getProperty property="body.id" writeEntireProperty="true"/> <decorator:getProperty property="body.class" writeEntireProperty="true"/>>

<div style="margin-bottom: 10px;" class="noprint">
	<div style="margin: 0px 10px 0px 10px;">
		<div class="noprint" style="border-top: solid 1px black; background-color: #4f81bd; color: #ffffff; min-height: 16px; padding: 3px 10px 2px 10px; font-weight: bold;">
			<table width="100%">
				<td style="vertical-align: top;">
					<a href="<c:url value="/" />"><img src="<c:url value='/img/logo.png'/>" alt="Logo" style="float: left; width: 100px; height: 69px;" /></a>
				</td>
				<td style="vertical-align: top;">
					<h1 style="margin: 0px 0px 3px 0px; padding: 0px; font-size: 3.5em;">Enumeration Operations Monitor</h1>
				</td>	
				<td align="right">
					<div>
						<table>
							<tr>
								<td>
									<div style="float: right; font-size: medium;"><s:action name="user-info" namespace="/" executeResult="true" ignoreContextParams="true" /></div>
								</td>
							</tr>
							<tr>
								<td><div style="float: right; font-size: medium;"><security:authorize access="hasRole('ROLE_SUPERVISOR')">Enumeration Area: <span style="font-weight: bold;"><s:property value="#session.district_desc" /></span></security:authorize></div></td>
							</tr>
						</table>
					</div>
				</td>
				<td align="right">
					<security:authorize access="hasRole('ROLE_SUPERVISOR')">
						<a href="<c:url value="/j_spring_security_logout" />"><img src="<c:url value='/img/logout.png'/>" alt="Logout" style="float: left; width: 48px; height: 48px;" /></a>
					</security:authorize>
				</td>		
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