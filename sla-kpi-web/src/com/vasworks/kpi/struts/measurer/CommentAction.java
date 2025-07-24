package com.vasworks.kpi.struts.measurer;

import java.util.List;

import com.opensymphony.xwork2.validator.annotations.RequiredStringValidator;
import com.opensymphony.xwork2.validator.annotations.Validations;
import com.vasworks.kpi.model.SupervisorComment;
import com.vasworks.kpi.struts.MeasurerAction;

public class CommentAction extends MeasurerAction {

	/**
	 * 
	 */
	private static final long serialVersionUID = 3044965041941202832L;
	
	private Long commentId;
	
	private Long measurementId;
	
	private SupervisorComment entity;
	
	private List<SupervisorComment> comments;
	
	@Override
	public void prepare() {
	}

	@Override
	public String execute() {
		session.put("comment_id", null);
		
		comments = (List<SupervisorComment>) measurerService.listSupervisorComments(measurementId);
		
		return super.execute();
	}
	
	public String load() {
		if(commentId != null) {
			if(entity == null) {
				entity = (SupervisorComment) measurerService.find(commentId, SupervisorComment.class);
			}
		}
		return SUCCESS;
	}
	
	@Validations(
			requiredStrings = {
				@RequiredStringValidator(fieldName = "entity.commentText", message = "'Comments' is required.")
			}
		)
	public String save() {
		comments = measurerService.saveSupervisorComment(commentId, entity, measurementId, getUser().getId());
		
		entity = new SupervisorComment();
		commentId = null;
		
		session.remove("comment_id");
		
		addActionMessage("SupervisorComment successfully saved.");
		
		comments = (List<SupervisorComment>) measurerService.listSupervisorComments(measurementId);
		
		return SUCCESS;
	}
	
	public String initNew() {
		entity = new SupervisorComment();
		commentId = null;
		
		session.remove("comment_id");
		
		return SUCCESS;
	}
	
	public String select() {
		if(commentId != null) {
			entity = (SupervisorComment) measurerService.find(commentId, SupervisorComment.class);
			
			commentId = entity.getId();
			
			measurementId = entity.getMeasurement().getId();
			
			session.put("comment_id", commentId);
		}
		return SUCCESS;
	}
	
	public String remove() {
		if(commentId != null) {
			measurerService.remove(commentId, SupervisorComment.class);
		}
		
		return list();
	}
	
	public String list() {
		comments = (List<SupervisorComment>) measurerService.listSupervisorComments(measurementId);
		
		return SUCCESS;
	}

	public Long getCommentId() {
		return commentId;
	}

	public void setCommentId(Long commentId) {
		this.commentId = commentId;
	}

	public Long getMeasurementId() {
		return measurementId;
	}

	public void setMeasurementId(Long measurementId) {
		this.measurementId = measurementId;
	}

	public SupervisorComment getEntity() {
		return entity;
	}

	public void setEntity(SupervisorComment entity) {
		this.entity = entity;
	}

	public List<SupervisorComment> getComments() {
		return comments;
	}
}
