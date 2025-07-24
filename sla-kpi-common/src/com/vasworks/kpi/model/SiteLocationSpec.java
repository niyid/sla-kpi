package com.vasworks.kpi.model;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.ManyToMany;
import javax.persistence.ManyToOne;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;

@Entity
public class SiteLocationSpec implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = 5139207749706366235L;

	private Long id;
	
	private Date periodStart;
	
	private Date periodEnd;
	
	private SiteLocation siteLocation;
	
	private CriticalSuccessFactor csf;
	
	private SvcLevelAgrmt sla;
	
	private List<WeekDay> activeDays;
	
	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	@Temporal(TemporalType.TIME)
	public Date getPeriodStart() {
		return periodStart;
	}

	public void setPeriodStart(Date periodStart) {
		this.periodStart = periodStart;
	}

	@Temporal(TemporalType.TIME)
	public Date getPeriodEnd() {
		return periodEnd;
	}

	public void setPeriodEnd(Date periodEnd) {
		this.periodEnd = periodEnd;
	}

	@ManyToOne
	public SiteLocation getSiteLocation() {
		return siteLocation;
	}

	public void setSiteLocation(SiteLocation siteLocation) {
		this.siteLocation = siteLocation;
	}

	@ManyToOne
	public CriticalSuccessFactor getCsf() {
		return csf;
	}

	public void setCsf(CriticalSuccessFactor csf) {
		this.csf = csf;
	}

	@ManyToOne
	public SvcLevelAgrmt getSla() {
		return sla;
	}

	public void setSla(SvcLevelAgrmt sla) {
		this.sla = sla;
	}

	@ManyToMany
	public List<WeekDay> getActiveDays() {
		return activeDays;
	}

	public void setActiveDays(List<WeekDay> activeDays) {
		this.activeDays = activeDays;
	}
}
