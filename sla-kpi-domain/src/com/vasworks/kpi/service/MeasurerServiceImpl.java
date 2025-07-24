package com.vasworks.kpi.service;

import java.awt.RenderingHints;
import java.awt.image.renderable.ParameterBlock;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

import javax.media.jai.JAI;
import javax.media.jai.OpImage;
import javax.media.jai.RenderedOp;
import javax.persistence.Query;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.transaction.annotation.Transactional;

import com.sun.media.jai.codec.SeekableStream;
import com.vasworks.entity.Country;
import com.vasworks.entity.Personnel;
import com.vasworks.kpi.model.Client;
import com.vasworks.kpi.model.CountryState;
import com.vasworks.kpi.model.CriticalSuccessFactor;
import com.vasworks.kpi.model.FacilityMgtCategory;
import com.vasworks.kpi.model.GeoLocation;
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
import com.vasworks.service.DaoServiceImpl;

@Transactional
public class MeasurerServiceImpl extends DaoServiceImpl implements MeasurerService {
	
	private static HashMap<String, String> IMAGE_ENCODING_TYPE_MAP = new HashMap<String, String>();
	
	static {
		System.setProperty("com.sun.media.jai.disableMediaLib", "true");
		
		IMAGE_ENCODING_TYPE_MAP.put("JPEG", "image/jpeg:jpg");
		IMAGE_ENCODING_TYPE_MAP.put("GIF", "image/gif:gif");
		IMAGE_ENCODING_TYPE_MAP.put("TIFF", "image/tiff:tif");
		IMAGE_ENCODING_TYPE_MAP.put("PNG", "image/png:png");
		IMAGE_ENCODING_TYPE_MAP.put("BMP", "image/bmp:bmp");		
	}
	
	public static final Log LOG = LogFactory.getLog(MeasurerServiceImpl.class);
	@Override
	public List<Measurement> saveMeasurement(Long measurementId, Measurement measurement, String locationCode, Long userId) {
		LOG.debug("saveMeasurement - " + measurementId + " " + measurement + " " + locationCode + " " + userId);
		
		SiteLocation location = (SiteLocation) find(locationCode, SiteLocation.class);
		
		location.getLocationSpecs();

		if(measurementId != null) {
			measurement.setId(measurementId);
			update(measurement, userId);
		} else {
			measurement.setMeasureDate(new Date());
			insert(measurement, userId);
		}
		
		return listMeasurement(locationCode);
	}

