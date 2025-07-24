package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredFieldValidator;
import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.Client;
import com.vasworks.kpi.model.Site;
import com.vasworks.kpi.model.SiteAddress;
import com.vasworks.kpi.struts.MeasurerAction;

public class SiteAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long siteId;
	
	private Long addressId;
	
	private Long clientId;
	
	private Site entity;
	
	private List<Site> sites;
	
	private String locn;
	
	private Double lat;
	
	private Double lon;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("site_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(siteId != null) {
			if(entity == null) {
				entity = (Site) measurerService.find(siteId, Site.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.siteName", message = "'Name' is required.")
			},
			requiredFields = {
				@RequiredFieldValidator(fieldName = "addressId", message = "'Address' is required."),
				@RequiredFieldValidator(fieldName = "clientId", message = "'Client' is required.")
			}
		)
	public String save() {
		entity.setCoordLat(lat);
		entity.setCoordLon(lon);
		entity.setCoordLoc(locn);
		sites = measurerService.saveSite(siteId, entity, addressId, clientId, getUser().getId());
		
		entity = null;
		siteId = null;
		addressId = null;
		clientId = null;
		
		session.remove("site_id");
		
		addActionMessage("Site successfully saved.");
		
		return "list";
	}
	
	public String initNew() {
		entity = new Site();
		
		siteId = null;
		addressId = null;
		clientId = null;
		
		session.remove("site_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(siteId != null) {
			entity = (Site) measurerService.find(siteId, Site.class);
			
			siteId = entity.getId();
			addressId = entity.getSiteAddress().getId();
			clientId = entity.getClient().getId();
			session.put("site_id", siteId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(siteId != null) {
			measurerService.remove(siteId, Site.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		
		sites = (List<Site>) measurerService.list(Site.class);
		
		return SUCCESS;
	}

	public Long getSiteId() {
		return siteId;
	}

	public void setSiteId(Long siteId) {
		this.siteId = siteId;
	}

	public Long getAddressId() {
		return addressId;
	}

	public void setAddressId(Long addressId) {
		this.addressId = addressId;
	}

	public Long getClientId() {
		return clientId;
	}

	public void setClientId(Long clientId) {
		this.clientId = clientId;
	}

	public Site getEntity() {
		return entity;
	}

	public void setEntity(Site entity) {
		this.entity = entity;
	}

	public List<Site> getSites() {
		return sites;
	}
	
	@SuppressWarnings("unchecked")
	public List<SiteAddress> getSiteAddressLov() {
		return (List<SiteAddress>) measurerService.list(SiteAddress.class);
	}
	
	
	@SuppressWarnings("unchecked")
	public List<Client> getClientLov() {
		return (List<Client>) measurerService.list(Client.class);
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
}
