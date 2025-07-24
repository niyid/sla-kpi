package com.vasworks.kpi.struts.measurer;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import com.vasworks.kpi.model.Incident;

public class IncidentPhotoAction extends MeasurementAction {
	public static final Log LOG = LogFactory.getLog(IncidentPhotoAction.class);
	/**
	 * 
	 */
	private static final long serialVersionUID = 4138071251332140102L;	
	
	private String contentDisposition;
	
	private InputStream inputStream;
	
	private String contentType;
	
	private Long incidentId;
	
	private String fileExtension;

	@Override
	public String execute() {
		LOG.debug("execute()");
		
		StringBuilder b = new StringBuilder("inline;filename=");		
		b.append("\"");
		b.append(System.nanoTime());
		b.append(".");
		b.append(fileExtension != null ? fileExtension : "jpg");
		b.append("\"");
		
		contentDisposition = b.toString();
		
		byte[] rawFileData = getFilePhoto();
		
		if(rawFileData != null) {
			inputStream = new ByteArrayInputStream(rawFileData);
		}
		
		return SUCCESS;
	}

	public byte[] getFilePhoto() {
		LOG.debug("getFilePhoto()");
		byte[] photoData = null;
		if(incidentId != null) {
			Incident data = (Incident) measurerService.find(incidentId, Incident.class);
			
			contentType = "image/jpeg";
			
			fileExtension = ".jpg";
			
			photoData = data.getPhoto();
		}
		
		if(photoData != null) {
			LOG.debug("photoData.length: " + photoData.length);
		}
		
		return photoData;
	}

	public InputStream getInputStream() {
		return inputStream;
	}

	public String getContentDisposition() {
		return contentDisposition;
	}
	
	public String getContentType() {
		return contentType;
	}

	public Long getIncidentId() {
		return incidentId;
	}

	public void setIncidentId(Long memberId) {
		this.incidentId = memberId;
	}
}
