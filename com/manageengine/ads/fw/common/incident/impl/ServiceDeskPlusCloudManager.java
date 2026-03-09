package com.manageengine.ads.fw.common.incident.impl;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.AuthenticationConstants;
import com.manageengine.ads.fw.common.api.AuthenticationUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.IncidentManagementConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementInterface;
import com.manageengine.ads.fw.common.incident.IncidentManagementStatus;
import com.manageengine.ads.fw.common.incident.IncidentManagementTicketDetailsAdapter;
import com.manageengine.ads.fw.common.incident.IncidentManagementUtil;
import com.manageengine.ads.fw.common.incident.IncidentTicketResponse;
import com.manageengine.ads.fw.common.incident.ServiceDeskPlusUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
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

public class ServiceDeskPlusCloudManager implements IncidentManagementInterface, IncidentManagementConstants, AuthenticationConstants {
   private static final Logger LOGGER = Logger.getLogger(ServiceDeskPlusCloudManager.class.getName());
   private String dataCenter = null;
   private String portal = null;
   private String subject = null;
   private String message = null;
   private String template = null;
   private String clientID = null;
   private String clientSecretID = null;
   private String previousClientID = null;
   private String previousClientSecretID = null;
   private String generateToken = null;
   private String accessToken = null;
   private String refreshToken = null;
   private String previousRedirectURI = null;
   private String redirectURI = null;
   private boolean isRefreshTokenChanged = true;
   private long accessTokenTimeout;
   private static final long FIVE_MINUTES = 300L;
   private static final String TOOL_NAME = "SDP Cloud";
   private static final long RETRY_AFTER_DURATION = 310000L;
   private static final double JITTER_MULTIPLIER = 0.01;
   private String ticket_subject = "";
   private String ticket_message = "";
   private JSONObject additionalFields = null;
   private Long config_id;
   private Long tool_id;
   private int failed_count;
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private boolean isRetryOpted = false;
   private boolean isAccessTokenNeededToBeInCache = false;
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject request) {
      if (request != null) {
         this.dataCenter = request.optString("SERVER_NAME", null);
         this.portal = request.optString("PORTAL", "itdesk");
         this.clientID = request.optString("CLIENT_ID", null);
         this.clientSecretID = request.optString("CLIENT_SECRET_ID", null);
         this.redirectURI = request.optString("REDIRECT_URI", null);
         this.subject = request.optString("SUBJECT", null);
         this.message = request.optString("MESSAGE", null);
         this.template = request.optString("REQUEST_TEMPLATE", null);
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         String serverName = (String)r.get("SERVER_NAME");
         String apiURL = (String)r.get("API_URL");
         response.put("SERVER_NAME", IncidentManagementUtil.getSDPODDataCenter(serverName));
         response.put("PORTAL", apiURL.split("/")[2]);
         String bodyFields = (String)r.get("BODY_FIELDS");
         JSONObject input = new JSONObject(bodyFields.substring(bodyFields.indexOf("{"), bodyFields.lastIndexOf("}") + 1)).getJSONObject("request");
         response.put("SUBJECT", input.optString("subject", null));
         response.put("MESSAGE", input.optString("description", null));
         JSONObject template = input.optJSONObject("template");
         response.put("REQUEST_TEMPLATE", template != null ? template.optString("name") : "Default Request");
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
            String bodyFields = (String)r.get("BODY_FIELDS");
            this.dataCenter = IncidentManagementUtil.getSDPODDataCenter((String)r.get("SERVER_NAME"));
            String apiURL = (String)r.get("API_URL");
            this.portal = apiURL.split("/")[2];
            JSONArray authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONArray("authBody");

            for (int i = 0; i < authToken.length(); i++) {
               JSONObject temp = authToken.optJSONObject(i);
               String var8 = temp.optString("KEY");
               switch (var8) {
                  case "client_id":
                     this.clientID = IncidentManagementUtil.unescapeHTML(temp.optString("VALUE", null));
                     break;
                  case "client_secret":
                     this.clientSecretID = temp.optString("VALUE", null);
                     break;
                  case "redirect_uri":
                     this.redirectURI = temp.optString("VALUE", null);
               }
            }

            this.refreshToken = (String)r.get("PASSWORD");
            JSONObject input = new JSONObject(bodyFields.substring(bodyFields.indexOf("{"), bodyFields.lastIndexOf("}") + 1)).getJSONObject("request");
            this.subject = (String)input.remove("subject");
            this.message = (String)input.remove("description");
            JSONObject template = (JSONObject)input.remove("template");
            this.template = template != null ? (String)template.remove("name") : null;
            input.remove("status");
            if (input.length() > 0) {
               this.additionalFields = input;
            }

            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.setConfigDetails method : ", (Throwable)var10);
      }
   }

   private void setPreviousConfigDetails() throws Exception {
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         String previousDataCenter = IncidentManagementUtil.getSDPODDataCenter((String)r.get("SERVER_NAME"));
         JSONArray authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONArray("authBody");

         for (int i = 0; i < authToken.length(); i++) {
            JSONObject temp = authToken.optJSONObject(i);
            String var7 = temp.optString("KEY");
            switch (var7) {
               case "client_id":
                  this.previousClientID = IncidentManagementUtil.unescapeHTML(temp.optString("VALUE", null));
                  break;
               case "client_secret":
                  this.previousClientSecretID = temp.optString("VALUE", null);
                  break;
               case "redirect_uri":
                  this.previousRedirectURI = temp.optString("VALUE", null);
            }
         }

         String bodyFields = (String)r.get("BODY_FIELDS");
         JSONObject input = new JSONObject(bodyFields.substring(bodyFields.indexOf("{"), bodyFields.lastIndexOf("}") + 1)).getJSONObject("request");
         input.remove("subject");
         input.remove("description");
         input.remove("template");
         input.remove("status");
         if (input.length() > 0) {
            this.additionalFields = input;
         }

         if (previousDataCenter.equals(this.dataCenter)
            && this.previousRedirectURI.equals(this.redirectURI)
            && this.previousClientID.equals(this.clientID)
            && this.previousClientSecretID.equals(this.clientSecretID)) {
            this.refreshToken = (String)r.get("PASSWORD");
            this.isRefreshTokenChanged = false;
         } else {
            IncidentManagementUtil.removeFromCache("SDPOD_ACCESS_TOKEN");
         }
      }
   }

   private void setAuthenticationDetails() {
      this.generateToken = (String)IncidentManagementUtil.getFromCache("SDPOD_GENERATE_TOKEN");
   }

   private JSONObject testConnection(JSONObject request, ADSResourceBundle rb) throws Exception {
      if (request != null) {
         this.extractFields(request);
         this.setPreviousConfigDetails();
      }

      this.setTestMessage(rb);
      this.isMessageNeedsToBeResolved = Boolean.TRUE;
      IncidentTicketResponse response = this.createTicket(0, false);
      if (response.getStatus()) {
         String ticketID = response.getTicketID();
         if (ticketID.length() > 0 && !this.deleteTicket(ticketID)) {
            LOGGER.log(Level.SEVERE, "SDP Cloud Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"SDP Cloud", response.getStatus(), response.getResponse(), response.getError()}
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
      if (incidentManagementTicketDetailsAdapter != null) {
         this.isAccessTokenNeededToBeInCache = incidentManagementTicketDetailsAdapter.getIsAccessTokenNeededToBeInCache();
      }

      this.isRetryOpted = numRetries > 0;
      return this.createTicket(numRetries, processResponse);
   }

   private IncidentTicketResponse createTicket(int numRetries, boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverURL = new URL(
            IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
            IncidentManagementUtil.getSDPODURL(this.dataCenter),
            "/app/$PORTAL/api/v3/requests".replace("$PORTAL", this.portal)
         );
         HttpPost method = new HttpPost(serverURL.toString());
         method.setHeader("Accept", "application/vnd.manageengine.sdp.v3+json");
         method.setEntity(this.getBodyEntity());
         IncidentManagementUtil.setMethodParams(method, "application/x-www-form-urlencoded; charset=utf-8", this.getAuthentication());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "SDP Cloud");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               JSONObject responseObj = new JSONObject(data).optJSONObject("request");
               String ticketID = responseObj == null ? "" : responseObj.optString("id");
               String resourceURL = "https://$DOMAIN/app/$PORTAL/ui/requests/$ID/details"
                  .replace("$DOMAIN", IncidentManagementUtil.getSDPODURL(this.dataCenter))
                  .replace("$PORTAL", this.portal)
                  .replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "SDP Cloud Ticket creation failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            String contentType = response.getContentType();
            responseJson = this.processErrorResponse(data, response.getStatusCode(), contentType);
            String errorMessage = new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null);
            boolean isAccessTokenExpired = IncidentManagementUtil.checkAccessTokenExpired(
               response.getStatusCode(), errorMessage, IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage()
            );
            if (this.isRetryOpted) {
               if (contentType != null && contentType.contains("application/json")) {
                  JSONObject responseJSON = new JSONObject(data);
                  int ticketStatusCode = responseJSON.optJSONObject("response_status").optInt("status_code");
                  response.setStatus(ticketStatusCode == 2000);
                  if ((
                        ticketStatusCode == 4015
                           || ticketStatusCode == 4000
                              && responseJSON.optJSONObject("response_status").optJSONArray("messages").optJSONObject(0).optLong("status_code") == 4001L
                     )
                     && numRetries > 0) {
                     return this.retryCreateTicket(numRetries, 310000L);
                  }
               } else {
                  if (isAccessTokenExpired && numRetries > 0) {
                     return this.retryCreateTicket(numRetries, 0L);
                  }

                  response.setError(errorMessage);
               }
            } else {
               if (this.failed_count == 0 && isAccessTokenExpired) {
                  if (this.incidentManagementTicketDetailsAdapter != null) {
                     this.incidentManagementTicketDetailsAdapter.setAuthentication(null);
                  }

                  IncidentManagementUtil.removeFromCache("SDPOD_ACCESS_TOKEN");
                  this.failed_count++;
                  return this.createTicket(0, processResponse);
               }

               this.failed_count = 0;
               response.setError(errorMessage);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while SDP Cloud Ticket Creation: ", (Throwable)var13);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_CREATION_FAILED.getMessage(), null
         );
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   private IncidentTicketResponse retryCreateTicket(int retryCount, long retryAfterDuration) {
      IncidentManagementUtil.waitForRetry(retryCount, retryAfterDuration, 0.01, "SDP Cloud");
      return this.createTicket(retryCount - 1, false);
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      boolean status = true;

      try {
         URL serverUrl = new URL(
            IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
            IncidentManagementUtil.getSDPODURL(this.dataCenter),
            "/app/$PORTAL/api/v3/requests/$ID".replace("$PORTAL", this.portal).replace("$ID", ticketID)
         );
         HttpDelete method = new HttpDelete(serverUrl.toString());
         method.setHeader("Accept", "application/vnd.manageengine.sdp.v3+json");
         IncidentManagementUtil.setMethodParams(method, null, this.accessToken);
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "SDP Cloud");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "SDP Cloud Ticket deletion failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.deleteTicket method : ", (Throwable)var7);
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
         params.add(new BasicNameValuePair("input_data", this.getBodyContent(this.ticket_subject, this.ticket_message).toString()));
         return new UrlEncodedFormEntity(params, "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() throws Exception {
      try {
         String authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
         authentication = authentication == null
            ? (!this.isRetryOpted && !this.isAccessTokenNeededToBeInCache ? null : this.getAccessTokenFromCache())
            : authentication;
         if (authentication == null) {
            JSONObject accessTokenResponse;
            if (this.refreshToken != null) {
               accessTokenResponse = AuthenticationUtil.getOAuthV2(
                  IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
                  IncidentManagementUtil.getSDPODAuthenticationURL(this.dataCenter),
                  "/oauth/v2/token",
                  new JSONObject(this.getAuthToken()).getJSONArray("authBody"),
                  this.refreshToken
               );
            } else {
               accessTokenResponse = AuthenticationUtil.getOAuthV2(
                  IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
                  IncidentManagementUtil.getSDPODAuthenticationURL(this.dataCenter),
                  "/oauth/v2/token",
                  new JSONObject(this.getRefreshToken()).getJSONArray("authBody")
               );
            }

            if (!accessTokenResponse.has("error")) {
               this.accessToken = "Zoho-oauthtoken " + accessTokenResponse.optString("access_token");
               String newRefreshToken = accessTokenResponse.optString("refresh_token");
               this.accessTokenTimeout = accessTokenResponse.optInt("expires_in");
               if (newRefreshToken.length() > 0) {
                  IncidentManagementUtil.saveInCache("SDPOD_REFRESH_TOKEN", newRefreshToken);
               }

               if (this.incidentManagementTicketDetailsAdapter != null) {
                  this.incidentManagementTicketDetailsAdapter.setAuthentication(this.accessToken);
               }

               if (this.isRetryOpted || this.isAccessTokenNeededToBeInCache) {
                  this.updateAccessTokenInCache();
               }
            } else {
               LOGGER.log(Level.SEVERE, "Error while generating SDP access token : {0}", accessTokenResponse);
            }
         } else {
            this.accessToken = authentication;
         }

         return this.accessToken;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while SDP Cloud OAuth Authentication : ", (Throwable)var4);
         throw new Exception(var4);
      }
   }

   private String getAccessTokenFromCache() {
      return (String)IncidentManagementUtil.getFromCache("SDPOD_ACCESS_TOKEN");
   }

   private void updateAccessTokenInCache() {
      IncidentManagementUtil.saveInCache("SDPOD_ACCESS_TOKEN", this.accessToken, this.accessTokenTimeout - 300L);
   }

   private void revokeRefreshToken(String refreshToken) {
      try {
         if (this.refreshToken != null) {
            if (AuthenticationUtil.revokeRefreshToken(
               IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
               IncidentManagementUtil.getSDPODAuthenticationURL(this.dataCenter),
               "/oauth/v2/token/revoke",
               refreshToken
            )) {
               LOGGER.log(Level.FINE, "SDP Cloud Refresh Token revoked successfully");
            } else {
               LOGGER.log(Level.SEVERE, "SDP Cloud Refresh Token revoke failed");
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while SDP Cloud Revoke Refresh Token : ", (Throwable)var3);
      }
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      this.refreshToken = (String)IncidentManagementUtil.getFromCache("SDPOD_REFRESH_TOKEN");
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      if (testConnectionResponse.getBoolean("STATUS")) {
         IncidentManagementUtil.removeFromCache("SDPOD_GENERATE_TOKEN");
         IncidentManagementUtil.removeFromCache("SDPOD_REFRESH_TOKEN");
      }

      JSONObject response = IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "SERVICE_DESK_CLOUD");
      if (response.has("PASSWORD") && this.isRefreshTokenChanged) {
         this.revokeRefreshToken(response.getString("PASSWORD"));
      }

      return response;
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("SERVICE_DESK_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", IncidentManagementUtil.getSDPODURL(this.dataCenter));
      rowMap.put("PROTOCOL", IncidentManagementUtil.getSDPODProtocol(this.dataCenter));
      rowMap.put("AUTH_TOKENS", this.getAuthToken());
      rowMap.put("API_URL", "/app/$PORTAL/api/v3/requests".replace("$PORTAL", this.portal));
      rowMap.put("PASSWORD", this.refreshToken);
      rowMap.put("AUTHENTICATION", "ZOAuthV2");
      rowMap.put("CONTENT_TYPE", "application/x-www-form-urlencoded; charset=utf-8");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getAuthToken() {
      JSONObject authToken = new JSONObject();

      try {
         authToken.put(
            "authURL",
            new URL(
                  IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
                  IncidentManagementUtil.getSDPODAuthenticationURL(this.dataCenter),
                  "/oauth/v2/token"
               )
               .toString()
         );
         authToken.put(
            "authBody",
            AuthenticationUtil.getOAuthV2AccessTokenAuthBody("$PASSWORD", "SDPOnDemand.requests.ALL", this.clientID, this.clientSecretID, this.redirectURI)
         );
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.getAuthToken Method : ", (Throwable)var3);
      }

      return authToken.toString();
   }

   private String getRefreshToken() {
      JSONObject authToken = new JSONObject();

      try {
         authToken.put(
            "authURL",
            new URL(
                  IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
                  IncidentManagementUtil.getSDPODAuthenticationURL(this.dataCenter),
                  "/oauth/v2/token"
               )
               .toString()
         );
         authToken.put("authBody", AuthenticationUtil.getOAuthV2RefreshTokenAuthBody(this.generateToken, this.clientID, this.clientSecretID, this.redirectURI));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.getRefreshToken Method : ", (Throwable)var3);
      }

      return authToken.toString();
   }

   private String getBodyContent() {
      String content = "input_data=";

      try {
         content = content + this.getBodyContent(this.subject, this.message);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.getBodyContent Method : ", (Throwable)var3);
      }

      return content;
   }

   private JSONObject getBodyContent(String subject, String message) {
      JSONObject inputData = new JSONObject();
      JSONObject requestData = new JSONObject();
      JSONObject status = new JSONObject();
      status.put("name", "Open");
      requestData.put("subject", subject);
      requestData.put("status", status);
      if (this.additionalFields != null) {
         JSONUtil.mergeJSONObject(requestData, this.additionalFields);
      }

      requestData.put("description", message);
      if (this.template != null && !this.template.isEmpty()) {
         requestData.put("template", new JSONObject().put("name", this.template));
      }

      inputData.put("request", requestData);
      return inputData;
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

   public boolean testAuthentication(JSONObject request) throws Exception {
      this.dataCenter = request.optString("SERVER_NAME", null);
      this.clientID = request.optString("CLIENT_ID", null);
      this.clientSecretID = request.optString("CLIENT_SECRET_ID", null);
      this.redirectURI = request.optString("REDIRECT_URI", null);
      this.setAuthenticationDetails();
      if (this.generateToken != null) {
         this.getAuthentication();
         return this.accessToken != null;
      } else {
         return false;
      }
   }

   @Override
   public JSONObject getTicket(JSONObject requestBody, DataObject dataObject) {
      String ticketID = requestBody.getString("TICKET_ID");
      this.userId = requestBody.getLong("user_id");
      this.setConfigDetails(dataObject);
      this.isAccessTokenNeededToBeInCache = true;
      return this.getTicket(ticketID);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson;
      try {
         URL serverUrl = new URL(
            IncidentManagementUtil.getSDPODProtocol(this.dataCenter),
            IncidentManagementUtil.getSDPODURL(this.dataCenter),
            "/app/$PORTAL/api/v3/requests/$ID".replace("$PORTAL", this.portal).replace("$ID", ticketID)
         );
         HttpGet method = new HttpGet(serverUrl.toString());
         method.setHeader("Accept", "application/vnd.manageengine.sdp.v3+json");
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "SDP Cloud");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "SDP Cloud Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "SDP CLOUD Ticket Details Fetch failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            JSONObject errorResponse = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            String errorMessage = new JSONObject(new JSONObject(errorResponse.getString("integration_data")).getString("error")).optString("display_key", null);
            if (this.failed_count == 0
               && IncidentManagementUtil.checkAccessTokenExpired(
                  response.getStatusCode(), errorMessage, IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage()
               )) {
               this.failed_count++;
               IncidentManagementUtil.removeFromCache("SDPOD_ACCESS_TOKEN");
               responseJson = this.getTicket(ticketID);
            } else {
               this.failed_count = 0;
               responseJson = errorResponse;
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusManager.getTicket : ", (Throwable)var9);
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
         JSONObject temp = ticketData.optJSONObject("deleted_time");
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

         String requestId = ticketData.optString("display_id");
         ticketField = new JSONObject()
            .put("key", "request_id")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_REQUEST_ID.getMessage())
            .put("value", requestId);
         ticketDetailsBody.add(ticketField);
         String createdTime = ticketData.getJSONObject("created_time").optString("display_value");
         ticketField = new JSONObject()
            .put("key", "created_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
            .put("value", createdTime);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("last_updated_time");
         String lastUpdatedTime = temp == null ? null : temp.optString("display_value");
         ticketField = new JSONObject()
            .put("key", "last_updated_time")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_UPDATED_TIME.getMessage())
            .put("value", lastUpdatedTime);
         ticketDetailsBody.add(ticketField);
         String subject = ticketData.optString("subject");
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
         temp = ticketData.optJSONObject("impact");
         String impactName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "impact")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_IMPACT.getMessage())
            .put("value", impactName);
         ticketDetailsBody.add(ticketField);
         temp = ticketData.optJSONObject("urgency");
         String urgencyName = temp == null ? null : temp.optString("name");
         ticketField = new JSONObject()
            .put("key", "urgency")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_URGENCY.getMessage())
            .put("value", urgencyName);
         ticketDetailsBody.add(ticketField);
         String description = ticketData.optString("description").replaceAll("\\<.*?\\>", "");
         description = StringEscapeUtils.unescapeHtml4(description);
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "https://$DOMAIN/app/$PORTAL/ui/requests/$ID/details"
            .replace("$DOMAIN", IncidentManagementUtil.getSDPODURL(this.dataCenter))
            .replace("$PORTAL", this.portal)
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
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing SDP Cloud Ticket response : ", (Throwable)var26);
         throw new Exception(var26);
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
                  String requestTemplate = "Default Request";
                  if (this.template != null && !this.template.isEmpty()) {
                     requestTemplate = this.template;
                  }

                  message = ServiceDeskPlusUtil.getSDPMandatoryErrorMessage(
                     messageObj, requestTemplate, "ads.incident.ticket.service_desk_cloud", this.isMessageNeedsToBeResolved
                  );
               } else if (messageObj.getInt("status_code") == 4001) {
                  message = ServiceDeskPlusUtil.getRequestTemplateErrorMessage(messageObj, this.isMessageNeedsToBeResolved);
               } else {
                  message = messageObj.optString("message");
               }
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
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ServiceDeskPlusCloudManager.processErrorResponse method : ", (Throwable)var10);
         throw new Exception(var10);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public String getProperMessage(String message) {
      switch (message) {
         case "UNAUTHORISED":
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_CLOUD_UNAUTHORISED_MESSAGE.getMessage();
            break;
         case "INVALID_TICKET":
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.SDP_CLOUD_INVALID_TICKET_MESSAGE.getMessage();
            break;
         case "Invalid URL accessed":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_INVALID_MESSAGE.getMessage();
            break;
         case "HTTP Status 401 – Unauthorized":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }
}
