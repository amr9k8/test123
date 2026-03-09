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
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.client.methods.HttpPut;
import org.apache.http.entity.StringEntity;
import org.json.JSONArray;
import org.json.JSONObject;

public class KayakoManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(KayakoManager.class.getName());
   private final String protocol = "HTTPS";
   private String host = null;
   private String username = null;
   private String password = null;
   private String message = null;
   private String subject = null;
   private static final String TOOL_NAME = "Kayako";
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private String ticket_subject = "";
   private String ticket_message = "";
   private Long config_id;
   private Long tool_id;
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Locale locale = null;
   private TimeZone timeZone = null;
   private static String dateFormat = "yyyy-MM-dd'T'HH:mm:ss";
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
         response.put("SERVER_NAME", serverName.substring(0, serverName.indexOf(".kayako.com")));
         response.put("USERNAME", r.get("USERNAME"));
         response.put("SUBJECT", body.optString("subject", null));
         response.put("MESSAGE", body.optString("contents", null));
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
            this.host = serverName.substring(0, serverName.indexOf(".kayako.com"));
            this.username = (String)r.get("USERNAME");
            this.password = (String)r.get("PASSWORD");
            this.subject = body.optString("subject", null);
            this.message = body.optString("contents", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in KayakoManager.setConfigDetails method : ", (Throwable)var5);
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
            LOGGER.log(Level.SEVERE, "Kayako Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"Kayako", response.getStatus(), response.getResponse(), response.getError()}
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

   private IncidentTicketResponse createTicket(int numRetries, Boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverURL = new URL("HTTPS", this.host + ".kayako.com", "/api/v1/conversations.json");
         HttpPost method = new HttpPost(serverURL.toString());
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "Kayako");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               JSONObject responseObj = new JSONObject(data).optJSONObject("data");
               responseJson = new JSONObject();
               String ticketID = responseObj == null ? "" : responseObj.optString("id");
               String resourceURL = "https://$DOMAIN/agent/conversations/$ID".replace("$DOMAIN", this.host + ".kayako.com").replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Kayako Ticket creation failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while Kayako Ticket Creation: ", (Throwable)var12);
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
         URL serverUrl = new URL("HTTPS", this.host + ".kayako.com", "/api/v1/cases/$ID/trash.json".replace("$ID", ticketID));
         HttpPut method = new HttpPut(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Kayako");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "Kayako Ticket deletion failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred while Kayako Ticket Deletion : ", (Throwable)var7);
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
         LOGGER.log(Level.SEVERE, "Exception occurred in KayakoManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() {
      String authentication = null;

      try {
         authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null ? AuthenticationUtil.getBasicAuth(this.username, this.password) : authentication;
         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while Kayako Basic Authentication : ", (Throwable)var3);
      }

      return authentication;
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "KAYAKO_CLOUD");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("KAYAKO_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host + ".kayako.com");
      rowMap.put("PROTOCOL", "HTTPS");
      rowMap.put("USERNAME", this.username);
      rowMap.put("PASSWORD", this.password);
      rowMap.put("AUTHENTICATION", "Basic");
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/api/v1/conversations.json");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getBodyContent() {
      return this.getBodyContent(this.subject, this.message);
   }

   private String getBodyContent(String subject, String message) {
      JSONObject body = new JSONObject();
      body.put("subject", subject);
      body.put("contents", message);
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
         URL serverUrl = new URL("HTTPS", this.host + ".kayako.com", "/api/v1/conversations/$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Kayako");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "Kayako Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Kayako Ticket Details Fetch failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in KayakoManager.getTicket : ", (Throwable)var7);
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
         String assigneeName = null;
         String statusName = null;
         String priorityName = null;
         JSONObject responseJson = new JSONObject(data);
         JSONObject ticketData = responseJson.getJSONObject("data");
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
         String subject = ticketData.optString("subject");
         ticketField = new JSONObject()
            .put("key", "subject")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
            .put("value", subject);
         ticketDetailsBody.add(ticketField);
         JSONObject temp = ticketData.optJSONObject("status");
         String statusID = temp == null ? null : temp.optString("id");
         if (statusID != null) {
            statusName = this.getStatusNameByID(statusID);
         }

         ticketField = new JSONObject()
            .put("key", "status")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
            .put("value", statusName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("priority");
         String priorityID = temp == null ? null : temp.optString("id");
         if (priorityID != null) {
            priorityName = this.getPriorityNameByID(priorityID);
         }

         ticketField = new JSONObject()
            .put("key", "priority")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PRIORITY.getMessage())
            .put("value", priorityName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("assigned_agent");
         String assigneeID = temp == null ? null : temp.optString("id");
         if (assigneeID != null) {
            assigneeName = this.getAssigneeNameByID(assigneeID);
         }

         ticketField = new JSONObject()
            .put("key", "assignee")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
            .put("value", assigneeName);
         ticketDetailsBody.add(ticketField);
         String description = ticketData.optString("last_message_preview");
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "https://$DOMAIN/agent/conversations/$ID".replace("$DOMAIN", this.host + ".kayako.com").replace("$ID", ticketID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id, dateFormat);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing Kayako Ticket response : ", (Throwable)var25);
         throw new Exception(var25);
      }
   }

   public URL getAdditionalDetailsURL(String criteriaID, String criteriaApi) {
      URL serverUrl = null;

      try {
         serverUrl = new URL("HTTPS", this.host + ".kayako.com", criteriaApi.replace("$ID", criteriaID));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in KayakoManager.getAdditionalDetailsURL method : ", (Throwable)var5);
      }

      return serverUrl;
   }

   public String getPriorityNameByID(String priorityID) {
      String priorityName = null;

      try {
         URL priorityURL = this.getAdditionalDetailsURL(priorityID, "/api/v1/cases/priorities/$ID.json");
         if (priorityURL != null) {
            HttpGet method = new HttpGet(priorityURL.toString());
            IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
            IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Kayako");
            String data = response.getResponse();
            if (response.getStatus()) {
               JSONObject responseJson = new JSONObject(data).optJSONObject("data");
               priorityName = responseJson != null ? responseJson.optString("label") : null;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Kayako Ticket Priority Name Fetch failed . StatusCode : {0},Content-type : {1}",
                  new Object[]{response.getStatusCode(), response.getContentType()}
               );
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Kayako Ticket priority name : ", (Throwable)var8);
      }

      return priorityName;
   }

   public String getStatusNameByID(String statusID) {
      String statusName = null;

      try {
         URL statusURL = this.getAdditionalDetailsURL(statusID, "/api/v1/cases/statuses/$ID.json");
         if (statusURL != null) {
            HttpGet method = new HttpGet(statusURL.toString());
            IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
            IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Kayako");
            String data = response.getResponse();
            if (response.getStatus()) {
               JSONObject responseJson = new JSONObject(data).optJSONObject("data");
               statusName = responseJson != null ? responseJson.optString("label") : null;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Kayako Ticket Status Name Fetch failed . StatusCode : {0},Content-type : {1}",
                  new Object[]{response.getStatusCode(), response.getContentType()}
               );
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Kayako Ticket Status name : ", (Throwable)var8);
      }

      return statusName;
   }

   public String getAssigneeNameByID(String assigneeID) {
      String assigneeName = null;

      try {
         URL assigneeURL = this.getAdditionalDetailsURL(assigneeID, "/api/v1/users/$ID");
         if (assigneeURL != null) {
            HttpGet method = new HttpGet(assigneeURL.toString());
            IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
            IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Kayako");
            String data = response.getResponse();
            if (response.getStatus()) {
               JSONObject responseJson = new JSONObject(data).optJSONObject("data");
               assigneeName = responseJson != null ? responseJson.optString("full_name") : null;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Kayako Ticket Assignee name Fetch failed . StatusCode : {0},Content-type : {1}",
                  new Object[]{response.getStatusCode(), response.getContentType()}
               );
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Kayako Ticket Assignee name : ", (Throwable)var8);
      }

      return assigneeName;
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONArray ticketErrorArray = responseJson.optJSONArray("errors");
            statusCode = responseJson.optInt("status");
            if (statusCode != 0 && ticketErrorArray != null && ticketErrorArray.length() > 0) {
               message = ticketErrorArray.getJSONObject(0).optString("message");
            }
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message : {0}", message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in KayakoManager.processErrorResponse method : ", (Throwable)var7);
         throw new Exception(var7);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }
}
