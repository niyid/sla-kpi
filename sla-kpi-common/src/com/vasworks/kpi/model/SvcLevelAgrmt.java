package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;

@Entity
public class SvcLevelAgrmt implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 2202819682815653679L;

	private Long id;
	
	private String documentName;
	
	private Site site;
	
	private List<SlaHistory> revisions;
	
	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getDocumentName() {
		return documentName;
	}

	public void setDocumentName(String documentName) {
		this.documentName = documentName;
	}

	@ManyToOne
	public Site getSite() {
		return site;
	}

	public void setSite(Site site) {
		this.site = site;
	}

	@OneToMany(mappedBy = "sla")
	public List<SlaHistory> getRevisions() {
		return revisions;
	}

	public void setRevisions(List<SlaHistory> revisions) {
		this.revisions = revisions;
	}
}
