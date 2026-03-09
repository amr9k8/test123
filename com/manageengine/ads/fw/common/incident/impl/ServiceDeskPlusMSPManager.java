package com.manageengine.ads.fw.common.incident.impl;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.IncidentManagementConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementInterface;
import com.manageengine.ads.fw.common.incident.IncidentManagementStatus;
import com.manageengine.ads.fw.common.incident.IncidentManagementTicketDetailsAdapter;
import com.manageengine.ads.fw.common.incident.IncidentManagementUtil;
import com.manageengine.ads.fw.common.incident.IncidentTicketResponse;
import com.manageengine.ads.fw.common.incident.ServiceDeskPlusUtil;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.http.Header;
import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.message.BasicNameValuePair;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServiceDeskPlusMSPManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(ServiceDeskPlusMSPManager.class.getName());
   private String host = null;
   private int port = 8080;
   private String protocol = null;
   private String account = "Sample Account";
   private String site = "Sample Site";
   private String requester = "Administrator";
   private String requestTemplate = "Default Request";
   private String subject = null;
   private String message = null;
   private String apikey = null;
   private static final String TOOL_NAME = "SDP MSP";
   private static final long RETRY_AFTER_DURATION = 310000L;
   private static final double JITTER_MULTIPLIER = 0.01;
   private String ticket_subject = "";
   private String ticket_message = "";
   private Long config_id;
   private Long tool_id;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private boolean isRetryOpted = false;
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
         String portNum = request.optString("PORT", null);
         if (portNum != null) {
            this.port = Integer.valueOf(portNum);
         }

         this.protocol = request.optString("SERVER_PROTOCOL", null);
         this.apikey = request.optString("APIKEY", null);
         this.subject = request.optString("SUBJECT", null);
         this.message = request.optString("MESSAGE", null);
         this.account = request.optString("ACCOUNT", "");
         this.account = this.account.length() == 0 ? "Sample Account" : this.account;
         this.site = request.optString("SITE", "");
         this.site = this.site.length() == 0 ? "Sample Site" : this.site;
         this.requester = request.optString("REQUESTER", "");
         this.requester = this.requester.length() == 0 ? "Administrator" : this.requester;
         this.requestTemplate = request.optString("REQUEST_TEMPLATE", "");
         this.requestTemplate = this.requestTemplate.length() == 0 ? "Default Request" : this.requestTemplate;
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         response.put("SERVER_NAME", r.get("SERVER_NAME"));
         response.put("SERVER_PROTOCOL", r.get("PROTOCOL"));
         response.put("PORT", r.get("PORT"));
         String bodyFields = (String)r.get("BODY_FIELDS");
         JSONObject input = new JSONObject(bodyFields.substring(bodyFields.indexOf("{"), bodyFields.lastIndexOf("}") + 1));
         JSONObject request = input.getJSONObject("request");
         response.put("ACCOUNT", request.getJSONObject("account").optString("name", null));
         response.put("SITE", request.getJSONObject("site").optString("name", null));
         response.put("REQUESTER", request.getJSONObject("requester").optString("name", null));
         response.put("REQUEST_TEMPLATE", request.getJSONObject("template").optString("name", null));
         response.put("SUBJECT", request.optString("subject", null));
         response.put("MESSAGE", request.optString("description", null));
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
            this.host = (String)r.get("SERVER_NAME");
            this.port = ((Long)r.get("PORT")).intValue();
            this.protocol = (String)r.get("PROTOCOL");
            this.apikey = (String)r.get("PASSWORD");
            String bodyFields = (String)r.get("BODY_FIELDS");
            JSONObject input = new JSONObject(bodyFields.substring(bodyFields.indexOf("{"), bodyFields.lastIndexOf("}") + 1));
            JSONObject request = input.getJSONObject("request");
            this.account = request.getJSONObject("account").optString("name", null);
            this.site = request.getJSONObject("site").optString("name", null);
            this.requester = request.getJSONObject("requester").optString("name", null);
            this.requestTemplate = request.getJSONObject("template").optString("name", null);
            this.subject = request.optString("subject", null);
            this.message = request.optString("description", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusMSPManager.setConfigDetails method : ", (Throwable)var6);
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
            LOGGER.log(Level.SEVERE, "SDP MSP Test Ticket Move to trash Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"SDP MSP", response.getStatus(), response.getResponse(), response.getError()}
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
      this.isRetryOpted = numRetries > 0 || this.isRetryOpted;
      return this.createTicket(numRetries, processResponse);
   }

   private IncidentTicketResponse createTicket(int numRetries, boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverURL = new URL(this.protocol, this.host, this.port, "/api/v3/requests");
         HttpPost method = new HttpPost(serverURL.toString());
         method.setHeader("TECHNICIAN_KEY", this.apikey);
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(15000, method, "application/x-www-form-urlencoded; charset=utf-8", null);
         response = IncidentManagementUtil.sendRequest(method, numRetries, "SDP MSP");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               JSONObject responseObj = new JSONObject(data).optJSONObject("request");
               String ticketID = responseObj == null ? "" : responseObj.optString("id");
               String resourceURL = "$PROTOCOL://$HOST:$PORT/WorkOrder.do?woMode=viewWO&woID=$ID"
                  .replace("$PROTOCOL", this.protocol)
                  .replace("$HOST", this.host)
                  .replace("$PORT", this.port + "")
                  .replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "SDP MSP Ticket Creation Failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            String contentType = response.getContentType();
            responseJson = this.processErrorResponse(data, response.getStatusCode(), contentType);
            if (this.isRetryOpted && contentType != null && contentType.contains("application/json")) {
               JSONObject responseStatus = new JSONObject(data).getJSONObject("response_status");
               long ticketStatusCode = responseStatus.optLong("status_code");
               if ((
                     ticketStatusCode == 4015L
                        || ticketStatusCode == 4000L && responseStatus.optJSONArray("messages").optJSONObject(0).optLong("status_code") == 4001L
                  )
                  && numRetries > 0) {
                  return this.retryCreateTicket(numRetries);
               }
            }

            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while SDP MSP Ticket Creation: ", (Throwable)var12);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_CREATION_FAILED.getMessage(), null
         );
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   private IncidentTicketResponse retryCreateTicket(int retryCount) {
      IncidentManagementUtil.waitForRetry(retryCount, 310000L, 0.01, "SDP MSP");
      return this.createTicket(retryCount - 1, false);
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      boolean status = true;

      try {
         URL serverUrl = new URL(this.protocol, this.host, this.port, "/api/v3/requests/$ID/move_to_trash".replace("$ID", ticketID));
         HttpDelete method = new HttpDelete(serverUrl.toString());
         method.setHeader("TECHNICIAN_KEY", this.apikey);
         IncidentManagementUtil.setMethodParams(method, null, null);
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "SDP MSP");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "SDP MSP Ticket deletion failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusMSPManager.deleteTicket method : ", (Throwable)var7);
      }

      return status;
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      return null;
   }

   private UrlEncodedFormEntity getBodyEntity() {
      try {
         ArrayList<NameValuePair> params = new ArrayList<>();
         params.add(new BasicNameValuePair("input_data", this.getInputData(this.ticket_subject, this.ticket_message)));
         return new UrlEncodedFormEntity(params, "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusMSPManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "SERVICE_DESK_MSP_ONPREMISE");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("SERVICE_DESK_MSP_ONPREMISE");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host);
      rowMap.put("PORT", this.port);
      rowMap.put("PROTOCOL", this.protocol);
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("API_URL", "/api/v3/requests");
      rowMap.put("PASSWORD", this.apikey);
      rowMap.put("AUTHENTICATION", "None");
      rowMap.put("CONTENT_TYPE", "application/x-www-form-urlencoded; charset=utf-8");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getBodyContent() {
      return "input_data=" + this.getInputData(this.subject, this.message);
   }

   private String getInputData(String subject, String message) {
      JSONObject input = new JSONObject();
      JSONObject request = new JSONObject();
      JSONObject requester = new JSONObject();
      JSONObject account = new JSONObject();
      JSONObject template = new JSONObject();
      JSONObject site = new JSONObject();
      request.put("subject", subject);
      request.put("description", message);
      requester.put("name", this.requester);
      request.put("requester", requester);
      account.put("name", this.account);
      request.put("account", account);
      template.put("name", this.requestTemplate);
      request.put("template", template);
      site.put("name", this.site);
      request.put("site", site);
      input.put("request", request);
      return input.toString();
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
         URL serverUrl = new URL(this.protocol, this.host, this.port, "/api/v3/requests/$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         method.setHeader("TECHNICIAN_KEY", this.apikey);
         IncidentManagementUtil.setMethodParams(method, null, null);
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "SDP MSP");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "SDP MSP Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "SDP MSP Ticket Details Fetch failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusMSPManager.getTicket method : ", (Throwable)var7);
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
         JSONObject ticketData = responseJson.getJSONObject("request");
         String ticketID = ticketData.optString("id");
         JSONObject ticketField = new JSONObject()
            .put("key", "ticket_id")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ID.getMessage())
            .put("value", ticketID);
         ticketDetailsBody.add(ticketField);
         JSONObject temp = ticketData.optJSONObject("deleted_by");
         if (temp != null) {
            String deletedByName = temp.optString("name");
            if (deletedByName.length() > 0) {
               ticketField = new JSONObject()
                  .put("key", "deleted_by")
                  .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DELETED_BY.getMessage())
                  .put("value", deletedByName);
               ticketDetailsBody.add(ticketField);
            }
         }

         temp = ticketData.optJSONObject("deleted_on");
         if (temp != null) {
            String deletedOn = temp.optString("display_value");
            if (deletedOn.length() > 0) {
               ticketField = new JSONObject()
                  .put("key", "deleted_on")
                  .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DELETED_ON.getMessage())
                  .put("value", deletedOn);
               ticketDetailsBody.add(ticketField);
            }
         }

         String createdTime = ticketData.getJSONObject("created_time").optString("display_value");
         ticketField = new JSONObject()
            .put("key", "created_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
            .put("value", createdTime);
         ticketDetailsBody.add(ticketField);
         String subject = ticketData.optString("subject");
         ticketField = new JSONObject()
            .put("key", "subject")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
            .put("value", subject);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("account");
         String accountName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "account")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ACCOUNT.getMessage())
            .put("value", accountName);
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
         temp = ticketData.optJSONObject("technician");
         String assigneeName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "assignee")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
            .put("value", assigneeName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("assigned_time");
         String assignedTime = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "assigned_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNED_TIME.getMessage())
            .put("value", assignedTime);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("due_by_time");
         String dueAt = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "due_at")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DUEAT.getMessage())
            .put("value", dueAt);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("site");
         String siteName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "site")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SITE.getMessage())
            .put("value", siteName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("mode");
         String modeName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "mode")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_MODE.getMessage())
            .put("value", modeName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("level");
         String levelName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "level")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_LEVEL.getMessage())
            .put("value", levelName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("template");
         String templateName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "template")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_TEMPLATE.getMessage())
            .put("value", templateName);
         ticketDetailsBody.add(ticketField);
         String description = ticketData.optString("description").replaceAll("\\<.*?\\>", "");
         description = StringEscapeUtils.unescapeHtml4(description);
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "$PROTOCOL://$HOST:$PORT/WorkOrder.do?woMode=viewWO&woID=$ID"
            .replace("$PROTOCOL", this.protocol)
            .replace("$HOST", this.host)
            .replace("$PORT", this.port + "")
            .replace("$ID", ticketID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing SDP MSP Ticket response : ", (Throwable)var27);
         throw new Exception(var27);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONObject responseStatus = responseJson.optJSONObject("response_status");
            JSONArray messages = responseStatus != null ? responseStatus.optJSONArray("messages") : null;
            if (messages != null && messages.length() > 0) {
               JSONObject messageObj = messages.getJSONObject(0);
               if (messageObj.getInt("status_code") == 4012) {
                  message = ServiceDeskPlusUtil.getSDPMandatoryErrorMessage(
                     messageObj, this.requestTemplate, "ads.incident.ticket.service_desk_msp_onpremise", this.isMessageNeedsToBeResolved
                  );
               } else if (messageObj.getInt("status_code") == 4001) {
                  message = ServiceDeskPlusUtil.getRequestTemplateErrorMessage(messageObj, this.isMessageNeedsToBeResolved);
               } else {
                  message = messageObj.optString("message");
               }
            }
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message : ", message);
         message = this.getProperMessage(message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusMSPManager.processErrorResponse method : ", (Throwable)var9);
         throw new Exception(var9);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public String getProperMessage(String message) {
      switch (message) {
         case "Invalid URL":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_INVALID_MESSAGE.getMessage();
            break;
         case "Invalid Input":
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_MSP_INVALID_INPUT.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }
}
