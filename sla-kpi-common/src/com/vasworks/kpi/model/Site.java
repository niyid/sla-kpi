package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;

@Entity
public class Site implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -3354333280648463342L;

	private Long id;
	
	private String siteName;
	
	private Double coordLat;
	
	private Double coordLon;
	
	private String coordLoc;
	
	private Boolean active;
	
	private SiteAddress siteAddress;
	
	private Client client;
	
	private List<SiteLocation> locations;

	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getSiteName() {
		return siteName;
	}

	public void setSiteName(String siteName) {
		this.siteName = siteName;
	}

	public Double getCoordLat() {
		return coordLat;
	}

	public void setCoordLat(Double coordLat) {
		this.coordLat = coordLat;
	}

	public Double getCoordLon() {
		return coordLon;
	}

	public void setCoordLon(Double coordLon) {
		this.coordLon = coordLon;
	}

	public String getCoordLoc() {
		return coordLoc;
	}

	public void setCoordLoc(String coordLoc) {
		this.coordLoc = coordLoc;
	}

	public Boolean getActive() {
		return active;
	}

	public void setActive(Boolean active) {
		this.active = active;
	}

	@ManyToOne
	public SiteAddress getSiteAddress() {
		return siteAddress;
	}

	public void setSiteAddress(SiteAddress siteAddress) {
		this.siteAddress = siteAddress;
	}

	@ManyToOne
	public Client getClient() {
		return client;
	}

	public void setClient(Client client) {
		this.client = client;
	}

	@OneToMany(mappedBy = "site")
	public List<SiteLocation> getLocations() {
		return locations;
	}

	public void setLocations(List<SiteLocation> locations) {
		this.locations = locations;
	}
}
