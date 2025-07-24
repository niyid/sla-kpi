package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.vasworks.kpi.model.Site;
import com.vasworks.kpi.model.SiteLocation;
import com.vasworks.kpi.struts.MeasurerAction;

public class SearchAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private List<?> searchResult;
	
	private String locationCode;
	
	private Long pickedId;
	
	private Object entity;
	
	private String locn;
	
	private Double lat;
	
	private Double lon;

	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		
		return SUCCESS;
	}
	
	public String pick() {
		session.put("item_id", pickedId);
		
		LOG.debug("pickedId (pick): " + pickedId, "SearchAction");
		
		if(pickedId != null) {
			entity = measurerService.find(pickedId, Site.class);
		}
		
		return "siteDetails";
	}

	public String search() {
		LOG.debug("search: " + " lat=" + lat + " lon=" + lon);
		
		String returnValue = "list";
		
		if(lat != null && lon != null) {
			session.put("lat", lat);
			session.put("lon", lon);
		} else if(session.get("lat") != null && session.get("lon") != null) {
			lat = (Double) session.get("lat");
			lon = (Double) session.get("lon");
		}
		
		if(locationCode != null) {
			session.put("location_code", locationCode);
		}
		
		if(session.get("location_code") != null) {
			locationCode = (String) session.get("location_code");
		}
		
		if(locationCode == null || locationCode.isEmpty()) {
			searchResult = measurerService.matchSites(getBasketId(), lat, lon, 1, 100);
		} else {
			entity = measurerService.find(locationCode, SiteLocation.class);
			if(entity != null) {
				returnValue = "siteLocationDetails";
			} else {
				addActionError("No matching site location found for code '" + locationCode + "'.");
				return ERROR;
			}
		}
		
		return returnValue;
	}
	
	public String getLocationCode() {
		return locationCode;
	}

	public void setLocationCode(String param) {
		this.locationCode = param;
	}

	public List<?> getSearchResult() {
		return searchResult;
	}
	
	public void setPickedId(Long pickedId) {
		this.pickedId = pickedId;
	}

	public Long getPickedId() {
		return pickedId;
	}

	public String getLocn() {
		return locn;
	}

	public void setLocn(String locn) {
		this.locn = locn;
	}

	public Double getLat() {
		return lat;
	}

	public void setLat(Double lat) {
		this.lat = lat;
	}

	public Double getLon() {
		return lon;
	}

	public void setLon(Double lon) {
		this.lon = lon;
	}
	
	public Object getEntity() {
		return entity;
	}
}
