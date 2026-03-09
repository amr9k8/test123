package com.manageengine.ads.fw.common.incident.impl;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.AuthenticationUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.IncidentManagementConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementInterface;
import com.manageengine.ads.fw.common.incident.IncidentManagementStatus;
import com.manageengine.ads.fw.common.incident.IncidentManagementTicketDetailsAdapter;
import com.manageengine.ads.fw.common.incident.IncidentManagementUtil;
import com.manageengine.ads.fw.common.incident.IncidentTicketResponse;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.Header;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.json.JSONArray;
import org.json.JSONObject;

public class FreshServiceManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(FreshServiceManager.class.getName());
   private String host = null;
   private String emailId = null;
   private String apikey = null;
   private String subject = null;
   private String message = null;
   private String protocol = "HTTPS";
   private String ticket_subject = "";
   private String ticket_message = "";
   private String resultMessage = "";
   private Long config_id;
   private Long tool_id;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private static final String TOOL_NAME = "FreshService";
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Locale locale = null;
   private TimeZone timeZone = null;
   private static String dateFormat = "yyyy-MM-dd'T'HH:mm:ss'Z'";
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject request) throws Exception {
      if (request != null) {
         this.host = request.optString("SERVER_NAME", null);
         this.apikey = request.optString("PASSWORD", null);
         this.subject = request.optString("SUBJECT", null);
         this.message = request.optString("MESSAGE", null);
         this.emailId = request.optString("EMAILID", null);
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS"));
         String serverName = (String)r.get("SERVER_NAME");
         response.put("SERVER_NAME", serverName.substring(0, serverName.indexOf(".freshservice.com")));
         response.put("EMAILID", r.get("USERNAME"));
         response.put("SUBJECT", bodyContent.optString("subject", null));
         response.put("MESSAGE", bodyContent.optString("description", null));
         return response;
      } else {
         return response;
      }
   }

   @Override
   public void setConfigDetails(DataObject dobj) {
      try {
         if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
            Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
            String serverName = (String)r.get("SERVER_NAME");
            this.host = serverName.substring(0, serverName.indexOf(".freshservice.com"));
            this.protocol = (String)r.get("PROTOCOL");
            this.emailId = (String)r.get("USERNAME");
            this.apikey = (String)r.get("PASSWORD");
            JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS"));
            this.subject = bodyContent.optString("subject", null);
            this.message = bodyContent.optString("description", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.setConfigDetails method : ", (Throwable)var5);
      }
   }

   public JSONObject testConnection(JSONObject request, ADSResourceBundle rb) throws Exception {
      this.extractFields(request);
      this.setTestMessage(rb);
      this.isMessageNeedsToBeResolved = Boolean.TRUE;
      IncidentTicketResponse response = this.createTicket(0, false);
      if (response.getStatus()) {
         String ticketID = response.getTicketID();
         if (ticketID.length() > 0 && !this.deleteTicket(ticketID)) {
            LOGGER.log(Level.SEVERE, "FreshService Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"FreshService", response.getStatus(), response.getResponse(), response.getError()}
         );
      }

      return new JSONObject()
         .put("STATUS", response.getStatus())
         .put(
            "MESSAGE",
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_NOT_FOUND.getMessage().equals(response.getError())
               ? IncidentManagementStatus.IncidentManagementClientStatus.TICKET_SERVER_NOT_REACHABLE.getMessage()
               : response.getError()
         );
   }

   public void setTicketMessage(JSONObject macrosMap) {
      this.ticket_subject = IncidentManagementUtil.replaceMacros(this.subject, macrosMap);
      this.ticket_message = IncidentManagementUtil.replaceMacros(this.message, macrosMap);
   }

   @Override
   public IncidentTicketResponse createTicket(
      DataObject configDataObject,
      JSONObject macroMap,
      int numRetries,
      Boolean processResponse,
      IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter
   ) throws Exception {
      if (!this.isValuesSet) {
         this.setConfigDetails(configDataObject);
      }

      return this.createTicket(macroMap, numRetries, processResponse, incidentManagementTicketDetailsAdapter);
   }

   @Override
   public IncidentTicketResponse createTicket(
      JSONObject macroMap, int numRetries, Boolean processResponse, IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter
   ) throws Exception {
      this.setTicketMessage(macroMap);
      this.incidentManagementTicketDetailsAdapter = incidentManagementTicketDetailsAdapter;
      return this.createTicket(numRetries, processResponse);
   }

   public IncidentTicketResponse createTicket(int numRetries, Boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverUrl = new URL(this.protocol, this.host + ".freshservice.com", "/api/v2/tickets");
         HttpPost method = new HttpPost(serverUrl.toString());
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "FreshService");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               JSONObject responseObj = new JSONObject(data).optJSONObject("ticket");
               String ticketID = responseObj.optString("id");
               String resourceURL = "https://$DOMAIN/helpdesk/tickets/$ID".replace("$DOMAIN", this.host + ".freshservice.com").replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "FreshService Ticket creation failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.createTicket method : ", (Throwable)var12);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_CREATION_FAILED.getMessage(), null
         );
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      boolean status = true;

      try {
         URL serverUrl = new URL(this.protocol, this.host + ".freshservice.com", "/api/v2/tickets/$ID".replace("$ID", ticketID));
         HttpDelete method = new HttpDelete(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "FreshService");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "FreshService Ticket deletion failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.deleteTicket method : ", (Throwable)var7);
      }

      return status;
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      return null;
   }

   private StringEntity getBodyEntity() {
      StringEntity entity = null;

      try {
         entity = new StringEntity(this.getBodyContent(this.ticket_subject, this.ticket_message, this.emailId), "UTF-8");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.getBodyEntity Method : ", (Throwable)var3);
      }

      return entity;
   }

   private String getAuthentication() {
      String authentication = null;

      try {
         authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null ? AuthenticationUtil.getBasicAuth(this.apikey, this.emailId) : authentication;
         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while FreshService Basic Authentication : ", (Throwable)var3);
      }

      return authentication;
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "FRESH_SERVICE_CLOUD");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("FRESH_SERVICE_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host + ".freshservice.com");
      rowMap.put("PROTOCOL", this.protocol);
      rowMap.put("USERNAME", this.emailId);
      rowMap.put("PASSWORD", this.apikey);
      rowMap.put("AUTHENTICATION", "Basic");
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/api/v2/tickets");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getBodyContent() {
      return this.getBodyContent(this.subject, this.message, this.emailId);
   }

   private String getBodyContent(String subject, String message, String emailId) {
      JSONObject body = new JSONObject();
      body.put("subject", subject);
      body.put("description", message);
      body.put("email", emailId);
      body.put("priority", 1);
      body.put("status", 2);
      return body.toString();
   }

   @Override
   public boolean testConnection(ADSResourceBundle rb) throws Exception {
      DataObject dobj = this.getConfigDO();
      this.setConfigDetails(dobj);
      JSONObject response = this.testConnection(null, rb);
      boolean connectionStatus = response.getBoolean("STATUS");
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         r.set("CONNECTION_STATUS", connectionStatus);
         dobj.updateRow(r);
         IncidentManagementUtil.updateConfigDO(dobj);
      }

      return connectionStatus;
   }

   @Override
   public JSONObject getTicket(JSONObject requestBody, DataObject dataObject) {
      String ticketID = requestBody.getString("TICKET_ID");
      this.userId = requestBody.getLong("user_id");
      this.timeZone = (TimeZone)requestBody.get("timezone");
      this.locale = (Locale)requestBody.get("locale");
      this.setConfigDetails(dataObject);
      return this.getTicket(ticketID);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson;
      try {
         URL serverUrl = new URL(this.protocol, this.host + ".freshservice.com", "/api/v2/tickets/$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "FreshService");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "FreshService Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "FreshService Ticket Details Fetch failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.getTicket method : ", (Throwable)var7);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_FETCH_FAILED.getMessage(), null
         );
      }

      return responseJson;
   }

   @Override
   public JSONObject processResponse(String data, Boolean isResolvedKeysNeeded) throws Exception {
      JSONObject fullTicketDetails = new JSONObject();
      String userDateFormat = null;
      if (this.userId != null) {
         userDateFormat = PersonalizeUtil.getDateTimeFormat(this.userId, this.locale, this.timeZone.toString()).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");
      }

      try {
         JSONArray ticketDetailsArray = new JSONArray();
         JSONArray ticketDetailsResolvedArray = new JSONArray();
         List<JSONObject> ticketDetailsBody = new ArrayList<>();
         JSONObject responseJson = new JSONObject(data);
         JSONObject ticketData = responseJson.getJSONObject("ticket");
         String ticketID = ticketData.optString("id");
         JSONObject ticketField = new JSONObject()
            .put("key", "ticket_id")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ID.getMessage())
            .put("value", ticketID);
         ticketDetailsBody.add(ticketField);
         String createdTime = ticketData.optString("created_at");
         ticketField = new JSONObject()
            .put("key", "created_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
            .put("value", IncidentManagementUtil.getLocalTime(createdTime, dateFormat, this.userId, this.timeZone, userDateFormat))
            .put("utc_time", createdTime);
         ticketDetailsBody.add(ticketField);
         String lastUpdatedTime = ticketData.optString("updated_at");
         ticketField = new JSONObject()
            .put("key", "last_updated_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_UPDATED_TIME.getMessage())
            .put("value", IncidentManagementUtil.getLocalTime(lastUpdatedTime, dateFormat, this.userId, this.timeZone, userDateFormat))
            .put("utc_time", lastUpdatedTime);
         ticketDetailsBody.add(ticketField);
         String isDeleted = ticketData.optString("deleted");
         if (Boolean.parseBoolean(isDeleted)) {
            ticketField = new JSONObject()
               .put("key", "is_deleted")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_IS_DELETED.getMessage())
               .put("value", isDeleted);
            ticketDetailsBody.add(ticketField);
         }

         String isEscalated = ticketData.optString("is_escalated");
         ticketField = new JSONObject()
            .put("key", "is_escalated")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_IS_ESCALATED.getMessage())
            .put("value", isEscalated);
         ticketDetailsBody.add(ticketField);
         String subject = ticketData.optString("subject");
         ticketField = new JSONObject()
            .put("key", "subject")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
            .put("value", subject);
         ticketDetailsBody.add(ticketField);
         String type = ticketData.optString("type");
         ticketField = new JSONObject()
            .put("key", "type")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_TYPE.getMessage())
            .put("value", type);
         ticketDetailsBody.add(ticketField);
         JSONObject additionalFieldValues = this.getFieldValuesForTicket();
         JSONArray ticketFieldsArray = additionalFieldValues.getJSONArray("ticket_fields");
         String statusId = ticketData.optString("status");
         String priorityId = ticketData.optString("priority");
         String assigneeId = ticketData.optString("responder_id");
         String departmentId = ticketData.optString("department_id");
         String groupId = ticketData.optString("group_id");
         String impactId = ticketData.optString("impact");
         String urgencyId = ticketData.optString("urgency");
         String statusName = this.getFieldValueFromId(ticketFieldsArray, "status", statusId);
         ticketField = new JSONObject()
            .put("key", "status")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
            .put("value", statusName);
         ticketDetailsBody.add(ticketField);
         String priorityName = this.getFieldValueFromId(ticketFieldsArray, "priority", priorityId);
         ticketField = new JSONObject()
            .put("key", "priority")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PRIORITY.getMessage())
            .put("value", priorityName);
         ticketDetailsBody.add(ticketField);
         String assigneeName = this.getFieldValueFromId(ticketFieldsArray, "assigned to", assigneeId);
         ticketField = new JSONObject()
            .put("key", "assignee")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
            .put("value", assigneeName);
         ticketDetailsBody.add(ticketField);
         String departmentName = this.getFieldValueFromId(ticketFieldsArray, "department", departmentId);
         ticketField = new JSONObject()
            .put("key", "department")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DEPARTMENT.getMessage())
            .put("value", departmentName);
         ticketDetailsBody.add(ticketField);
         String groupName = this.getFieldValueFromId(ticketFieldsArray, "group", groupId);
         ticketField = new JSONObject()
            .put("key", "group")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_GROUP.getMessage())
            .put("value", groupName);
         ticketDetailsBody.add(ticketField);
         String impactName = this.getFieldValueFromId(ticketFieldsArray, "impact", impactId);
         ticketField = new JSONObject()
            .put("key", "impact")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_IMPACT.getMessage())
            .put("value", impactName);
         ticketDetailsBody.add(ticketField);
         String urgencyName = this.getFieldValueFromId(ticketFieldsArray, "urgency", urgencyId);
         ticketField = new JSONObject()
            .put("key", "urgency")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_URGENCY.getMessage())
            .put("value", urgencyName);
         ticketDetailsBody.add(ticketField);
         String description = ticketData.optString("description_text");
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String dueAt = ticketData.optString("due_by");
         ticketField = new JSONObject()
            .put("key", "due_at")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DUEAT.getMessage())
            .put("value", IncidentManagementUtil.getLocalTime(dueAt, dateFormat, this.userId, this.timeZone, userDateFormat))
            .put("utc_time", dueAt);
         ticketDetailsBody.add(ticketField);
         String categoryName = ticketData.optString("category");
         ticketField = new JSONObject()
            .put("key", "category")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CATEGORY.getMessage())
            .put("value", categoryName);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "https://$DOMAIN/helpdesk/tickets/$ID".replace("$DOMAIN", this.host + ".freshservice.com").replace("$ID", ticketID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id, dateFormat);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var39) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing FreshService Ticket response: ", (Throwable)var39);
         throw new Exception(var39);
      }
   }

   public JSONObject getFieldValuesForTicket() throws Exception {
      JSONObject responseJson = null;

      try {
         URL serverUrl = new URL(this.protocol, this.host + ".freshservice.com", "/api/v2/ticket_form_fields");
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "FreshService");
         String data = response.getResponse();
         if (response.getStatus()) {
            responseJson = new JSONObject(data);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "FreshService fetching ticket field details failed in getFieldValuesForTicket method. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }

         return responseJson;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting FreshService Ticket Details : ", (Throwable)var6);
         throw new Exception(var6);
      }
   }

   public String getFieldValueFromId(JSONArray ticketFieldsArray, String fieldName, String fieldId) {
      String fieldValue = null;

      for (int i = 0; i < ticketFieldsArray.length(); i++) {
         JSONObject fieldDetails = ticketFieldsArray.getJSONObject(i);
         if (fieldName.equalsIgnoreCase(fieldDetails.optString("label"))) {
            JSONArray fieldValuesArray = fieldDetails.getJSONArray("choices");

            for (int j = 0; j < fieldValuesArray.length(); j++) {
               JSONObject fieldJson = fieldValuesArray.getJSONObject(j);
               if (fieldId.equals(fieldJson.optString("id"))) {
                  fieldValue = fieldJson.optString("value", null);
                  break;
               }
            }
         }

         if (fieldValue != null) {
            break;
         }
      }

      return fieldValue;
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null) {
            if (contentType.contains("text/html")) {
               if (statusCode == 404) {
                  message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_NOT_FOUND.getMessage();
               }
            } else if (contentType.contains("application/json")) {
               JSONObject responseJson = new JSONObject(data);
               message = responseJson.optString("message");
               if (message.length() == 0) {
                  JSONArray errors = responseJson.optJSONArray("errors");
                  JSONObject errorJson = errors != null && errors.length() > 0 ? errors.getJSONObject(0) : null;
                  message = errorJson != null ? errorJson.optString("message") : "";
               }
            }
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message : {0}", message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in FreshServiceManager.processErrorResponse method : ", (Throwable)var8);
         throw new Exception(var8);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }
}
