<%@ include file="/common/taglibs.jsp"%>

<html>
<head>
	<title>Select Location</title>
</head>
<body>
	<s:form id="selLocForm" action="mapLoc!selLoc" validate="true" method="post" namespace="/" theme="xhtml">
			<sjm:a id="nextButton" button="true" buttonIcon="arrow-r" formIds="selLocForm">Next</sjm:a>
			<s:hidden id="lat" name="lat" />
			<s:hidden id="lon" name="lon" />
			<s:hidden id="locn" name="locn" />
	</s:form>
	<div id="mapCanvas" class="item rounded" style="width:100%;height:400px"></div>
	

		<script type="text/javascript">
			$(function() {
				$('#mapCanvas').gmap().bind('init', function(evt, map) {
					$('#mapCanvas').gmap('getCurrentPosition', function(position, status) {
						if ( status === 'OK' ) {
							var clientPosition = new google.maps.LatLng(position.coords.latitude, position.coords.longitude);
							$('#mapCanvas').gmap('addMarker', {'position': clientPosition, 'bounds': true, 'draggable' : true}, function(map, marker) {								
								findLocation(marker.getPosition(), marker);
							}).dragend( function(event) {
								findLocation(event.latLng, this);
							});														
							
							$('#mapCanvas').gmap('option', 'zoom', 14);
						}
					});   
				});
			});
			
			function findLocation(location, marker) {
				$('#mapCanvas').gmap('search', {'location': location}, function(results, status) {
					if ( status === 'OK' ) {
						var locnStr = '';
						$.each(results[0].address_components, function(i,v) {
							if ( v.types[0] == "sublocality") {
								locnStr += (v.long_name);
							} else if ( v.types[0] == "administrative_area_level_1" || 
								 v.types[0] == "administrative_area_level_2" ) {
								locnStr += (', ' + v.long_name);
							} else if ( v.types[0] == "country") {
								locnStr += (', ' + v.long_name);
							}
						});
						$('#locn').val(locnStr);
						$('#lat').val(location.lat());
						$('#lon').val(location.lng());
						marker.setTitle(locnStr);
					}
				});
			}
			
		</script>
</body>
</html>
