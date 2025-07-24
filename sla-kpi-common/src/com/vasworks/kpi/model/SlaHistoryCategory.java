package com.vasworks.kpi.model;

import java.io.Serializable;

import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;

@Entity
public class SlaHistoryCategory implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -8151322285927254159L;

	private Long id;
	
	private String categoryName;
	
	@Id
	@GeneratedValue
	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCategoryName() {
		return categoryName;
	}

	public void setCategoryName(String categoryName) {
		this.categoryName = categoryName;
	}
}
