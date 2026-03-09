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
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.Header;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.json.JSONObject;

public class BMCRemedyManager implements IncidentManagementInterface, IncidentManagementConstants {
   private static final Logger LOGGER = Logger.getLogger(BMCRemedyManager.class.getName());
   private String host = null;
   private int port = 8008;
   private String username = null;
   private String password = null;
   private String message = null;
   private String protocol = null;
   private static final String TOOL_NAME = "BMC Remedy Service Desk";
   private String ticket_message = "";
   private String test_user = "";
   private Long config_id;
   private Long tool_id;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private boolean isRetryOpted = false;
   private Boolean isValuesSet = false;

   private void setTestMessage(ADSResourceBundle rb) {
      this.test_user = IncidentManagementUtil.getProductName(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject reqJsonObject) {
      if (reqJsonObject != null) {
         this.host = reqJsonObject.optString("SERVER_NAME", null);
         this.port = Integer.parseInt(reqJsonObject.optString("PORT", null));
         this.protocol = reqJsonObject.optString("SERVER_PROTOCOL", null);
         this.username = reqJsonObject.optString("USERNAME", null);
         this.password = reqJsonObject.optString("PASSWORD", null);
         this.message = reqJsonObject.optString("MESSAGE", null);
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("values");
         response.put("SERVER_NAME", r.get("SERVER_NAME"));
         response.put("PORT", r.get("PORT"));
         response.put("SERVER_PROTOCOL", r.get("PROTOCOL"));
         response.put("USERNAME", r.get("USERNAME"));
         response.put("MESSAGE", bodyContent.optString("Description", null));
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
            JSONObject bodyContent = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("values");
            this.host = (String)r.get("SERVER_NAME");
            this.port = ((Long)r.get("PORT")).intValue();
            this.protocol = (String)r.get("PROTOCOL");
            this.username = (String)r.get("USERNAME");
            this.password = (String)r.get("PASSWORD");
            this.message = bodyContent.optString("Description", null);
         }

         this.isValuesSet = true;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred in BMCRemedyManager.setConfigDetails method : ", (Throwable)var4);
      }
   }

   private JSONObject testConnection(JSONObject request, ADSResourceBundle rb) {
      this.extractFields(request);
      this.setTestMessage(rb);
      IncidentTicketResponse response = this.createTicket(0, false);
      LOGGER.log(
         Level.FINE,
         "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
         new Object[]{"BMC Remedy Service Desk", response.getStatus(), response.getResponse(), response.getError()}
      );
      return new JSONObject().put("STATUS", response.getStatus()).put("MESSAGE", response.getError());
   }

   public void setTicketMessage(JSONObject macrosMap) {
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

   private IncidentTicketResponse createTicket(int numRetries, Boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();
      JSONObject responseJson = null;

      try {
         String authentication = this.getAuthentication();
         if (authentication == null) {
            return response;
         }

         URL serverURL = new URL(this.protocol, this.host, this.port, "/api/arsys/v1/entry/HPD:IncidentInterface_Create");
         HttpPost method = new HttpPost(serverURL.toString());
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", authentication);
         response = IncidentManagementUtil.sendRequest(method, numRetries, "BMC Remedy Service Desk");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
            }
         } else {
            LOGGER.log(Level.SEVERE, "BMC Remedy Service Desk Ticket Creation Failed. Response Status Code: {0}", String.valueOf(response.getStatusCode()));
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while BMC Remedy Service Desk Ticket Creation: ", (Throwable)var9);
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      return false;
   }

   @Override
   public JSONObject updateTicket(String ticketID, JSONObject change, Boolean processResponse) {
      return null;
   }

   private StringEntity getBodyEntity() {
      try {
         return new StringEntity(this.getBodyContent(this.test_user, this.ticket_message), "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in BMCRemedyManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() {
      String authentication = null;

      try {
         authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null
            ? AuthenticationUtil.getARJWTAuth(this.protocol, this.host, this.port, "/api/jwt/login", this.username, this.password)
            : authentication;
         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while BMC Remedy Service Desk AR-JWT Authentication : ", (Throwable)var3);
      }

      return authentication;
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      return IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "BMC_REMEDY_ONPREMISE");
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("BMC_REMEDY_ONPREMISE");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host);
      rowMap.put("PORT", this.port);
      rowMap.put("PROTOCOL", this.protocol);
      rowMap.put("USERNAME", this.username);
      rowMap.put("PASSWORD", this.password);
      rowMap.put("AUTHENTICATION", "AR-JWT");
      rowMap.put("AUTH_TOKENS", this.getAuthToken());
      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/api/arsys/v1/entry/HPD:IncidentInterface_Create");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getAuthToken() {
      JSONObject authToken = new JSONObject();

      try {
         authToken.put("authAPI", "/api/jwt/login");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in BMCRemedyManager.getAuthToken Method : ", (Throwable)var3);
      }

      return authToken.toString();
   }

   private String getBodyContent() {
      return this.getBodyContent(this.username, this.message);
   }

   private String getBodyContent(String username, String message) {
      JSONObject body = new JSONObject();
      JSONObject values = new JSONObject();

      try {
         values.put("First_Name", username);
         values.put("Last_Name", username);
         values.put("Description", message);
         values.put("Impact", "1-Extensive/Widespread");
         values.put("Urgency", "1-Critical");
         values.put("Status", "Assigned");
         values.put("Reported Source", "Direct Input");
         values.put("Service_Type", "User Service Restoration");
         values.put("z1D_Action", "CREATE");
         body.put("values", values);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in BMCRemedyManager.getBodyContent Method : ", (Throwable)var6);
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
      this.setConfigDetails(dataObject);
      return this.getTicket(ticketID);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson = null;
      CloseableHttpResponse response = null;
      return responseJson;
   }

   @Override
   public JSONObject processResponse(String data, Boolean isResolvedKeysNeeded) throws Exception {
      JSONObject fullTicketDetails = new JSONObject();

      try {
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing BMC REMEDY Ticket response : ", (Throwable)var5);
         throw new Exception(var5);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      try {
         String message = "";
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            if (responseJson.has("messageType") && responseJson.getString("messageType").equals("ERROR")) {
               message = responseJson.optString("messageText", "") + "\n" + responseJson.optString("messageAppendedText");
            }
         }

         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {1}, contentType: {2} .", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in BMCRemedyManager.processErrorResponse method : ", (Throwable)var6);
         throw new Exception(var6);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }
}