	@Override
	public List<SlaHistory> saveSla(Long slaId, SvcLevelAgrmt sla, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<SlaHistory> saveSlaRevision(Long slaId, SlaHistory slaHistory, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<Site> saveSite(Long siteId, Site site, Long addressId, Long clientId, Long userId) {
		LOG.debug("saveSite - " + siteId + " " + site + " " + addressId + " " + clientId + " " + userId);
		
		SiteAddress siteAddress = (SiteAddress) find(addressId, SiteAddress.class);
		Client client = (Client) find(clientId, Client.class);

		site.setSiteAddress(siteAddress);
		site.setClient(client);
		
		if(siteId != null) {
			site.setId(siteId);
			update(site, userId);
		} else {
			site.setActive(true);
			insert(site, userId);
		}
		
		return listClientSites(clientId);
	}

	@Override
	public List<SiteAddress> saveSiteAddress(Long addressId, SiteAddress address, Long countryStateId, Long userId) {
		LOG.debug("saveSiteAddress - " + addressId + " " + address + " " + countryStateId + " " + userId);
		
		CountryState countryState = (CountryState) find(countryStateId, CountryState.class);
		address.setCountryState(countryState);
		if(addressId != null) {
			address.setId(addressId);
			update(address, userId);
		} else {
			insert(address, userId);
		}
		
		return listSiteAddress(countryStateId);
	}

	@Override
	public List<SiteLocation> saveSiteLocation(String locationCode, SiteLocation location, Long siteId, Long userId) {
		LOG.debug("saveSiteLocation - " + locationCode + " " + location + " " + siteId + " " + userId);
		
		Site site = (Site) find(siteId, Site.class);
		location.setSite(site);
		
		if(locationCode != null && !locationCode.isEmpty()) {
			location.setLocationCode(locationCode);
			update(location, userId);
		} else {
			location.setActive(true);
			insert(location, userId);
		}
		
		return listSiteLocations(siteId);
	}

	@Override
	public List<Incident> saveIncident(Long incidentId, Incident incident, String locationCode, File photoFile, Long userId) {
		LOG.debug("saveIncident - " + incidentId + " " + incident + " " + locationCode + " " + photoFile + " " + userId);
		
		// FIXME Only supports JPEG photos
		if(photoFile != null) {
			try {
				incident.setPhoto(resizeImage(Files.readAllBytes(photoFile.toPath()), 400, "JPEG"));
			} catch (IOException e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
		}
		
		SiteLocation location = (SiteLocation) find(locationCode, SiteLocation.class);
		incident.setSiteLocation(location);

		Personnel personnel = (Personnel) find(userId, Personnel.class);
		incident.setPersonnel(personnel);

		if(incidentId != null) {
			incident.setId(incidentId);
			update(incident, userId);
		} else {
			incident.setNotedDate(new Date());
			insert(incident, userId);
		}
		
		return listIncidents(locationCode);
	}
	
	@Override
	public List<SiteLocationSpec> saveLocationSpec(Long specId, SiteLocationSpec spec, Long locationId, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@SuppressWarnings("unchecked")
	@Override
	public List<Client> saveClient(Long clientId, Client client, Long userId) {
		LOG.debug("saveClient - " + clientId + " " + client + " " + userId);
		
		if(clientId != null) {
			client.setId(clientId);
			update(client, userId);
		} else {
			client.setActive(true);
			insert(client, userId);
		}
		
		return (List<Client>) list(Client.class);
	}

	@Override
	public List<CriticalSuccessFactor> saveCsf(Long csfId, CriticalSuccessFactor csf, Long mgtCatId, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<FacilityMgtCategory> saveFmCategory(Long categoryId, FacilityMgtCategory category, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<KeyPerfIndicator> saveKpi(Long kpiId, KeyPerfIndicator kpi, Long locSpecId, Long userId) {
		// TODO Auto-generated method stub
		return null;
	}

	@SuppressWarnings("unchecked")
	@Override
	public List<CountryState> listCountryStates(String countryCode) {
		LOG.debug("listCountryStates - " + countryCode);
		Query q = entityManager.createQuery(LIST_COUNTRY_STATES);
		
		q.setParameter("countryCode", countryCode);
		
		return q.getResultList();
	}

	@Override
	public List<SiteLocation> listSiteLocations(Long siteId) {
		LOG.debug("listSiteLocations - " + siteId);
		
		Site site = (Site) find(siteId, Site.class);
		return site.getLocations();
	}

	@SuppressWarnings("unchecked")
	@Override
	public List<SiteAddress> listSiteAddress(Long countryStateId) {
		LOG.debug("listSiteAddress - " + countryStateId);
		Query q = entityManager.createQuery(LIST_ADDRESSES_FOR_STATE);
		
		q.setParameter("countryStateId", countryStateId);
		
		return q.getResultList();
	}

	@Override
	public List<Site> listClientSites(Long clientId) {
		LOG.debug("listClientSites - " + clientId);
		
		Client client = (Client) find(clientId, Client.class);
		
		return client.getSites();
	}

	@Override
	public List<SlaHistory> listSlaHistory(Long slaId) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<Measurement> listMeasurement(String locationCode) {
		// TODO Auto-generated method stub
		return Collections.emptyList();
	}
	
	@Override
	public List<Incident> listIncidents(String locationCode) {
		LOG.debug("listIncidents - " + locationCode);
		
		SiteLocation location = (SiteLocation) find(locationCode, SiteLocation.class);
		
		return location.getIncidents();
	}
	
	@Override
	public Country fetchDefaultCountry() {
		LOG.debug("fetchDefaultCountry()");
		return (Country) find("NG", Country.class);
	}

	@Override
	public List<CountryState> listDefaultCountryStates() {
		LOG.debug("listDefaultCountryStates()");
		Country c = fetchDefaultCountry();
		return listCountryStates(c.getCountryCode());
	}
	
	@SuppressWarnings("unchecked")
	@Override
	public List<?> matchSites(Long userId, Double lat, Double lon, int page, int pageSize) {
		LOG.debug("matchSites - " + userId + " " + lat + " " + lon + " " + page + " " + pageSize);
		final double RADIUS = 0.2; //200 meters radius
		GeoLocation myLocation = GeoLocation.fromDegrees(lat, lon);
		
		GeoLocation[] boundingCoordinates =
				myLocation.boundingCoordinates(RADIUS, EARTH_RADIUS);
		
		boolean meridian180WithinDistance =
				boundingCoordinates[0].getLongitudeInRadians() >
				boundingCoordinates[1].getLongitudeInRadians();
				
		String distExpr = "acos(sin(:latitude) * sin(radians(o.coordLat)) + cos(:latitude) * cos(radians(o.coordLat)) * cos(radians(o.coordLon) - :longitude))";
		
		String itemStatusExpr = " and (o.active = 'true')";
				
		StringBuilder sqlString = new StringBuilder("select o, " + distExpr + " * :earthRadius as dist from Site o where (radians(o.coordLat) between :lowerBoundLat and :upperBoundLat) and (radians(o.coordLon) >= :lowerBoundLon " +
				(meridian180WithinDistance ? "or" : "and") + " radians(o.coordLon) <= :upperBoundLon) and " + distExpr + " <= :distanceRadiusRatio" + itemStatusExpr);
		
		sqlString.append(" order by dist");
		
		Query q = entityManager.createQuery(sqlString.toString());
		
		q.setParameter("earthRadius", EARTH_RADIUS);
		q.setParameter("lowerBoundLat", boundingCoordinates[0].getLatitudeInRadians());
		q.setParameter("upperBoundLat", boundingCoordinates[1].getLatitudeInRadians());
		q.setParameter("lowerBoundLon", boundingCoordinates[0].getLongitudeInRadians());
		q.setParameter("upperBoundLon", boundingCoordinates[1].getLongitudeInRadians());
		q.setParameter("latitude", myLocation.getLatitudeInRadians());
		q.setParameter("longitude", myLocation.getLongitudeInRadians());
		q.setParameter("distanceRadiusRatio", RADIUS / EARTH_RADIUS);				
	
		List<Object[]> result = q.getResultList();
		
		LOG.debug("Items found: " + result.size());
		
		return result;
	}
	
    protected String[] mimeTypeAndFileExtension(String encodingType) {
    	LOG.debug("mimeTypeAndFileExtension - " + encodingType);
    	
    	String val = IMAGE_ENCODING_TYPE_MAP.get(encodingType);
    	
    	String[] pair = null;
    	if(val != null) {
    		pair = val.split(":");
    	}
    	
    	LOG.debug("mimeTypeAndFileExtension - " + (pair != null ? Arrays.asList(pair) : pair));
    	
    	return pair;
    }
	
	protected byte[] resizeImageUsingEncoding(byte[] pImageData, int pMaxWidth, String encodingFormat) throws IOException {
	    InputStream imageInputStream = new ByteArrayInputStream(pImageData);
	    // read in the original image from an input stream
	    SeekableStream seekableImageStream = SeekableStream.wrapInputStream(imageInputStream, true);
	    RenderedOp originalImage = JAI.create(JAI_STREAM_ACTION, seekableImageStream);
	    ((OpImage) originalImage.getRendering()).setTileCache(null);
	    int origImageWidth = originalImage.getWidth();
	    // now resize the image
	    double scale = 1.0;
	    if (pMaxWidth > 0 && origImageWidth > pMaxWidth) {
	        scale = (double) pMaxWidth / originalImage.getWidth();
	    }
	    ParameterBlock paramBlock = new ParameterBlock();
	    paramBlock.addSource(originalImage); // The source image
	    paramBlock.add(scale); // The xScale
	    paramBlock.add(scale); // The yScale
	    paramBlock.add(0.0); // The x translation
	    paramBlock.add(0.0); // The y translation
	 
	    RenderingHints qualityHints = new RenderingHints(RenderingHints.KEY_RENDERING,
	        RenderingHints.VALUE_RENDER_QUALITY);
	 
	    RenderedOp resizedImage = JAI.create(JAI_SUBSAMPLE_AVERAGE_ACTION, paramBlock, qualityHints);
	 
	    // lastly, write the newly-resized image to an output stream, in a specific encoding
	    ByteArrayOutputStream encoderOutputStream = new ByteArrayOutputStream();
	    JAI.create(JAI_ENCODE_ACTION, resizedImage, encoderOutputStream, encodingFormat, null);
	    // Export to Byte Array
	    byte[] resizedImageByteArray = encoderOutputStream.toByteArray();
	    return resizedImageByteArray;
	}
	
	protected byte[] resizeImage(byte[] originalImageData, int maxImageWidth, String encodingFormat) {
		byte[] finalImageData = originalImageData;
		if(originalImageData.length > 10240) {
			try {
				finalImageData = resizeImageUsingEncoding(originalImageData, maxImageWidth, encodingFormat);
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		
		return finalImageData;
	}

	@Override
	public List<SupervisorComment> saveSupervisorComment(Long commentId, SupervisorComment comment, Long measurementId, Long userId) {
		LOG.debug("saveSupervisorComment - " + commentId + " " + comment + " " + measurementId + " " + userId);
		
		Measurement measurement = (Measurement) find(measurementId, Measurement.class);
		comment.setMeasurement(measurement);

		Personnel personnel = (Personnel) find(userId, Personnel.class);
		comment.setPersonnel(personnel);

		if(commentId != null) {
			comment.setId(commentId);
			update(comment, userId);
		} else {
			comment.setNotedDate(new Date());
			insert(comment, userId);
		}
		
		return listSupervisorComments(measurementId);
	}

	@Override
	public List<SupervisorComment> listSupervisorComments(Long measurementId) {
		LOG.debug("listSupervisorComments - " + measurementId);
		
		Measurement measurement = (Measurement) find(measurementId, Measurement.class);
		
		return measurement.getComments();
	}
}
