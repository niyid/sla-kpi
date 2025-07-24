package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredFieldValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.Site;
import com.vasworks.kpi.model.SiteLocation;
import com.vasworks.kpi.struts.MeasurerAction;

public class SiteLocationAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private String locationCode;
	
	private Long siteId;
	
	private SiteLocation entity;
	
	private List<SiteLocation> siteLocations;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("location_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(locationCode != null) {
			if(entity == null) {
				entity = (SiteLocation) measurerService.find(locationCode, SiteLocation.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.locationCode", message = "'Code' is required."),
				@RequiredStringValidator(fieldName = "entity.locationName", message = "'Name' is required.")
			},
			requiredFields = {
				@RequiredFieldValidator(fieldName = "siteId", message = "'Site' is required.")
			}
		)
	public String save() {
		siteLocations = measurerService.saveSiteLocation(locationCode, entity, siteId, getUser().getId());
		
		entity = new SiteLocation();
		locationCode = null;
		
		session.remove("location_id");
		
		addActionMessage("Location successfully saved.");
		
		return "list";
	}
	
	public String initNew() {
		entity = new SiteLocation();

		locationCode = null;
		
		session.remove("location_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(locationCode != null) {
			entity = (SiteLocation) measurerService.find(locationCode, SiteLocation.class);
			
			locationCode = entity.getLocationCode();
			
			siteId = entity.getSite().getId();
			
			session.put("location_id", locationCode);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(locationCode != null) {
			measurerService.remove(locationCode, SiteLocation.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		siteLocations = (List<SiteLocation>) measurerService.list(SiteLocation.class);
		
		return SUCCESS;
	}
	
	public String searchList() {
		siteLocations =  measurerService.listSiteLocations(siteId);
		
		return SUCCESS;
	}
	
	public String getLocationCode() {
		return locationCode;
	}

	public void setLocationCode(String addressId) {
		this.locationCode = addressId;
	}

	public Long getSiteId() {
		return siteId;
	}

	public void setSiteId(Long countryStateId) {
		this.siteId = countryStateId;
	}

	public SiteLocation getEntity() {
		return entity;
	}

	public void setEntity(SiteLocation entity) {
		this.entity = entity;
	}

	public List<SiteLocation> getSiteLocations() {
		return siteLocations;
	}
	
	@SuppressWarnings("unchecked")
	public List<Site> getSiteLov() {
		return (List<Site>) measurerService.list(Site.class);
	}
}
