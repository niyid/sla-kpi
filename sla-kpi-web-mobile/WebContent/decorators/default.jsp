<!DOCTYPE html>

<%@ include file="/common/taglibs.jsp"%>
<html xmlns="http://www.w3.org/1999/xhtml" xml:lang="en">
<head>
	<sjm:head jqueryui="true" jquerytheme="flick" />
    <title><decorator:title default="Untitled page" /> | <fmt:message key="webapp.name" /></title>
	<decorator:head />
	<%@ include file="/common/meta.jsp"%>	
</head>
<body <decorator:getProperty property="body.id" writeEntireProperty="true"/> <decorator:getProperty property="body.class" writeEntireProperty="true"/>>
       
       <s:url var="loginUrl" action="login" namespace="/" />
       <div data-role="page" id="main" data-theme="a">
            <div data-role="header" data-position="fixed" data-id="footerDiv">                
				 <table style="width: 100%">
					<tr>
						<td style="width: 30%;">
							<table>
								<tr>
									<td style="vertical-align: top;">
										<table>
											<tr>
												<td style="vertical-align: top;">
													<img src="<c:url value='/img/logo.png'/>" alt="Logo" style="float: left; width: 100px; height: 69px;" />
												</td>
											</tr>
										</table>
									</td>
								</tr>
							</table>
						</td>
						<td style="width: 39%; text-align: center;">
							<h1><decorator:title default="Untitled page" /> | <fmt:message key="webapp.name" /></h1>
						</td>						
						<td style="width: 31%; text-align: right;">
							<s:if test="user != null">
								<span style="white-space: nowrap;">
									<s:url var="logoutUrl" value="/j_spring_security_logout" />
									<sjm:a id="logoutButton" href="%{logoutUrl}" button="true" buttonIcon="gear">Logout: <s:property value="user.fullName" /></sjm:a>
								</span>
							</s:if>
							<s:else>
								<span style="white-space: nowrap;">
									<sjm:a id="toLoginButton" href="%{loginUrl}" button="true" buttonIcon="gear">Login</sjm:a>
								</span>
							</s:else>
						</td>								
					</tr>
				</table>

				<security:authorize access="hasAnyRole('ROLE_ADMIN','ROLE_MEMBER')">
					<s:url var="searchFormUrl" action="searchFilter" namespace="/measurer/ajax" />
					<s:url var="siteListUrl" action="siteList" namespace="/measurer/ajax" />
					<s:url var="clientListUrl" action="clientList" namespace="/measurer/ajax" />
					<s:url var="addressListUrl" action="addressList" namespace="/measurer/ajax" />
	
	
					<sjm:div id="mainTabs" role="navbar">
						<ul>								
							<li><sjm:a href="%{searchFormUrl}" id="searchTab" dataTheme="b">Search</sjm:a></li>
							
							<li><sjm:a href="%{clientListUrl}" id="clientTab" dataTheme="b">Clients</sjm:a></li>
							
							<li><sjm:a href="%{addressListUrl}" id="addressTab" dataTheme="b">Addresses</sjm:a></li>	
													
							<li><sjm:a href="%{siteListUrl}" id="siteTab" dataTheme="b">Sites</sjm:a></li>
						</ul>
					</sjm:div>
				</security:authorize>
            </div><!-- /header -->
 
            <div data-role="content" id="mainDiv" style="border: 1px solid rgb(111, 163, 223); padding: 4px; -moz-background-clip: initial; -moz-background-origin: initial; -moz-background-inline-policy: initial; height: 450px; overflow: auto;">
            	<s:if test="user != null">
					<security:authorize access="!hasAnyRole('ROLE_MEMBER')">
						<span style="font-weight: bold; color: red; font-size: 12px;">Please check your email to activate your membership; and to complete your registration.</span>
					</security:authorize>
				</s:if>
            	
                <decorator:body />
        
            </div><!-- /content -->
            <div data-role="footer" data-position="fixed" data-id="footerDiv">
            	<table>
            		<tr>
            			<td align="left"><h3>Locally stored items: <span id="local-count">0</span></h3></td>
            			<td align="right"><a href="#" id="connStatus" data-role="button" data-inline="true">Offline</a></td>
            		</tr>
            	</table>
            </div><!-- /footer -->
        </div><!-- /page -->
         			            
		<s:if test="user == null">
		
			<div id="loginRequiredDialog" data-role="page">
				<div data-role="header">
					<h1>Login Required</h1>
				</div>
				<div data-role="content">
					<h2>You are currently not logged in.</h2>
					<sjm:a button="true" buttonIcon="gear" href="%{loginUrl}">Log in</sjm:a>
				</div>
			</div>
		</s:if>        
</body>
</html>
