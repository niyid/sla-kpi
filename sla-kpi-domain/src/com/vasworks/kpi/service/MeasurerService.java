package com.vasworks.kpi.service;

import java.io.File;
import java.util.List;

import com.vasworks.entity.Country;
import com.vasworks.kpi.model.Client;
import com.vasworks.kpi.model.CountryState;
import com.vasworks.kpi.model.CriticalSuccessFactor;
import com.vasworks.kpi.model.FacilityMgtCategory;
import com.vasworks.kpi.model.Incident;
import com.vasworks.kpi.model.KeyPerfIndicator;
import com.vasworks.kpi.model.Measurement;
import com.vasworks.kpi.model.Site;
import com.vasworks.kpi.model.SiteAddress;
import com.vasworks.kpi.model.SiteLocation;
import com.vasworks.kpi.model.SiteLocationSpec;
import com.vasworks.kpi.model.SlaHistory;
import com.vasworks.kpi.model.SupervisorComment;
import com.vasworks.kpi.model.SvcLevelAgrmt;
import com.vasworks.service.DaoService;

public interface MeasurerService extends DaoService {
	
    static final String JAI_STREAM_ACTION = "stream";
 
    static final String JAI_SUBSAMPLE_AVERAGE_ACTION = "SubsampleAverage";
    
    static final String JAI_ENCODE_ACTION = "encode";
    
    static final double EARTH_RADIUS = 6371;
	
	static final String LIST_COUNTRY_STATES = "select o from CountryState o where o.country.countryCode = :countryCode";
	
	static final String LIST_ADDRESSES_FOR_STATE = "select o from SiteAddress o where o.countryState.id = :countryStateId";
	
	/**
	 * 
	 * @param measurementId
	 * @param measurement
	 * @param locationCode 
	 * @param userId
	 * @return
	 */
	List<Measurement> saveMeasurement(Long measurementId, Measurement measurement, String locationCode, Long userId);
	
	/**
	 * 
	 * @param slaId
	 * @param sla
	 * @param userId
	 * @return
	 */
	List<SlaHistory> saveSla(Long slaId, SvcLevelAgrmt sla, Long userId);
	
	/**
	 * 
	 * @param slaId
	 * @param slaHistory
	 * @param userId
	 * @return
	 */
	List<SlaHistory> saveSlaRevision(Long slaId, SlaHistory slaHistory, Long userId);

	/**
	 * 
	 * @param siteId
	 * @param site
	 * @param addressId
	 * @param clientId
	 * @param userId
	 * @return
	 */
	List<Site> saveSite(Long siteId, Site site, Long addressId, Long clientId, Long userId);
	
	/**
	 * 
	 * @param addressId
	 * @param address
	 * @param countryStateId
	 * @param userId
	 * @return
	 */
	List<SiteAddress> saveSiteAddress(Long addressId, SiteAddress address, Long countryStateId, Long userId);
	
	/**
	 * 
	 * @param locationCode
	 * @param location
	 * @param siteId
	 * @param userId
	 * @return
	 */
	List<SiteLocation> saveSiteLocation(String locationCode, SiteLocation location, Long siteId, Long userId);
	
	/**
	 * 
	 * @param specId
	 * @param spec
	 * @param locationId
	 * @param userId
	 * @return
	 */
	List<SiteLocationSpec> saveLocationSpec(Long specId, SiteLocationSpec spec, Long locationId, Long userId);
	
	/**
	 * 
	 * @param clientId
	 * @param client
	 * @param userId
	 * @return
	 */
	List<Client> saveClient(Long clientId, Client client, Long userId);
	
	/**
	 * 
	 * @param csfId
	 * @param csf
	 * @param mgtCatId
	 * @param userId
	 * @return
	 */
	List<CriticalSuccessFactor> saveCsf(Long csfId, CriticalSuccessFactor csf, Long mgtCatId, Long userId);
	
	/**
	 * 
	 * @param categoryId
	 * @param category
	 * @param userId
	 * @return
	 */
	List<FacilityMgtCategory> saveFmCategory(Long categoryId, FacilityMgtCategory category, Long userId);
	
	/**
	 * 
	 * @param kpiId
	 * @param kpi
	 * @param locSpecId
	 * @param userId
	 * @return
	 */
	List<KeyPerfIndicator> saveKpi(Long kpiId, KeyPerfIndicator kpi, Long locSpecId, Long userId);
	
	/**
	 * 
	 * @param incidentId
	 * @param incident
	 * @param locationCode
	 * @param photoFile
	 * @param userId
	 * @return
	 */
	List<Incident> saveIncident(Long incidentId, Incident incident, String locationCode, File photoFile, Long userId);
	
	/**
	 * 
	 * @param countryCode
	 * @return
	 */
	List<CountryState> listCountryStates(String countryCode);

	/**
	 * 
	 * @param siteId
	 * @return
	 */
	List<SiteLocation> listSiteLocations(Long siteId);
	
	/**
	 * 
	 * @param countryStateId
	 * @return
	 */
	List<SiteAddress> listSiteAddress(Long countryStateId);
	
	/**
	 * 
	 * @param clientId
	 * @return
	 */
	List<Site> listClientSites(Long clientId);

	/**
	 * 
	 * @param slaId
	 * @return
	 */
	List<SlaHistory> listSlaHistory(Long slaId);
	
	/**
	 * 
	 * @param locationCode
	 * @return
	 */
	List<Incident> listIncidents(String locationCode);
	
	/**
	 * 
	 * @param locationCode
	 * @return
	 */
	List<Measurement> listMeasurement(String locationCode);

	/**
	 * 
	 * @param userId
	 * @param lat
	 * @param lon
	 * @param page
	 * @param pageSize
	 * @return
	 */
	List<?> matchSites(Long userId, Double lat, Double lon, int page, int pageSize);

	/**
	 * 
	 * @return
	 */
	List<CountryState> listDefaultCountryStates();
	
	/**
	 * 
	 * @return
	 */
	Country fetchDefaultCountry();

	/**
	 * 
	 * @param commentId
	 * @param comment
	 * @param measurementId
	 * @param id
	 * @return
	 */
	List<SupervisorComment> saveSupervisorComment(Long commentId, SupervisorComment comment, Long measurementId, Long userId);

	/**
	 * 
	 * @param measurementId
	 * @return
	 */
	List<SupervisorComment> listSupervisorComments(Long measurementId);
}
