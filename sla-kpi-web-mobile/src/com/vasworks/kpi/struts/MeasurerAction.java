package com.vasworks.kpi.struts;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Map;

import org.apache.struts2.interceptor.SessionAware;

import com.vasworks.kpi.service.MeasurerService;
import com.vasworks.struts.BaseAction;

public class MeasurerAction extends BaseAction implements SessionAware {

	/**
	 * 
	 */
	private static final long serialVersionUID = 7587429391502948285L;

	protected MeasurerService measurerService;

	protected Map<String, Object> session;

	private SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("dd/MM/yyyy");

	private SimpleDateFormat DATETIME_FORMAT = new SimpleDateFormat("dd/MM/yyyy hh:mm a");

	@Override
	public void setSession(Map<String, Object> session) {
		this.session = session;
	}
	
	public void setMeasurerService(MeasurerService measurerService) {
		this.measurerService = measurerService;
	}
	
	public Long getBasketId() {
		return session != null ? (Long) session.get("basket_id") : null;
	}

	public String formatDate(Date date) {
		return DATE_FORMAT.format(date);
	}
	
	public String formatDateTime(Date date) {
		return DATETIME_FORMAT.format(date);
	}
}
