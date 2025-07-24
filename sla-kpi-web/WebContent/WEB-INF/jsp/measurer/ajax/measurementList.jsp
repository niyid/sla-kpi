<%@ include file="/common/taglibs.jsp"%>

	<table>
		<tr>
			<td class="windowHeader">Real-time Measurements</td>
		</tr>
		<tr>
			<td class="windowPanel">
			<div>		
				<table>
					<tr>
						<td>
						<div id="itemInnerDiv" style="border: solid 1px #4f81bd; background: #ffffff; padding: 4px; height: 250px; overflow: auto;">
							<s:if test="measurements == null || measurements.isEmpty()">
								No measurements available at this time.
							</s:if>
							<s:else>
							<table class="data-listing">
								<thead>
									<tr>
										<td>Location</td>
										<td>Measurement</td>
										<td>Time</td>
										<td>Measurer</td>
										<td>Measurement Details</td>
										<td>Comments</td>
									</tr>
								</thead>
								<s:iterator value="measurements" var="resultRow">
									<tr>
										<td><s:property value="kpi.locationSpec.siteLocation.locationName" /></td>
										<td><s:property value="measurement" />%</td>
										<td><s:date name="measureDate" format="dd/MM/yyyy HH:mm" /></td>
										<td><s:property value="measurer.fullName" /></td>
										<td>
											<s:url var="measurementDetailUrl" action="measurementDetails" namespace="/measurer/ajax">
												<s:param name="measurementId" value="%{id}" />
											</s:url>
											<sj:a button="false" buttonIcon="ui-icon-gear" href="%{measurementDetailUrl}" openDialog="measurementDetailDialog">Details</sj:a>
										</td>
										<td>
											<s:url var="commentRecordUrl" action="commentRecord" namespace="/measurer/ajax">
												<s:param name="measurementId" value="%{id}" />
											</s:url>
											<sj:a button="false" buttonIcon="ui-icon-gear" href="%{commentRecordUrl}" openDialog="commentsDialog">Comments</sj:a>
										</td>
									</tr>
								</s:iterator>
							</table>
							</s:else>
						</div>
						</td>
					</tr>
				</table>
				</div>
			</td>
		</tr>		
	</table>
