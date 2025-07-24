package com.vasworks.kpi.struts.measurer;

import java.io.File;
import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredFieldValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.Measurement;
import com.vasworks.kpi.struts.MeasurerAction;

public class MeasurementAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long measurementId;
	
	private String locationCode;

	private Long signatureId;
	
	private Long photoId;
	
	private String signature;
	
	private boolean signed;
	
	private File photo;
	
	private String photoContentType;
	
	private String photoFileName;
	
	private Measurement entity;
	
	private List<Measurement> measurements;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("measurement_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(measurementId != null) {
			if(entity == null) {
				entity = (Measurement) measurerService.find(measurementId, Measurement.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.notes", message = "'Notes' is required.")
			},
			requiredFields = {
				@RequiredFieldValidator(fieldName = "entity.measurement", message = "'Measurement' is required.")
			}
		)
	public String save() {
		measurements = measurerService.saveMeasurement(measurementId, entity, locationCode, getUser().getId());
		
		entity = new Measurement();
		measurementId = null;
		
		session.remove("measurement_id");
		
		addActionMessage("Measurement successfully saved.");
		
		return "list";
	}
	
	public String initNew() {
		entity = new Measurement();
		measurementId = null;
		signatureId = null;
		photoId = null;
		
		session.remove("measurement_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(measurementId != null) {
			entity = (Measurement) measurerService.find(measurementId, Measurement.class);
			
			signatureId = entity.getSignature() != null ? entity.getSignature().getId() : null;
			photoId = entity.getPhoto() != null ? entity.getPhoto().getId() : null;
			
			if(entity.getKpi() != null && entity.getKpi().getLocationSpec() != null && entity.getKpi().getLocationSpec().getSiteLocation() != null) {
				locationCode = entity.getKpi().getLocationSpec().getSiteLocation().getLocationCode();
			}
			
			session.put("measurement_id", measurementId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(measurementId != null) {
			measurerService.remove(measurementId, Measurement.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		measurements = (List<Measurement>) measurerService.list(Measurement.class);
		
		return SUCCESS;
	}

	public Long getMeasurementId() {
		return measurementId;
	}

	public void setMeasurementId(Long measurementId) {
		this.measurementId = measurementId;
	}

	public String getLocationCode() {
		return locationCode;
	}

	public void setLocationCode(String locationCode) {
		this.locationCode = locationCode;
	}

	public Measurement getEntity() {
		return entity;
	}

	public void setEntity(Measurement entity) {
		this.entity = entity;
	}

	public List<Measurement> getMeasurements() {
		return measurements;
	}

	public Long getSignatureId() {
		return signatureId;
	}

	public void setSignatureId(Long signatureId) {
		this.signatureId = signatureId;
	}

	public Long getPhotoId() {
		return photoId;
	}

	public void setPhotoId(Long photoId) {
		this.photoId = photoId;
	}

	public String getSignature() {
		return signature;
	}

	public void setSignature(String signature) {
		this.signature = signature;
	}

	public boolean isSigned() {
		return signed;
	}

	public void setSigned(boolean signed) {
		this.signed = signed;
	}

	public File getPhoto() {
		return photo;
	}

	public void setPhoto(File photo) {
		this.photo = photo;
	}

	public String getPhotoContentType() {
		return photoContentType;
	}

	public void setPhotoContentType(String photoContentType) {
		this.photoContentType = photoContentType;
	}

	public String getPhotoFileName() {
		return photoFileName;
	}

	public void setPhotoFileName(String photoFileName) {
		this.photoFileName = photoFileName;
	}
	
}
