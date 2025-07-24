package com.vasworks.kpi.struts.measurer;

import java.io.File;
import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredFieldValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.Incident;
import com.vasworks.kpi.struts.MeasurerAction;

public class IncidentAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long incidentId;
	
	private String locationCode;
	
	private Incident entity;
	
	private List<Incident> incidents;

	private File incidentPhoto;
	
	private String incidentPhotoContentType;
	
	private String incidentPhotoFileName;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("incident_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(incidentId != null) {
			if(entity == null) {
				entity = (Incident) measurerService.find(incidentId, Incident.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.comments", message = "'Comments' is required.")
			},
			requiredFields = {
				@RequiredFieldValidator(fieldName = "incidentPhoto", message = "'Photo' is required.")
			}
		)
	public String save() {
		incidents = measurerService.saveIncident(incidentId, entity, locationCode, incidentPhoto, getUser().getId());
		
		entity = new Incident();
		incidentId = null;
		
		session.remove("incident_id");
		
		addActionMessage("Incident successfully saved.");
		
		return SUCCESS;
	}
	
	public String initNew() {
		entity = new Incident();
		incidentId = null;
		
		session.remove("incident_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(incidentId != null) {
			entity = (Incident) measurerService.find(incidentId, Incident.class);
			
			incidentId = entity.getId();
			
			locationCode = entity.getSiteLocation().getLocationCode();
			
			session.put("incident_id", incidentId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(incidentId != null) {
			measurerService.remove(incidentId, Incident.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		incidents = (List<Incident>) measurerService.list(Incident.class);
		
		return SUCCESS;
	}

	public Long getIncidentId() {
		return incidentId;
	}

	public void setIncidentId(Long measurementId) {
		this.incidentId = measurementId;
	}

	public String getLocationCode() {
		return locationCode;
	}

	public void setLocationCode(String locationCode) {
		this.locationCode = locationCode;
	}

	public Incident getEntity() {
		return entity;
	}

	public void setEntity(Incident entity) {
		this.entity = entity;
	}

	public List<Incident> getIncidents() {
		return incidents;
	}

	public File getIncidentPhoto() {
		return incidentPhoto;
	}

	public void setIncidentPhoto(File incidentPhoto) {
		this.incidentPhoto = incidentPhoto;
	}

	public String getIncidentPhotoContentType() {
		return incidentPhotoContentType;
	}

	public void setIncidentPhotoContentType(String incidentPhotoContentType) {
		this.incidentPhotoContentType = incidentPhotoContentType;
	}

	public String getIncidentPhotoFileName() {
		return incidentPhotoFileName;
	}

	public void setIncidentPhotoFileName(String incidentPhotoFileName) {
		this.incidentPhotoFileName = incidentPhotoFileName;
	}
}
