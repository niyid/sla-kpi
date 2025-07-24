package com.vasworks.kpi.model;

import java.io.Serializable;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
//import javax.persistence.Lob;
import javax.persistence.ManyToOne;

@Entity
public class KeyPerfIndicator implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -4632718685404311999L;

	private Long id;
	
	private String description;
	
	private SiteLocationSpec locationSpec;
	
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
	public SiteLocationSpec getLocationSpec() {
		return locationSpec;
	}

	public void setLocationSpec(SiteLocationSpec locationSpec) {
		this.locationSpec = locationSpec;
	}
}
