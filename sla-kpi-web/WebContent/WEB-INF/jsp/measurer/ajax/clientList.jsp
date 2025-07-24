<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Clients</title>
	</head>
	<body>
		<s:url var="newClientUrl" action="clientRecord" namespace="/measurer/ajax" />	
		<sj:a href="%{newClientUrl}" id="newClientButton" button="true" buttonIcon="gear">New Client</sj:a>
	
		<s:url var="clientSelUrl" action="clientRecord!select" namespace="/measurer/ajax" />
		<sj:list
		    id="clientListView"
		    inset="true"
		    list="clients"
		    listKey="top.id"
		    listValue="top.clientName"
		    listHref="%{clientSelUrl}"
		    listParam="clientId"
		/>	
	</body>
</html>
