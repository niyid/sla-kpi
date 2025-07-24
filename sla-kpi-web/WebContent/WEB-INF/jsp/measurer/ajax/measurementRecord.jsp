<%@ include file="/common/taglibs.jsp"%>

<html>
	<head>
		<title>
			<s:if test="measurementId == null">Add</s:if><s:else>Edit</s:else> Measurement
		</title>
	</head>
	<body>
		<s:form id="measurementRecordForm" action="measurementRecord!save" namespace="/measurer/ajax" theme="xhtml" method="post" data-ajax="false">
			<s:hidden name="measurementId" />
			<s:hidden name="locationCode" />
			<s:hidden name="signatureId" />
			<s:hidden name="signature" id="signature" />
			<s:hidden name="signed" id="signed" />
						
			<sj:textarea name="entity.notes" label="Notes" required="true" />
			<sj:slider name="entity.measurement" label="Measurement" required="true" />
			<s:file name="photo" label="Photo" required="false" />			
			<sj:textfield name="entity.externalMeasurerName" label="Ext. Super" required="false" />
			<sj:submit id="measurementRecordButton" button="true" value="Save" buttonIcon="gear" effect="highlight" effectDuration="500" indicator="indicator" />
		</s:form>
		<div id="signatureMeasurerParent">
			<h1>Field Inspector Signature</h1>
			<div id="signatureMeasurer"></div>
			<sj:a id="resetSignatureButton" button="true" buttonIcon="refresh" dataTheme="d">Clear Signature</sj:a>
		</div>
		<s:if test="entity.signature != null">
		<div>
			<h1>Signature on File</h1>
				<div>
					<img style='border: solid 1px #4f81bd;' src='<s:url action="imageDisplay" namespace="/download"><s:param name="fileId" value="%{entity.signature.id}" /></s:url>' />
				</div>
		</div>
		</s:if>		
		<s:include value="/common/msg.jsp" />
		<script>
		
		 	$(document).on("pageinit", function() {
		        $("#signatureMeasurer").jSignature({width:500,height:150});
		        $("#signed").val('false');
		        
		        $("#signatureMeasurer").bind(
		        	    "change"
		        	    , function(event){
		        	        // 'event.target' will refer to DOM element with id "#signature"
		        	        var d = $(event.target).jSignature("getData", "native");
		        	        // if there are more than 2 strokes in the signature
		        	        // or if there is just one stroke, but it has more than 20 points
		        	        if ( d.length > 2 || ( d.length === 1 && d[0].x.length > 20 ) ){
		        	            // we show "Submit" button
		        	            // $(event.target).unbind('change')
		        	            $("#signed").val('true');
		        	        } else {
		        	            $("#signed").val('false');
		        	        }
		        	    }
		        	);
		          
		        $('#measurementRecordSubmitButton').on("click", function() {
		            var data = $('#signatureMeasurer').jSignature('getData');
		            $("#signature").val(data);
		        });

		        $('#resetSignatureButton').on("click", function() {
		        	$("#signatureMeasurer").jSignature("reset");
		        });
			    
			});		
		</script>	
	</body>
</html>