package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.Client;
import com.vasworks.kpi.struts.MeasurerAction;

public class ClientAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long clientId;
	
	private Client entity;
	
	private List<Client> clients;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("client_id", null);
		
		return super.execute();
	}
	
	public String load() {
		if(clientId != null) {
			if(entity == null) {
				entity = (Client) measurerService.find(clientId, Client.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.clientName", message = "'Name' is required.")
			}
		)
	public String save() {
		clients = measurerService.saveClient(clientId, entity, getUser().getId());
		
		entity = new Client();
		clientId = null;
		
		session.remove("client_id");
		
		addActionMessage("Client successfully saved.");
		
		return "list";
	}
	
	public String initNew() {
		entity = new Client();
		
		session.remove("client_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(clientId != null) {
			entity = (Client) measurerService.find(clientId, Client.class);
			
			session.put("client_id", clientId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(clientId != null) {
			measurerService.remove(clientId, Client.class);
		}
		
		return list();
	}
	
	@SuppressWarnings("unchecked")
	public String list() {
		clients = (List<Client>) measurerService.list(Client.class);
		
		return SUCCESS;
	}

	public Long getClientId() {
		return clientId;
	}

	public void setClientId(Long clientId) {
		this.clientId = clientId;
	}

	public Client getEntity() {
		return entity;
	}

	public void setEntity(Client entity) {
		this.entity = entity;
	}

	public List<Client> getClients() {
		return clients;
	}
}
