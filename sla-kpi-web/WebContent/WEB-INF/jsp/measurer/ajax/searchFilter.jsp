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
			<s:textfield name="locationCode" label="Location Code (RFID)" />
			<sj:submit id="searchFilterButton" button="true" value="Search" buttonIcon="gear" effect="highlight" effectDuration="500" indicator="indicator" />
		</s:form>
	</div>
				
	<s:include value="geolocator.jsp" />
	
	<s:include value="/common/msg.jsp" />
</body>
</html>
