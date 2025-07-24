<%@ include file="/common/taglibs.jsp"%>
<html>
	<head>
		<title>Search Result</title>
	</head>
	<body>
		<s:if test="locationCode == null || locationCode.isEmpty()">
			<s:if test="searchResult == null || searchResult.isEmpty()">
				<h2>No matching sites or site locations found.</h2>
			</s:if>
			<s:else>
				<s:url var="selUrl" action="searchFilter!pick" namespace="/measurer/ajax" />
				<sjm:list
				    id="searchResultView"
				    inset="true"
				    list="searchResult"
				    listKey="top[0].id"
				    listValue="top[0].siteName"
				    listHref="%{selUrl}"
				    listParam="pickedId"
				/>
			</s:else>
		</s:if>
	</body>
</html>