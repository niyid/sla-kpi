package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;

@Entity
public class SiteLocation implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 5724228848103431071L;
	
	private String locationCode;
	
	private String locationName;
	
	private Boolean active;
	
	private Site site;
	
	private List<SiteLocationSpec> locationSpecs;
	
	private List<Incident> incidents;

	@Id
	public String getLocationCode() {
		return locationCode;
	}

	public void setLocationCode(String locationCode) {
		this.locationCode = locationCode;
	}

	public String getLocationName() {
		return locationName;
	}

	public void setLocationName(String locationName) {
		this.locationName = locationName;
	}

	public Boolean getActive() {
		return active;
	}

	public void setActive(Boolean active) {
		this.active = active;
	}

	@ManyToOne
	public Site getSite() {
		return site;
	}

	public void setSite(Site site) {
		this.site = site;
	}

	@OneToMany(mappedBy = "siteLocation")
	public List<SiteLocationSpec> getLocationSpecs() {
		return locationSpecs;
	}

	public void setLocationSpecs(List<SiteLocationSpec> locationSpecs) {
		this.locationSpecs = locationSpecs;
	}

	@OneToMany(mappedBy = "siteLocation")
	public List<Incident> getIncidents() {
		return incidents;
	}

	public void setIncidents(List<Incident> incidents) {
		this.incidents = incidents;
	}
}
