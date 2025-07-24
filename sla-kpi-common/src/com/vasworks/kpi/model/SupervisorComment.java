package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
//import javax.persistence.Lob;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import com.vasworks.entity.Personnel;

@Entity
public class SupervisorComment implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -1615013461868125945L;

	private Long id;
	
	private String commentText;
	
	private Date notedDate;
	
	private Measurement measurement;
	
	private Personnel personnel;

	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

//FIXME @Lob commented out for compatibility with PostgreSQL
//	@Lob
	@Column(columnDefinition = "text")
	public String getCommentText() {
		return commentText;
	}

	public void setCommentText(String comments) {
		this.commentText = comments;
	}

	@Temporal(TemporalType.TIMESTAMP)
	public Date getNotedDate() {
		return notedDate;
	}

	public void setNotedDate(Date notedDate) {
		this.notedDate = notedDate;
	}

	@ManyToOne
	public Measurement getMeasurement() {
		return measurement;
	}

	public void setMeasurement(Measurement measurement) {
		this.measurement = measurement;
	}

	@ManyToOne
	public Personnel getPersonnel() {
		return personnel;
	}

	public void setPersonnel(Personnel personnel) {
		this.personnel = personnel;
	}
}
