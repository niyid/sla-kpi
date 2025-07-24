package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
//import javax.persistence.Lob;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import com.vasworks.entity.Personnel;

@Entity
public class Measurement implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -4049091524986723130L;

	private Long id;
	
	private Integer measurement;
	
	private Integer targetOnDay;
	
	private String notes;
	
	private String externalMeasurerName;
	
	private Date measureDate;
	
	private Personnel measurer;
	
	private KeyPerfIndicator kpi;

	private ImageFile photo;
	
	private ImageFile signature;
	
	private List<SupervisorComment> comments;
	
	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Integer getMeasurement() {
		return measurement;
	}

	public void setMeasurement(Integer measurement) {
		this.measurement = measurement;
	}

	public Integer getTargetOnDay() {
		return targetOnDay;
	}

	public void setTargetOnDay(Integer targetOnDay) {
		this.targetOnDay = targetOnDay;
	}

	//FIXME @Lob commented out for compatibility with PostgreSQL
//	@Lob
	@Column(columnDefinition = "text")
	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public String getExternalMeasurerName() {
		return externalMeasurerName;
	}

	public void setExternalMeasurerName(String externalMeasurerName) {
		this.externalMeasurerName = externalMeasurerName;
	}

	@Temporal(TemporalType.TIMESTAMP)
	public Date getMeasureDate() {
		return measureDate;
	}

	public void setMeasureDate(Date measureDate) {
		this.measureDate = measureDate;
	}

	@ManyToOne
	public Personnel getMeasurer() {
		return measurer;
	}

	public void setMeasurer(Personnel measurer) {
		this.measurer = measurer;
	}

	@ManyToOne
	public KeyPerfIndicator getKpi() {
		return kpi;
	}

	public void setKpi(KeyPerfIndicator kpi) {
		this.kpi = kpi;
	}

	@OneToOne
	public ImageFile getPhoto() {
		return photo;
	}

	public void setPhoto(ImageFile photo) {
		this.photo = photo;
	}

	@OneToOne
	public ImageFile getSignature() {
		return signature;
	}

	public void setSignature(ImageFile signature) {
		this.signature = signature;
	}

	@OneToMany(mappedBy = "measurement")
	public List<SupervisorComment> getComments() {
		return comments;
	}

	public void setComments(List<SupervisorComment> comments) {
		this.comments = comments;
	}
}
