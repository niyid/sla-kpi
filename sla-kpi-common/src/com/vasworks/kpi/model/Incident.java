package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.Date;

import javax.persistence.Basic;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
//import javax.persistence.Lob;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

import com.vasworks.entity.Personnel;

@Entity
public class Incident implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -1615013461868125945L;

	private Long id;
	
	private String comments;
	
	private byte[] photo;
	
	private Date notedDate;
	
	private SiteLocation siteLocation;
	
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
	public String getComments() {
		return comments;
	}

	public void setComments(String comments) {
		this.comments = comments;
	}

//FIXME @Lob commented out for compatibility with PostgreSQL
//	@Lob
	@Column(length = 15000)
	@Basic(fetch = FetchType.LAZY)
	public byte[] getPhoto() {
		return photo;
	}

	public void setPhoto(byte[] photo) {
		this.photo = photo;
	}

	@Temporal(TemporalType.TIMESTAMP)
	public Date getNotedDate() {
		return notedDate;
	}

	public void setNotedDate(Date notedDate) {
		this.notedDate = notedDate;
	}

	@ManyToOne
	public SiteLocation getSiteLocation() {
		return siteLocation;
	}

	public void setSiteLocation(SiteLocation siteLocation) {
		this.siteLocation = siteLocation;
	}

	@ManyToOne
	public Personnel getPersonnel() {
		return personnel;
	}

	public void setPersonnel(Personnel personnel) {
		this.personnel = personnel;
	}
}
