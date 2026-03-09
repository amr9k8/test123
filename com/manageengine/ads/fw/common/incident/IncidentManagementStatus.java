package com.manageengine.ads.fw.common.incident;

public class IncidentManagementStatus {
   public static enum IncidentManagementClientFields {
      TICKET_LEVEL("ads.incident.ticket_level"),
      TICKET_SITE("ads.incident.ticket_site"),
      TICKET_ACCOUNT("ads.incident.ticket_account"),
      TICKET_TEMPLATE("ads.incident.ticket_template"),
      TICKET_ASSIGNED_TIME("ads.incident.ticket_assignedtime"),
      TICKET_DUEAT("ads.incident.ticket_dueat"),
      TICKET_PROJECT("ads.incident.ticket_project"),
      TICKET_TIMEZONE("ads.incident.ticket_timezone"),
      TICKET_KEY("ads.incident.ticket_key"),
      TICKET_URGENCY("ads.incident.ticket_urgency"),
      TICKET_ID("ads.incident.ticket_id"),
      TICKET_REQUEST_ID("ads.incident.ticket_request_id"),
      TICKET_NUMBER("ads.incident.ticket_number"),
      TICKET_SYS_ID("ads.incident.ticket_sys_id"),
      TICKET_ALARMID("ads.incident.ticket_alarmid"),
      TICKET_CREATED_TIME("ads.incident.ticket_createdtime"),
      TICKET_PRIORITY("ads.incident.ticket_priority"),
      TICKET_STATUS("ads.incident.ticket_status"),
      TICKET_MODE("ads.incident.ticket_mode"),
      TICKET_ASSIGNEE("ads.incident.ticket_assignee"),
      TICKET_REPORTER("ads.incident.ticket_reporter"),
      TICKET_SUBJECT("ads.incident.ticket_subject"),
      TICKET_DESCRIPTION("ads.incident.ticket_description"),
      TICKET_UPDATED_TIME("ads.incident.ticket_updatedtime"),
      TICKET_IMPACT("ads.incident.ticket_impact"),
      TICKET_SEVERITY("ads.incident.ticket_severity"),
      TICKET_APPLICATION("ads.incident.ticket_application"),
      TICKET_ENTITY_NAME("ads.incident.ticket_entityname"),
      TICKET_DELETED_ON("ads.incident.ticket_deletedon"),
      TICKET_DELETED_BY("ads.incident.ticket_deletedby"),
      TICKET_CATEGORY("ads.incident.ticket_category"),
      TICKET_TYPE("ads.incident.ticket_type"),
      TICKET_IS_ESCALATED("ads.incident.ticket_is_escalated"),
      TICKET_IS_DELETED("ads.incident.ticket_is_deleted"),
      TICKET_DEPARTMENT("ads.incident.ticket_department"),
      TICKET_GROUP("ads.incident.ticket_group");

      private final String message;

      private IncidentManagementClientFields(String message) {
         this.message = message;
      }

      public String getMessage() {
         return this.message;
      }
   }

   public static enum IncidentManagementClientStatus {
      TICKET_CREATION_FAILED("ads.incident.ticket.creation.failed"),
      TICKET_SERVER_NOT_REACHABLE("ads.incident.ticket.server_not_reachable"),
      TICKET_FETCH_FAILED("ads.incident.ticket.fetch.failed"),
      TICKET_AUTHENTICATION_FAILED("ads.incident.ticket.authentication_denied.message"),
      TICKET_GETTING_PROCESSED_MESSAGE("ads.incident.ticket.processing.message"),
      TOOL_MISMATCH_MESSAGE("ads.incident.ticket.tool.mismatch.message"),
      TICKET_INVALID_MESSAGE("ads.incident.ticket.invalid"),
      TICKET_NOT_FOUND("ads.incident.ticket.notfound");

      private final String message;

      private IncidentManagementClientStatus(String message) {
         this.message = message;
      }

      public String getMessage() {
         return this.message;
      }

      public static enum ToolRelatedStatus {
         ALARMSONE_UPGRADE_MESSAGE("ads.incident.alarmsone.upgrade.message"),
         ALAMRSONE_TICKET_CREATION_FAILED("ads.incident.alarmsone.ticket.failed"),
         ALAMRSONE_INVALID_WEBHOOKS("ads.incident.alarmsone.invalid.webhooks"),
         JIRA_VALID_ISSUE_TYPE("ads.incident.jira.valid_issue_type"),
         JIRA_VALID_PROJECT("ads.incident.jira.valid_project"),
         JIRA_VALID_ISSUE_TYPE_AND_PROJECT("ads.incident.jira.valid_issue_type_project"),
         JIRA_AUTHENTICATION_CAPTCHA_FAILURE("ads.incident.jira.captcha_failure"),
         SDP_MSP_INVALID_INPUT("ads.incident.sdpmsp.invalid.input"),
         SDP_CLOUD_INVALID_TICKET_MESSAGE("ads.incident.sdpcloud.invalid.ticket.message"),
         SDP_CLOUD_UNAUTHORISED_MESSAGE("ads.incident.sdpcloud.unauthorised.message"),
         ALARMSONE_ALARM_NOT_FOUND("ads.incident.alarmsone.alarm.notfound"),
         SDP_MANDATORYFIELD_MESSAGE("ads.incident.sdp.mandatoryfield.message"),
         SDP_TEMPLATE_ERROR_MESSAGE("ads.incident.sdp.template.error.message");

         private final String message;

         private ToolRelatedStatus(String message) {
            this.message = message;
         }

         public String getMessage() {
            return this.message;
         }
      }
   }

   public static enum IncidentManagementServerStatus {
      STATUS_SUCCESS("SUCCESS"),
      STATUS_UNABLE_TO_UPDATE("UNABLE_TO_UPDATE"),
      STATUS_EXCEPTION_OCCURRED("EXCEPTION_OCCURRED"),
      STATUS_FETCH_FAILED("FAILED TO FETCH TICKET DETAILS"),
      STATUS_CONNECTION_FAILED("CONNECTION_FAILED"),
      STATUS_FILE_NOT_FOUND("FILE_NOT_FOUND"),
      TICKET_CREATION_FAILED("FAILED TO CREATE TICKET");

      private final String message;

      private IncidentManagementServerStatus(String message) {
         this.message = message;
      }

      public String getMessage() {
         return this.message;
      }
   }
}
