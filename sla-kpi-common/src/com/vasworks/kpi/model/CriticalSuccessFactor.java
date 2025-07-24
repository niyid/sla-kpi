package com.vasworks.kpi.model;

import java.io.Serializable;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
//import javax.persistence.Lob;
import javax.persistence.ManyToOne;

@Entity
public class CriticalSuccessFactor implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3966643253535092281L;

	private Long id;
	
	private String description;
	
	private FacilityMgtCategory mgtCategory;
	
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
	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	@ManyToOne
	public FacilityMgtCategory getMgtCategory() {
		return mgtCategory;
	}

	public void setMgtCategory(FacilityMgtCategory mgtCategory) {
		this.mgtCategory = mgtCategory;
	}
}
