<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Sites</title>
	</head>
	<body>
		<s:url var="newSiteUrl" action="siteRecord" namespace="/measurer/ajax" />	
		<sj:a href="%{newSiteUrl}" id="newSiteButton" button="true" buttonIcon="gear">New Site</sj:a>
	
		<s:url var="siteSelUrl" action="siteRecord!select" namespace="/measurer/ajax" />
		<sj:list
		    id="siteListView"
		    inset="true"
		    list="sites"
		    listKey="top.id"
		    listValue="top.siteName"
		    listHref="%{siteSelUrl}"
		    listParam="siteId"
		/>	
	</body>
</html>
