<%@ include file="/common/taglibs.jsp"%>
	
<table>
	<td align="center" valign="center">
		<table style="width: 400px; height: 100px; margin: 200px 0px 0px 100px;">
		<tr>
			<td class="windowHeader"><div>Enter Credentials</div></td>
		</tr>
		<tr>
			<td class="windowPanel">
				<s:form id="loginForm" action="j_spring_security_check" method="post" namespace="/" theme="xhtml">
					<s:textfield name="j_username" label="User" id="j_username" value="%{#request.appUser}" />
				
					<s:password name="j_password" label="Password" id="j_password" />
					
					<sj:submit id="loginButton" button="true" value="Login" buttonIcon="gear" effect="highlight" effectDuration="500" indicator="indicator" />
				</s:form>
			</td>
		</tr>
	</table>
	</td>
</table>

