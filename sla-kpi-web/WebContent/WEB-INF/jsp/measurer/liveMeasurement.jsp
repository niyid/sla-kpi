<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>Live Measurements</title>
	</head>
	<body>
		<s:url var="liveMeasurementListUrl" action="measurementList" namespace="/measurer/ajax" />
		
		<sj:div id="liveMeasurementListDiv" href="%{liveMeasurementListUrl}" reloadTopics="reloadLiveMeasurementListDiv" />
		<script type="text/javascript">
		     var auto = setInterval(function() {
		          $('#liveMeasurementListDiv').publish('reloadLiveMeasurementListDiv');
		     }, 20000); // refresh every 10000 milliseconds
		</script>
	
		<sj:dialog id="measurementDetailDialog" autoOpen="false" modal="true" title="Measurement Details" width="1000" />
		<sj:dialog id="commentsDialog" autoOpen="false" modal="true" title="List of Comments" width="1000" />
	</body>
</html>