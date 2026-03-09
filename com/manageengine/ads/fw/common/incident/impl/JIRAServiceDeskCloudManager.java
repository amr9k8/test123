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
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.IOException;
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
import org.json.JSONObject;

public class JIRAServiceDeskCloudManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(JIRAServiceDeskCloudManager.class.getName());
   private String host = null;
   private int port = 443;
   private String emailId = null;
   private String apikey = null;
   private String message = null;
   private String subject = null;
   private String projectName = null;
   private String issueType = null;
   private String protocol = "HTTPS";
   private static final String TOOL_NAME = "JIRA Cloud";
   private static final int SUBJECT_MAX_LENGTH = 255;
   private String ticket_subject = "";
   private String ticket_message = "";
   private Long config_id;
   private Long tool_id;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject reqJsonObject) {
      if (reqJsonObject != null) {
         this.host = reqJsonObject.optString("SERVER_NAME", null);
         this.apikey = reqJsonObject.optString("PASSWORD", null);
         this.subject = reqJsonObject.optString("SUBJECT", null);
         this.message = reqJsonObject.optString("MESSAGE", null);
         this.projectName = reqJsonObject.optString("PROJECT_NAME", null);
         this.issueType = reqJsonObject.optString("ISSUE_TYPE", null);
         this.emailId = reqJsonObject.optString("EMAILID", null);
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("fields");
         String serverName = (String)r.get("SERVER_NAME");
         response.put("SERVER_NAME", serverName.substring(0, serverName.indexOf(".atlassian.net")));
         response.put("PORT", r.get("PORT"));
         response.put("SERVER_PROTOCOL", r.get("PROTOCOL"));
         response.put("EMAILID", r.get("USERNAME"));
         response.put("PROJECT_NAME", bodyContent.getJSONObject("project").optString("key", null));
         response.put("ISSUE_TYPE", bodyContent.getJSONObject("issuetype").optString("name", null));
         response.put("SUBJECT", bodyContent.optString("summary", null));
         response.put(
            "MESSAGE",
            bodyContent.getJSONObject("description").getJSONArray("content").getJSONObject(0).getJSONArray("content").getJSONObject(0).optString("text", null)
         );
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
            this.host = serverName.substring(0, serverName.indexOf(".atlassian.net"));
            this.port = ((Long)r.get("PORT")).intValue();
            this.protocol = (String)r.get("PROTOCOL");
            this.emailId = (String)r.get("USERNAME");
            this.apikey = (String)r.get("PASSWORD");
            JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("fields");
            this.projectName = bodyContent.getJSONObject("project").optString("key", null);
            this.issueType = bodyContent.getJSONObject("issuetype").optString("name", null);
            this.subject = bodyContent.optString("summary", null);
            this.message = bodyContent.getJSONObject("description")
               .getJSONArray("content")
               .getJSONObject(0)
               .getJSONArray("content")
               .getJSONObject(0)
               .optString("text", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred in JIRAServiceDeskCloudManager.setConfigDetails method : ", (Throwable)var5);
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
            LOGGER.log(Level.SEVERE, "JIRA Cloud Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"JIRA Cloud", response.getStatus(), response.getResponse(), response.getError()}
         );
      }

      return new JSONObject().put("STATUS", response.getStatus()).put("MESSAGE", response.getError());
   }

   public void setTicketMessage(JSONObject macroMap) {
      this.ticket_subject = StringUtil.truncate(IncidentManagementUtil.replaceMacros(this.subject, macroMap, "–"), 255);
      this.ticket_message = IncidentManagementUtil.replaceMacros(this.message, macroMap, "–");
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

   private IncidentTicketResponse createTicket(int numRetries, boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();
      JSONObject responseJson = null;

      try {
         URL serverURL = new URL(this.protocol, this.host + ".atlassian.net", this.port, "/rest/api/3/issue");
         HttpPost method = new HttpPost(serverURL.toString());
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "JIRA Cloud");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               JSONObject ticketResponse = new JSONObject(data);
               String ticketID = ticketResponse.optString("id");
               String key = ticketResponse.optString("key");
               String projectKey = key.equals("") ? "" : key.split("-")[0];
               String resourceURL = "https://$DOMAIN/jira/servicedesk/projects/$KEY/queues/custom/2/$ID"
                  .replace("$DOMAIN", this.host + ".atlassian.net")
                  .replace("$KEY", projectKey)
                  .replace("$ID", key);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "JIRA Cloud Ticket creation failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (IOException var14) {
         LOGGER.log(Level.SEVERE, "IOException occurred while JIRA Cloud Ticket Creation: ", (Throwable)var14);
         if (numRetries > 0) {
            return this.retryCreateTicket(numRetries);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred while JIRA Cloud Ticket Creation: ", (Throwable)var15);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_CREATION_FAILED.getMessage(), null
         );
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   private IncidentTicketResponse retryCreateTicket(int retryCount) {
      IncidentManagementUtil.waitForRetry(retryCount, 1000L, 0.2, "JIRA Cloud");
      return this.createTicket(retryCount - 1, false);
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      boolean status = true;

      try {
         URL serverUrl = new URL(this.protocol, this.host + ".atlassian.net", this.port, "/rest/api/3/issue/$ID".replace("$ID", ticketID));
         HttpDelete method = new HttpDelete(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "JIRA Cloud");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "JIRA Cloud Ticket deletion failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred while JIRA Cloud Ticket Deletion : ", (Throwable)var7);
      }

      return status;
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      return null;
   }

   private StringEntity getBodyEntity() {
      try {
         return new StringEntity(this.getBodyContent(this.projectName, this.issueType, this.ticket_subject, this.ticket_message), "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in JIRAServiceDeskCloudManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() {
      String authentication = null;

      try {
         authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null ? AuthenticationUtil.getBasicAuth(this.emailId, this.apikey) : authentication;
         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while JIRA Cloud Basic Authentication : ", (Throwable)var3);
      }

      return authentication;
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "JIRA_SERVICE_DESK_CLOUD");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("JIRA_SERVICE_DESK_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host + ".atlassian.net");
      rowMap.put("PORT", this.port);
      rowMap.put("PROTOCOL", this.protocol);
      rowMap.put("USERNAME", this.emailId);
      rowMap.put("PASSWORD", this.apikey);
      rowMap.put("AUTHENTICATION", "Basic");
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/rest/api/3/issue");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getBodyContent() {
      return this.getBodyContent(this.projectName, this.issueType, this.subject, this.message);
   }

   private String getBodyContent(String projectName, String issueType, String subject, String message) {
      JSONObject body = new JSONObject();
      JSONObject fields = new JSONObject();
      JSONObject inner = new JSONObject();
      JSONArray tempArray = new JSONArray();
      inner.put("key", projectName);
      fields.put("project", inner);
      fields.put("summary", subject);
      inner = new JSONObject();
      inner.put("name", issueType);
      fields.put("issuetype", inner);
      inner = new JSONObject();
      inner.put("text", message);
      inner.put("type", "text");
      tempArray.put(inner);
      inner = new JSONObject();
      inner.put("type", "paragraph");
      inner.put("content", tempArray);
      tempArray = new JSONArray();
      tempArray.put(inner);
      inner = new JSONObject();
      inner.put("type", "doc");
      inner.put("version", 1);
      inner.put("content", tempArray);
      fields.put("description", inner);
      body.put("fields", fields);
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
         URL serverUrl = new URL(this.protocol, this.host + ".atlassian.net", this.port, "/rest/api/3/issue/$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "JIRA Cloud");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "JIRA Cloud Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "JIRA Cloud Ticket Details Fetch failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in JIRAServiceDeskCloudManager.getTicket : ", (Throwable)var7);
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
         String ticketID = responseJson.optString("id");
         String key = responseJson.optString("key");
         String projectKey = key.split("-")[0];
         if (!responseJson.has("fields") && ticketID.length() > 0) {
            responseJson = this.getAllDetailsInTicket(ticketID);
         }

         JSONObject ticketData = responseJson != null ? responseJson.optJSONObject("fields") : null;
         if (ticketData != null) {
            JSONObject ticketField = new JSONObject()
               .put("key", "ticket_id")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ID.getMessage())
               .put("value", ticketID);
            ticketDetailsBody.add(ticketField);
            ticketField = new JSONObject()
               .put("key", "ticket_key")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_KEY.getMessage())
               .put("value", key);
            ticketDetailsBody.add(ticketField);
            JSONObject temp = ticketData.optJSONObject("project");
            String projectName = temp == null ? null : temp.optString("name");
            ticketField = new JSONObject()
               .put("key", "project")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PROJECT.getMessage())
               .put("value", projectName);
            ticketDetailsBody.add(ticketField);
            temp = ticketData.optJSONObject("creator");
            String timeZone = temp == null ? null : temp.optString("timeZone");
            ticketField = new JSONObject()
               .put("key", "time_zone")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_TIMEZONE.getMessage())
               .put("value", timeZone);
            ticketDetailsBody.add(ticketField);
            String createdTime = IncidentManagementUtil.convertJIRATimeToNormalTime(ticketData.optString("created"));
            ticketField = new JSONObject()
               .put("key", "created_time")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
               .put("value", createdTime);
            ticketDetailsBody.add(ticketField);
            String lastUpdatedTime = IncidentManagementUtil.convertJIRATimeToNormalTime(ticketData.optString("updated"));
            ticketField = new JSONObject()
               .put("key", "last_updated_time")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_UPDATED_TIME.getMessage())
               .put("value", lastUpdatedTime);
            ticketDetailsBody.add(ticketField);
            String subject = ticketData.optString("summary");
            ticketField = new JSONObject()
               .put("key", "subject")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
               .put("value", subject);
            ticketDetailsBody.add(ticketField);
            temp = ticketData.optJSONObject("status");
            String statusName = temp == null ? null : temp.optString("name");
            ticketField = new JSONObject()
               .put("key", "status")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
               .put("value", statusName);
            ticketDetailsBody.add(ticketField);
            temp = ticketData.optJSONObject("priority");
            String priorityName = temp == null ? null : temp.optString("name");
            ticketField = new JSONObject()
               .put("key", "priority")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PRIORITY.getMessage())
               .put("value", priorityName);
            ticketDetailsBody.add(ticketField);
            temp = ticketData.optJSONObject("reporter");
            String reporterName = temp == null ? null : temp.optString("displayName");
            ticketField = new JSONObject()
               .put("key", "reporter")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_REPORTER.getMessage())
               .put("value", reporterName);
            ticketDetailsBody.add(ticketField);
            temp = ticketData.optJSONObject("assignee");
            String assigneeName = temp == null ? null : temp.optString("displayName");
            ticketField = new JSONObject()
               .put("key", "assignee")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
               .put("value", assigneeName);
            ticketDetailsBody.add(ticketField);
            JSONObject mainDescriptionObj = ticketData.optJSONObject("description");
            JSONArray contentArray = mainDescriptionObj == null ? null : mainDescriptionObj.optJSONArray("content");
            String description = "";
            if (contentArray != null) {
               for (int content = 0; content < contentArray.length(); content++) {
                  JSONArray descriptionArr = contentArray.getJSONObject(content).optJSONArray("content");
                  description = description
                     + (descriptionArr != null && descriptionArr.length() != 0 ? descriptionArr.getJSONObject(0).optString("text") + " " : "");
               }
            }

            ticketField = new JSONObject()
               .put("key", "description")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
               .put("value", description.length() == 0 ? null : description.substring(0, description.length() - 1));
            ticketDetailsBody.add(ticketField);
         }

         String resourceURL = "https://$DOMAIN/jira/servicedesk/projects/$KEY/queues/custom/2/$ID"
            .replace("$DOMAIN", this.host + ".atlassian.net")
            .replace("$KEY", projectKey)
            .replace("$ID", key);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing JIRA Cloud Ticket response : ", (Throwable)var28);
         throw new Exception(var28);
      }
   }

   public JSONObject getAllDetailsInTicket(String ticketID) throws Exception {
      JSONObject responseJson = null;

      try {
         URL serverUrl = new URL(this.protocol, this.host + ".atlassian.net", this.port, "/rest/api/3/issue/$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "JIRA Cloud");
         String data = response.getResponse();
         if (response.getStatus()) {
            responseJson = new JSONObject(data);
         } else {
            LOGGER.log(
               Level.SEVERE, "JIRA Cloud fetching ticket details failed in getAllDetailsInTicket method....Ticket details fetch Call Response : {0}", data
            );
         }

         return responseJson;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting JIRA Cloud Ticket Details : ", (Throwable)var7);
         throw new Exception(var7);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";
      String tempMsg = data;

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONArray errorMessages = responseJson.optJSONArray("errorMessages");
            JSONObject error = responseJson.optJSONObject("errors");
            if (errorMessages != null && errorMessages.length() > 0) {
               Object errorMsg = errorMessages.opt(0);
               message = errorMsg != null ? errorMsg.toString() : message;
            } else if (error != null) {
               message = error.optString("issuetype");
               message = message + error.optString("project");
            }
         } else if (contentType != null && contentType.contains("text/plain")) {
            message = data.trim();
         } else if (contentType != null && contentType.contains("text/html")) {
            if (tempMsg.contains("AUTHENTICATION_DENIED") || tempMsg.contains("AUTHENTICATED_FAILED")) {
               message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
            } else if (statusCode == 404 && tempMsg.contains("<h1>") && tempMsg.contains("</h1>")) {
               message = tempMsg.substring(tempMsg.indexOf("<h1>") + 4, tempMsg.indexOf("</h1>"));
            }
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message : {0}", message);
         message = this.getProperMessage(message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in JIRAServiceDeskCloudManager.processErrorResponse method : ", (Throwable)var10);
         throw new Exception(var10);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public String getProperMessage(String message) {
      switch (message) {
         case "Page unavailable":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_SERVER_NOT_REACHABLE.getMessage();
            break;
         case "Specify an issue type":
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.JIRA_VALID_ISSUE_TYPE.getMessage();
            break;
         case "Basic authentication with passwords is deprecated.  For more information, see: https://developer.atlassian.com/cloud/confluence/deprecation-notice-basic-auth/":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }
}
