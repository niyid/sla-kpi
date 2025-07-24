package com.vasworks.kpi.struts.json;

import java.util.List;

import com.vasworks.kpi.model.CountryState;
import com.vasworks.kpi.struts.MeasurerAction;

public class CountryStateSelectionAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = -7456957464885980469L;
	
	private String countryName;
	
	private List<CountryState> countryStateLov;
	
	public String getJSON() {
	    return execute();
	}
		
	public List<CountryState> getCountryStateLov() {
		return countryStateLov;
	}
	
	@Override
	public String execute() {
		countryName = measurerService.fetchDefaultCountry().getCountryName();
		
		countryStateLov = measurerService.listCountryStates(countryName);
		
		return SUCCESS;
	}

	public String getCountryName() {
		return countryName;
	}

	public void setCountryName(String countryName) {
		this.countryName = countryName;
	}
}
