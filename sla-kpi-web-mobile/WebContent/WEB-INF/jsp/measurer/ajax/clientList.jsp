<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Clients</title>
	</head>
	<body>
		<s:url var="newClientUrl" action="clientRecord" namespace="/measurer/ajax" />	
		<sjm:a href="%{newClientUrl}" id="newClientButton" button="true" buttonIcon="gear">New Client</sjm:a>
	
		<s:url var="clientSelUrl" action="clientRecord!select" namespace="/measurer/ajax" />
		<sjm:list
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
