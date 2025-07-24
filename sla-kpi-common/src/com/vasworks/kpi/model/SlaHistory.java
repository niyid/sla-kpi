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

@Entity
public class SlaHistory implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -6442492096650792932L;

	private Long id;
	
	private Date entryDate;
	
	private String comment;
	
	private SlaHistoryCategory category;
	
	private SvcLevelAgrmt sla;
	
	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	@Temporal(TemporalType.TIMESTAMP)
	public Date getEntryDate() {
		return entryDate;
	}

	public void setEntryDate(Date entryDate) {
		this.entryDate = entryDate;
	}

//FIXME @Lob commented out for compatibility with PostgreSQL
//	@Lob
	@Column(columnDefinition = "text")
	public String getComment() {
		return comment;
	}

	public void setComment(String comment) {
		this.comment = comment;
	}

	@ManyToOne
	public SlaHistoryCategory getCategory() {
		return category;
	}

	public void setCategory(SlaHistoryCategory category) {
		this.category = category;
	}

	@ManyToOne
	public SvcLevelAgrmt getSla() {
		return sla;
	}

	public void setSla(SvcLevelAgrmt sla) {
		this.sla = sla;
	}
}
