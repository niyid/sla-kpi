<%@ include file="/common/taglibs.jsp"%>

<html>
<head>
	<title>Search Parameters</title>
</head>
<body>

	<div id="searchFilterFormDiv">
		<s:form id="searchFilterForm" action="searchFilter!search" namespace="/measurer/ajax" theme="xhtml" method="post">
			<s:hidden id="lat" name="lat" />
			<s:hidden id="lon" name="lon" />
			<s:hidden id="locn" name="locn" />
			<sjm:searchfield name="locationCode" label="Location Code (RFID)" />
		</s:form>
				
		<sjm:a id="searchFilterButton" button="true" buttonIcon="gear" formIds="searchFilterForm">Search</sjm:a>
	</div>
				
	<s:include value="geolocator.jsp" />
	
	<s:include value="/common/msg.jsp" />
</body>
</html>
