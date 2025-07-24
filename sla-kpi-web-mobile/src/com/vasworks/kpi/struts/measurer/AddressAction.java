package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredFieldValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.CountryState;
import com.vasworks.kpi.model.SiteAddress;
import com.vasworks.kpi.struts.MeasurerAction;

public class AddressAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long addressId;
	
	private Long countryStateId;
	
	private SiteAddress entity;
	
	private List<SiteAddress> siteAddresses;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("address_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(addressId != null) {
			if(entity == null) {
				entity = (SiteAddress) measurerService.find(addressId, SiteAddress.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.areaName1", message = "'Area Name' is required."),
				@RequiredStringValidator(fieldName = "entity.streetName", message = "'Street Name' is required."),
				@RequiredStringValidator(fieldName = "entity.propertyNumber", message = "'Property Number' is required.")
			},
			requiredFields = {
				@RequiredFieldValidator(fieldName = "countryStateId", message = "'State' is required.")
			}
		)
	public String save() {
		siteAddresses = measurerService.saveSiteAddress(addressId, entity, countryStateId, getUser().getId());
		
		entity = new SiteAddress();
		addressId = null;
		countryStateId = null;
		
		session.remove("address_id");
		
		addActionMessage("Address successfully saved.");
		
		return "list";
	}
	
	public String initNew() {
		entity = new SiteAddress();

		addressId = null;
		countryStateId = null;
		
		session.remove("address_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(addressId != null) {
			entity = (SiteAddress) measurerService.find(addressId, SiteAddress.class);
			
			addressId = entity.getId();
			
			countryStateId = entity.getCountryState().getId();
			
			session.put("address_id", addressId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(addressId != null) {
			measurerService.remove(addressId, SiteAddress.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		siteAddresses = (List<SiteAddress>) measurerService.list(SiteAddress.class);
		
		return SUCCESS;
	}

	public Long getAddressId() {
		return addressId;
	}

	public void setAddressId(Long addressId) {
		this.addressId = addressId;
	}

	public Long getCountryStateId() {
		return countryStateId;
	}

	public void setCountryStateId(Long countryStateId) {
		this.countryStateId = countryStateId;
	}

	public SiteAddress getEntity() {
		return entity;
	}

	public void setEntity(SiteAddress entity) {
		this.entity = entity;
	}

	public List<SiteAddress> getSiteAddresses() {
		return siteAddresses;
	}
	
	public List<CountryState> getCountryStateLov() {
		return measurerService.listDefaultCountryStates();
	}
}
