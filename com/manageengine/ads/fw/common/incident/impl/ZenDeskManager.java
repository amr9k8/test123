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
import org.apache.commons.lang3.StringEscapeUtils;
import org.apache.http.Header;
import org.apache.http.client.methods.HttpDelete;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.json.JSONArray;
import org.json.JSONObject;

public class ZenDeskManager implements IncidentManagementInterface, IncidentManagementConstants, AuthenticationConstants {
   private static final Logger LOGGER = Logger.getLogger(ZenDeskManager.class.getName());
   private String host = null;
   private String emailId = null;
   private String apikey = null;
   private String userName = null;
   private String password = null;
   private String clientId = null;
   private String clientSecretId = null;
   private String generateToken = null;
   private String accessToken = null;
   private String message = null;
   private String subject = null;
   private final String protocol = "HTTPS";
   private boolean isBasicAuth = false;
   private String authenticationType = null;
   private static final String TOOL_NAME = "Zendesk";
   private String ticket_subject = "";
   private String ticket_message = "";
   private Long config_id;
   private Long tool_id;
   IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private boolean isRetryOpted = false;
   private boolean isAccessTokenNeededToBeInCache = false;
   private Boolean isValuesSet = false;
   private Long userId = null;
   private Locale locale = null;
   private TimeZone timeZone = null;
   private String redirectURI = null;
   private static String dateFormat = "yyyy-MM-dd'T'HH:mm:ss'Z'";
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
   }

   private void extractFields(JSONObject request) {
      if (request != null) {
         this.host = request.optString("SERVER_NAME", null);
         if (request.getBoolean("IS_BASIC_AUTH")) {
            this.isBasicAuth = true;
            this.emailId = request.optString("EMAILID", null);
            this.apikey = request.optString("APIKEY", null);
         } else {
            this.isBasicAuth = false;
            this.authenticationType = "OAuthV2";
            this.clientId = request.optString("CLIENT_ID", null);
            this.clientSecretId = request.optString("CLIENT_SECRET_ID", null);
            this.redirectURI = request.optString("REDIRECT_URI", null);
         }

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
         JSONObject body = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("ticket");
         String serverName = (String)r.get("SERVER_NAME");
         response.put("SERVER_NAME", serverName.substring(0, serverName.indexOf(".zendesk.com")));
         String auth = (String)r.get("AUTHENTICATION");
         if (auth.equalsIgnoreCase("Basic")) {
            String emailId = (String)r.get("USERNAME");
            response.put("EMAILID", emailId.substring(0, emailId.indexOf("/token")));
            response.put("IS_BASIC_AUTH", true);
         } else {
            response.put("IS_BASIC_AUTH", false);
         }

         response.put("SUBJECT", body.optString("subject", null));
         response.put("MESSAGE", body.getJSONObject("comment").optString("body", null));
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
            JSONObject body = new JSONObject((String)r.get("BODY_FIELDS")).getJSONObject("ticket");
            this.host = serverName.substring(0, serverName.indexOf(".zendesk.com"));
            this.authenticationType = (String)r.get("AUTHENTICATION");
            if (this.authenticationType.equalsIgnoreCase("Basic")) {
               this.isBasicAuth = true;
               String emailId = (String)r.get("USERNAME");
               this.emailId = emailId.substring(0, emailId.indexOf("/token"));
               this.apikey = (String)r.get("PASSWORD");
            } else {
               this.isBasicAuth = false;
               if (this.authenticationType.equalsIgnoreCase("OAuth")) {
                  JSONObject authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONObject("authBody");
                  this.userName = (String)r.get("USERNAME");
                  this.password = (String)r.get("PASSWORD");
                  this.clientId = StringEscapeUtils.unescapeHtml4(authToken.optString("client_id", null));
                  this.clientSecretId = authToken.optString("client_secret", null);
               } else {
                  JSONArray authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONArray("authBody");

                  for (int i = 0; i < authToken.length(); i++) {
                     JSONObject temp = authToken.optJSONObject(i);
                     String var8 = temp.optString("KEY");
                     switch (var8) {
                        case "client_id":
                           this.clientId = IncidentManagementUtil.unescapeHTML(temp.optString("VALUE", null));
                           break;
                        case "client_secret":
                           this.clientSecretId = temp.optString("VALUE", null);
                           break;
                        case "redirect_uri":
                           this.redirectURI = temp.optString("VALUE", null);
                     }
                  }

                  this.accessToken = (String)r.get("PASSWORD");
               }
            }

            this.subject = body.optString("subject", null);
            this.message = body.getJSONObject("comment").optString("body", null);
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ZenDeskManager.setConfigDetails method : ", (Throwable)var10);
      }
   }

   private JSONObject testConnection(JSONObject request, ADSResourceBundle rb) throws Exception {
      if (request != null) {
         this.extractFields(request);
      }

      this.setTestMessage(rb);
      this.isMessageNeedsToBeResolved = Boolean.TRUE;
      IncidentTicketResponse response = this.createTicket(0, false);
      if (response.getStatus()) {
         String ticketID = response.getTicketID();
         if (ticketID.length() > 0 && !this.deleteTicket(ticketID)) {
            LOGGER.log(Level.SEVERE, "Zendesk Test Ticket Deletion Failed");
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"Zendesk", response.getStatus(), response.getResponse(), response.getError()}
         );
      }

      return new JSONObject().put("STATUS", response.getStatus()).put("MESSAGE", response.getError());
   }

   public void setTicketMessage(JSONObject macrosMap) {
      this.ticket_subject = IncidentManagementUtil.replaceMacros(this.subject, macrosMap, "–");
      this.ticket_message = IncidentManagementUtil.replaceMacros(this.message, macrosMap, "–");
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

      this.isRetryOpted = numRetries > 0 || this.isRetryOpted;
      return this.createTicket(numRetries, processResponse);
   }

   private IncidentTicketResponse createTicket(int numRetries, boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();

      JSONObject responseJson;
      try {
         URL serverURL = new URL("HTTPS", this.host + ".zendesk.com", "/api/v2/tickets.json");
         HttpPost method = new HttpPost(serverURL.toString());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         method.setEntity(this.getBodyEntity());
         response = IncidentManagementUtil.sendRequest(method, numRetries, "Zendesk");
         String data = response.getResponse();
         if (response.getStatus()) {
            if (processResponse) {
               responseJson = this.processResponse(data, false);
            } else {
               responseJson = new JSONObject();
               JSONObject responseObj = new JSONObject(data).optJSONObject("ticket");
               String ticketID = responseObj == null ? "" : responseObj.optString("id");
               String resourceURL = "https://$DOMAIN/agent/tickets/$ID".replace("$DOMAIN", this.host + ".zendesk.com").replace("$ID", ticketID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(ticketID);
            }
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Zendesk Ticket creation failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while Zendesk Ticket Creation: ", (Throwable)var12);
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
         URL serverUrl = new URL("HTTPS", this.host + ".zendesk.com", "/api/v2/tickets/$ID.json".replace("$ID", ticketID));
         HttpDelete method = new HttpDelete(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Zendesk");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "Zendesk Ticket deletion failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred while Zendesk Ticket Deletion : ", (Throwable)var7);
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
         LOGGER.log(Level.SEVERE, "Exception occurred in ZenDeskManager.getBodyEntity Method : ", (Throwable)var2);
         return null;
      }
   }

   private String getAuthentication() {
      String authentication = this.incidentManagementTicketDetailsAdapter != null ? this.incidentManagementTicketDetailsAdapter.getAuthentication() : null;
      if (authentication == null) {
         if (this.isBasicAuth) {
            try {
               authentication = AuthenticationUtil.getBasicAuthUsingToken(this.emailId, this.apikey);
            } catch (Exception var3) {
               LOGGER.log(Level.SEVERE, "Exception occurred while Zendesk Basic Authentication : ", (Throwable)var3);
               return null;
            }
         } else {
            try {
               if (!"OAuth".equalsIgnoreCase(this.authenticationType)) {
                  if (this.accessToken == null) {
                     JSONObject accessTokenResponse = AuthenticationUtil.getOAuthV2(
                        "HTTPS",
                        this.host + ".zendesk.com",
                        "/oauth/tokens",
                        AuthenticationUtil.getOAuthV2RefreshTokenAuthBody(this.generateToken, this.clientId, this.clientSecretId, this.redirectURI)
                     );
                     this.accessToken = accessTokenResponse.optString("access_token", null);
                     this.updateAccessTokenInCache(this.accessToken);
                  }

                  authentication = "Bearer " + this.accessToken;
               } else {
                  authentication = !this.isRetryOpted && !this.isAccessTokenNeededToBeInCache ? null : this.getAccessTokenFromCache();
                  if (authentication == null) {
                     authentication = AuthenticationUtil.getOAuth(
                        "HTTPS", this.host + ".zendesk.com", "/oauth/tokens", new JSONObject(this.getAuthToken()).getJSONObject("authBody")
                     );
                     if (this.isRetryOpted || this.isAccessTokenNeededToBeInCache) {
                        this.updateAccessTokenInCache(authentication);
                     }
                  }
               }
            } catch (Exception var4) {
               LOGGER.log(Level.SEVERE, "Exception occurred while ZENDESK OAuth Authentication : ", (Throwable)var4);
            }
         }

         if (this.incidentManagementTicketDetailsAdapter != null) {
            this.incidentManagementTicketDetailsAdapter.setAuthentication(authentication);
         }
      }

      return authentication;
   }

   private String getAccessTokenFromCache() {
      return (String)IncidentManagementUtil.getFromCache("ZENDESK_CLOUD_ACCESS_TOKEN");
   }

   private void updateAccessTokenInCache(String accessToken) {
      IncidentManagementUtil.saveInCache("ZENDESK_CLOUD_ACCESS_TOKEN", accessToken);
   }

   private void revokeAccessToken(String oldAccessToken) {
      try {
         URL serverUrl = new URL("HTTPS", this.host + ".zendesk.com", "/api/v2/oauth/tokens/current.json");
         HttpDelete method = new HttpDelete(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", "Bearer " + oldAccessToken);
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Zendesk");
         if (!response.getStatus()) {
            LOGGER.log(
               Level.SEVERE,
               "Zendesk Access Token Revoke Failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while revoking zendesk access token : ", (Throwable)var5);
      }
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      this.accessToken = this.getAccessTokenFromCache();
      JSONObject testConnectionResponse = this.testConnection(request, rb);
      if (testConnectionResponse.getBoolean("STATUS")) {
         IncidentManagementUtil.removeFromCache("ZENDESK_CLOUD_ACCESS_TOKEN");
         IncidentManagementUtil.removeFromCache("ZENDESK_GENERATE_TOKEN");
      }

      JSONObject response = IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "ZEN_DESK_CLOUD");
      if (response.has("PASSWORD") && "OAuthV2".equals(response.optString("AUTHENTICATION", ""))) {
         this.revokeAccessToken(response.getString("PASSWORD"));
      }

      return response;
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("ZEN_DESK_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.host + ".zendesk.com");
      rowMap.put("PORT", null);
      rowMap.put("PROTOCOL", "HTTPS");
      if (this.isBasicAuth) {
         rowMap.put("USERNAME", this.emailId + "/token");
         rowMap.put("PASSWORD", this.apikey);
         rowMap.put("AUTHENTICATION", "Basic");
         rowMap.put("AUTH_TOKENS", null);
      } else {
         rowMap.put("USERNAME", null);
         rowMap.put("AUTHENTICATION", "OAuthV2");
         rowMap.put("AUTH_TOKENS", this.getOAuth2Token());
         rowMap.put("PASSWORD", this.accessToken);
      }

      rowMap.put("CONTENT_TYPE", "application/json; charset=utf-8");
      rowMap.put("API_URL", "/api/v2/tickets.json");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getAuthToken() {
      JSONObject authToken = new JSONObject();
      authToken.put("authAPI", "/oauth/tokens");
      authToken.put(
         "authBody", AuthenticationUtil.getOAuthAccessTokenAuthBody("password", "read write", this.userName, this.password, this.clientId, this.clientSecretId)
      );
      return authToken.toString();
   }

   private String getOAuth2Token() {
      JSONObject authToken = new JSONObject();
      authToken.put("authAPI", "/oauth/tokens");
      authToken.put(
         "authBody", AuthenticationUtil.getOAuthV2AccessTokenAuthBody("$PASSWORD", "read tickets:write", this.clientId, this.clientSecretId, this.redirectURI)
      );
      return authToken.toString();
   }

   private String getBodyContent() {
      return this.getBodyContent(this.subject, this.message);
   }

   private String getBodyContent(String subject, String message) {
      JSONObject body = new JSONObject();
      JSONObject ticket = new JSONObject();
      JSONObject inner = new JSONObject();
      ticket.put("subject", subject);
      inner.put("body", message);
      ticket.put("comment", inner);
      body.put("ticket", ticket);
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

   private void setAuthenticationDetails() {
      this.generateToken = (String)IncidentManagementUtil.getFromCache("ZENDESK_GENERATE_TOKEN");
   }

   public boolean testAuthentication(JSONObject request) throws Exception {
      this.authenticationType = "OAuthV2";
      this.host = request.optString("SERVER_NAME", null);
      this.clientId = request.optString("CLIENT_ID", null);
      this.clientSecretId = request.optString("CLIENT_SECRET_ID", null);
      this.redirectURI = request.optString("REDIRECT_URI", null);
      this.isBasicAuth = false;
      this.setAuthenticationDetails();
      if (this.generateToken != null) {
         IncidentManagementUtil.removeFromCache("ZENDESK_CLOUD_ACCESS_TOKEN");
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
      this.timeZone = (TimeZone)requestBody.get("timezone");
      this.locale = (Locale)requestBody.get("locale");
      this.setConfigDetails(dataObject);
      this.isAccessTokenNeededToBeInCache = !this.isBasicAuth;
      return this.getTicket(ticketID);
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson;
      try {
         URL serverUrl = new URL("HTTPS", this.host + ".zendesk.com", "/api/v2/tickets/$ID.json".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Zendesk");
         String data = response.getResponse();
         if (response.getStatus()) {
            LOGGER.log(Level.FINE, "Zendesk Ticket Details Fetched Successfully");
            responseJson = this.processResponse(data, true);
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Zendesk Ticket Details Fetch failed . StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ZenDeskManager.getTicket : ", (Throwable)var7);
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
         String assigneeName = null;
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
         String subject = ticketData.optString("subject");
         ticketField = new JSONObject()
            .put("key", "subject")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
            .put("value", subject);
         ticketDetailsBody.add(ticketField);
         String statusName = ticketData.optString("status");
         ticketField = new JSONObject()
            .put("key", "status")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
            .put("value", statusName);
         ticketDetailsBody.add(ticketField);
         String priorityName = ticketData.optString("priority");
         ticketField = new JSONObject()
            .put("key", "priority")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_PRIORITY.getMessage())
            .put("value", priorityName);
         ticketDetailsBody.add(ticketField);
         String assigneeID = ticketData.optString("assignee_id");
         if (assigneeID.length() > 0) {
            assigneeName = this.getAssigneeNameByID(assigneeID);
         }

         ticketField = new JSONObject()
            .put("key", "assignee")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ASSIGNEE.getMessage())
            .put("value", assigneeName);
         ticketDetailsBody.add(ticketField);
         String dueAt = ticketData.optString("due_at");
         ticketField = new JSONObject()
            .put("key", "due_at")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DUEAT.getMessage())
            .put("value", IncidentManagementUtil.getLocalTime(dueAt, dateFormat, this.userId, this.timeZone, userDateFormat))
            .put("utc_time", dueAt);
         ticketDetailsBody.add(ticketField);
         String description = ticketData.optString("description");
         ticketField = new JSONObject()
            .put("key", "description")
            .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
            .put("value", description);
         ticketDetailsBody.add(ticketField);
         String resourceURL = "https://$DOMAIN/agent/tickets/$ID".replace("$DOMAIN", this.host + ".zendesk.com").replace("$ID", ticketID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(ticketID, resourceURL, this.tool_id, dateFormat);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing Zendesk Ticket response: ", (Throwable)var23);
         throw new Exception(var23);
      }
   }

   public URL getAdditionalDetailsURL(String criteriaID, String criteriaApi) {
      URL serverUrl = null;

      try {
         serverUrl = new URL("HTTPS", this.host + ".zendesk.com", criteriaApi.replace("$ID", criteriaID));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in ZendeskManager.getAdditionalDetailsURL : ", (Throwable)var5);
      }

      return serverUrl;
   }

   public String getAssigneeNameByID(String assigneeID) {
      String assigneeName = null;

      try {
         URL assigneeURL = this.getAdditionalDetailsURL(assigneeID, "/api/v2/users/$ID.json");
         if (assigneeURL != null) {
            HttpGet method = new HttpGet(assigneeURL.toString());
            IncidentManagementUtil.setMethodParams(method, "application/json; charset=utf-8", this.getAuthentication());
            IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "Zendesk");
            String data = response.getResponse();
            if (response.getStatus()) {
               JSONObject responseJson = new JSONObject(data).optJSONObject("user");
               assigneeName = responseJson != null ? responseJson.optString("name") : null;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Zendesk Ticket Assignee name fetch failed .StatusCode : {0},Content-type : {1}",
                  new Object[]{response.getStatusCode(), response.getContentType()}
               );
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting ZENDESK Ticket Assignee name : ", (Throwable)var8);
      }

      return assigneeName;
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONObject error = responseJson.optJSONObject("error");
            if (error != null) {
               message = error.optString("message");
            } else {
               message = responseJson.optString("error");
               message = responseJson.optString("description", message);
               message = responseJson.optString("error_description", message);
            }
         } else if (contentType != null && contentType.contains("text/html")) {
            message = data.substring(data.indexOf("<p>") + 3, data.lastIndexOf("</p>"));
         }

         LOGGER.log(Level.SEVERE, "Ticket Error Message :", message);
         message = this.getProperMessage(message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ZendeskManager.processErrorResponse method : ", (Throwable)var7);
         throw new Exception(var7);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   public String getProperMessage(String message) {
      switch (message) {
         case "Couldn't authenticate you":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
            break;
         case "Not found":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_NOT_FOUND.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }
}
