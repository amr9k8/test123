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
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.Header;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ServiceNowManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(ServiceNowManager.class.getName());
   private String host = null;
   private String username = null;
   private String password = null;
   private String subject = null;
   private String message = null;
   private final String protocol = "HTTPS";
   private final int port = 443;
   private String ticket_subject = "";
   private String ticket_message = "";
   private Long config_id;
   private Long tool_id;
   private static final String TOOL_NAME = "Service Now";
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject request) {
      if (request != null) {
         this.host = request.optString("SERVER_NAME", null);
         this.username = request.optString("USERNAME", null);
         this.password = request.optString("PASSWORD", null);
         this.subject = request.optString("SUBJECT", null);
         this.message = request.optString("MESSAGE", null);
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         JSONObject body = new JSONObject((String)r.get("BODY_FIELDS"));
         String serverName = (String)r.get("SERVER_NAME");
         response.put("SERVER_NAME", serverName.substring(0, serverName.indexOf(".service-now.com")));
         response.put("USERNAME", r.get("USERNAME"));
         response.put("SUBJECT", body.optString("short_description", null));
         response.put("MESSAGE", body.optString("description", null));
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
            JSONObject body = new JSONObject((String)r.get("BODY_FIELDS"));
            this.host = serverName.substring(0, serverName.indexOf(".service-now.com"));
            this.username = (String)r.get("USERNAME");
            this.password = (String)r.get("PASSWORD");
            this.subject = body.optString("short_description", null);
            this.message = body.optString("description", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceNowManager.setConfigDetails method : ", (Throwable)var5);
      }
   }

   private JSONObject testConnection(JSONObject request, ADSResourceBundle rb) {
      this.extractFields(request);
      this.setTestMessage(rb);
      this.isMessageNeedsToBeResolved = Boolean.TRUE;
      IncidentTicketResponse response = this.createTicket(0, false);
      if (response.getStatus()) {
         String ticketID = response.getTicketID();
         if (ticketID.length() > 0 && !this.deleteTicket(ticketID)) {
            LOGGER.log(Level.SEVERE, "Service Now Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"Service Now", response.getStatus(), response.getResponse(), response.getError()}
         );
      }

      return new JSONObject().put("STATUS", response.getStatus()).put("MESSAGE", response.getError());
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

   public IncidentTicketResponse createTicket(HashMap map, int numRetries) throws Exception {
      this.setConfigDetails(this.getConfigDO());
      this.ticket_subject = (String)map.get("SUBJECT");
      this.ticket_message = (String)map.get("MESSAGE");
      return this.createTicket(numRetries, false);
   }

   private IncidentTicketResponse createTicket(int numRetries, Boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverURL = new URL("HTTPS", this.host + ".service-now.com", 443, "/api/now/table/incident?sysparm_display_value=all");
         HttpPost method = new HttpPost(serverURL.toString());
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "Service Now");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               JSONObject responseObj = new JSONObject(data).optJSONObject("result");
               responseJson = new JSONObject();
               JSONObject temp = responseObj != null ? responseObj.optJSONObject("sys_id") : null;
               String ticketID = temp == null ? null : temp.optString("value");
               String resourceURL = "https://$DOMAIN/now/nav/ui/classic/params/target/incident.do%3Fsys_id%3D$ID"
                  .replace("$DOMAIN", this.host + ".service-now.com")
                  .replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Service Now Ticket Creation Failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while Service Now Ticket Creation: ", (Throwable)var13);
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
         URL serverUrl = new URL("HTTPS", this.host + ".service-now.com", 443, "/api/now/table/incident/$ID?sysparm_display_value=all".replace("$ID", ticketID));
         HttpDelete method = new HttpDelete(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Service Now");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "Service Now Ticket deletion failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred while Service Now Ticket Deletion: ", (Throwable)var7);
      }

      return status;
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      return null;
   }

   private StringEntity getBodyEntity() {
      try {
         return new StringEntity(this.getBodyContent(this.ticket_subject, this.ticket_message), "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceNowManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() {
      String authentication = null;

      try {
         authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null ? AuthenticationUtil.getBasicAuth(this.username + ":" + this.password) : authentication;
         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while Service Now Basic Authentication : ", (Throwable)var3);
      }

      return authentication;
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "SERVICE_NOW_CLOUD");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("SERVICE_NOW_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host + ".service-now.com");
      rowMap.put("PORT", 443);
      rowMap.put("PROTOCOL", "HTTPS");
      rowMap.put("USERNAME", this.username);
      rowMap.put("PASSWORD", this.password);
      rowMap.put("AUTHENTICATION", "Basic");
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/api/now/table/incident?sysparm_display_value=all");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getBodyContent() {
      return this.getBodyContent(this.subject, this.message);
   }

   private String getBodyContent(String subject, String message) {
      JSONObject body = new JSONObject();

      try {
         body.put("short_description", subject);
         body.put("description", message);
      } catch (JSONException var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceNowManager.getBodyContent Method : ", (Throwable)var5);
      }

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
      this.setConfigDetails(dataObject);
      return this.getTicket(ticketID);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson;
      try {
         URL serverUrl = new URL("HTTPS", this.host + ".service-now.com", 443, "/api/now/table/incident/$ID?sysparm_display_value=all".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Service Now");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "Service Now Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Service Now Ticket Details Fetch failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceNowManager.getTicket method : ", (Throwable)var7);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_FETCH_FAILED.getMessage(), null
         );
      }

      return responseJson;
   }

   @Override
   public JSONObject processResponse(String data, Boolean isResolvedKeysNeeded) throws Exception {
      JSONObject fullTicketDetails = new JSONObject();

      try {
         JSONArray ticketDetailsArray = new JSONArray();
         JSONArray ticketDetailsResolvedArray = new JSONArray();
         List<JSONObject> ticketDetailsBody = new ArrayList<>();
         JSONObject responseJson = new JSONObject(data);
         JSONObject ticketData = responseJson.getJSONObject("result");
         JSONObject temp = ticketData.optJSONObject("number");
         String number = temp == null ? null : temp.optString("display_value");
         JSONObject ticketField = new JSONObject()
            .put("key", "ticket_number")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_NUMBER.getMessage())
            .put("value", number);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("sys_id");
         String sysID = temp == null ? null : temp.optString("value");
         ticketField = new JSONObject()
            .put("key", "sys_id")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SYS_ID.getMessage())
            .put("value", sysID);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("sys_created_on");
         String createdTime = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "created_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
            .put("value", createdTime);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("sys_updated_on");
         String lastUpdatedTime = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "last_updated_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_UPDATED_TIME.getMessage())
            .put("value", lastUpdatedTime);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("short_description");
         String subject = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "subject")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
            .put("value", subject);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("state");
         String statusName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "status")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
            .put("value", statusName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("severity");
         String severityName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "severity")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SEVERITY.getMessage())
            .put("value", severityName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("priority");
         String priorityName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "priority")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PRIORITY.getMessage())
            .put("value", priorityName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("urgency");
         String urgencyName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "urgency")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_URGENCY.getMessage())
            .put("value", urgencyName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("impact");
         String impactName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "impact")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_IMPACT.getMessage())
            .put("value", impactName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("assigned_to");
         String assigneeName = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "assignee")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
            .put("value", assigneeName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("due_date");
         String dueAt = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "due_at")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DUEAT.getMessage())
            .put("value", dueAt);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("description");
         String description = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "https://$DOMAIN/now/nav/ui/classic/params/target/incident.do%3Fsys_id%3D$ID"
            .replace("$DOMAIN", this.host + ".service-now.com")
            .replace("$ID", sysID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(sysID, resourceURL, this.tool_id);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing Service Now Ticket response: ", (Throwable)var26);
         throw new Exception(var26);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONObject errorObj = responseJson.optJSONObject("error");
            if (errorObj != null) {
               message = errorObj.optString("detail");
            }
         } else if (contentType != null && contentType.contains("text/html")) {
            String bodyHtml = data.substring(data.indexOf("<body>") + 6, data.lastIndexOf("</body>"));
            message = bodyHtml.substring(bodyHtml.indexOf("<h1>") + 4, bodyHtml.lastIndexOf("</h1>"));
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message : ", message);
         message = this.getProperMessage(message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceNowManager.processErrorResponse method : ", (Throwable)var7);
         throw new Exception(var7);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public String getProperMessage(String message) {
      if ("Required to provide Auth information".equals(message)) {
         message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }
}
