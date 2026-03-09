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
import com.manageengine.ads.fw.common.util.StringUtil;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.http.Header;
import org.apache.http.NameValuePair;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.message.BasicNameValuePair;
import org.json.JSONArray;
import org.json.JSONObject;

public class AlarmsOneManager implements IncidentManagementInterface, IncidentManagementConstants, AuthenticationConstants {
   private static final Logger LOGGER = Logger.getLogger(AlarmsOneManager.class.getName());
   private String webhooksURL = null;
   private final String protocol = IncidentManagementUtil.getAlarmsOneProtocol();
   private String subject = null;
   private String message = null;
   private String entityName = "";
   private static final String TOOL_NAME = "AlarmsOne";
   private static final long RETRY_AFTER_DURATION = 610000L;
   private static final double JITTER_MULTIPLIER = 0.01;
   private static final int SUBJECT_MAX_LENGTH = 1000;
   private static final int MESSAGE_MAX_LENGTH = 3000;
   private String ticket_subject = "";
   private String ticket_message = "";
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
   private boolean isBasicAuth = true;
   private Long config_id;
   private Long tool_id;
   private int failed_count = 0;
   private String authentication = "";
   private IncidentManagementTicketDetailsAdapter incidentManagementTicketDetailsAdapter = null;
   private boolean isRetryOpted = false;
   private boolean isAccessTokenNeededToBeInCache = false;
   private Long userId = null;
   private Locale locale = null;
   private TimeZone timeZone = null;
   private Boolean isValuesSet = false;
   private static final Pattern WEBHOOKS_PATTERN;
   private Boolean isMessageNeedsToBeResolved = Boolean.FALSE;

   private void setTestMessage(ADSResourceBundle rb) {
      this.ticket_subject = IncidentManagementUtil.getTestSubject(rb);
      this.ticket_message = IncidentManagementUtil.getTestMessage(rb);
      this.entityName = IncidentManagementUtil.getProductName(rb);
   }

   private void extractFields(JSONObject request) {
      if (request != null) {
         this.webhooksURL = request.optString("WEBHOOKS_URL").split("https://")[1];
         this.subject = request.optString("SUBJECT", null);
         this.message = request.optString("MESSAGE", null);
         this.isBasicAuth = request.getBoolean("IS_BASIC_AUTH");
         if (!this.isBasicAuth) {
            this.isBasicAuth = false;
            this.clientID = request.optString("CLIENT_ID", null);
            this.clientSecretID = request.optString("CLIENT_SECRET_ID", null);
            this.redirectURI = request.optString("REDIRECT_URI", null);
         }
      }
   }

   @Override
   public JSONObject getConfigDetails() throws Exception {
      JSONObject response = new JSONObject();
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         String serverName = (String)r.get("SERVER_NAME");
         response.put("WEBHOOKS_URL", "https://" + serverName);
         String bodyFields = (String)r.get("BODY_FIELDS");
         response.put("SUBJECT", bodyFields.substring(bodyFields.indexOf("short_message="), bodyFields.indexOf("&message=")).split("short_message=")[1]);
         response.put("MESSAGE", bodyFields.substring(bodyFields.indexOf("&message="), bodyFields.indexOf("&entity_name=")).split("&message=")[1]);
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
            this.webhooksURL = (String)r.get("SERVER_NAME");
            this.authentication = (String)r.get("AUTHENTICATION");
            if (this.authentication.equalsIgnoreCase("ZOAuthV2")) {
               this.isBasicAuth = false;
               JSONArray authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONArray("authBody");

               for (int i = 0; i < authToken.length(); i++) {
                  JSONObject temp = authToken.optJSONObject(i);
                  String authValue = temp.optString("VALUE", null);
                  String var8 = temp.optString("KEY");
                  switch (var8) {
                     case "client_id":
                        this.clientID = IncidentManagementUtil.unescapeHTML(authValue);
                        break;
                     case "client_secret":
                        this.clientSecretID = authValue;
                        break;
                     case "redirect_uri":
                        this.redirectURI = authValue;
                  }
               }

               this.refreshToken = (String)r.get("PASSWORD");
            }

            this.subject = bodyFields.substring(bodyFields.indexOf("short_message="), bodyFields.indexOf("&message=")).split("short_message=")[1];
            this.message = bodyFields.substring(bodyFields.indexOf("&message="), bodyFields.indexOf("&entity_name=")).split("&message=")[1];
            this.entityName = bodyFields.substring(bodyFields.indexOf("entity_name")).split("=")[1];
            r = dobj.getFirstRow("ADSIncidentToolVsConfig");
            this.config_id = (Long)r.get("CONFIG_ID");
            this.tool_id = (Long)r.get("TOOL_ID");
         }

         this.isValuesSet = true;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.setConfigDetails method : ", (Throwable)var10);
      }
   }

   private void setPreviousConfigDetails() throws Exception {
      DataObject dobj = this.getConfigDO();
      if (dobj != null && !dobj.isEmpty() && dobj.containsTable("ADSIncidentToolConfiguration")) {
         Row r = dobj.getFirstRow("ADSIncidentToolConfiguration");
         String auth = (String)r.get("AUTHENTICATION");
         if (auth.equalsIgnoreCase("ZOAuthV2")) {
            JSONArray authToken = new JSONObject((String)r.get("AUTH_TOKENS")).getJSONArray("authBody");

            for (int i = 0; i < authToken.length(); i++) {
               JSONObject temp = authToken.optJSONObject(i);
               String authValue = temp.optString("VALUE", null);
               String var8 = temp.optString("KEY");
               switch (var8) {
                  case "client_id":
                     this.previousClientID = IncidentManagementUtil.unescapeHTML(authValue);
                     break;
                  case "client_secret":
                     this.previousClientSecretID = authValue;
                     break;
                  case "redirect_uri":
                     this.previousRedirectURI = authValue;
               }
            }

            if (this.previousRedirectURI.equals(this.redirectURI)
               && this.previousClientID.equals(this.clientID)
               && this.previousClientSecretID.equals(this.clientSecretID)) {
               this.refreshToken = (String)r.get("PASSWORD");
               this.isRefreshTokenChanged = false;
            } else {
               IncidentManagementUtil.removeFromCache("ALARMSONE_ACCESS_TOKEN");
            }
         }
      }
   }

   private void setAuthenticationDetails() {
      this.generateToken = (String)IncidentManagementUtil.getFromCache("ALARMSONE_GENERATE_TOKEN");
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
         if (!this.isBasicAuth) {
            String alarm_id = response.getTicketID();
            if (alarm_id.length() > 0 && !this.deleteTicket(alarm_id)) {
               LOGGER.log(Level.SEVERE, "AlarmsOne Test Alarm Deletion Failed");
            }
         }
      } else {
         LOGGER.log(
            Level.SEVERE,
            "TestConnection Response for {0}. Status: {1}. Response: {2}. Error message: {3}",
            new Object[]{"AlarmsOne", response.getStatus(), response.getResponse(), response.getError()}
         );
      }

      return new JSONObject().put("STATUS", response.getStatus()).put("MESSAGE", response.getError());
   }

   public void setTicketMessage(JSONObject macroMap) {
      this.ticket_subject = StringUtil.truncate(IncidentManagementUtil.replaceMacros(this.subject, macroMap), 1000);
      this.ticket_message = StringUtil.truncate(IncidentManagementUtil.replaceMacros(this.message, macroMap), 3000);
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
      this.isRetryOpted = numRetries > 0;
      return this.createTicket(numRetries, processResponse);
   }

   private IncidentTicketResponse createTicket(int numRetries, boolean processResponse) {
      IncidentTicketResponse response = new IncidentTicketResponse();
      JSONObject responseJson = null;

      try {
         Matcher matcher = WEBHOOKS_PATTERN.matcher(this.webhooksURL);
         if (matcher.matches()) {
            URL serverURL = new URL(this.protocol + "://" + this.webhooksURL);
            HttpPost method = new HttpPost(serverURL.toString());
            method.setEntity(this.getBodyEntity());
            IncidentManagementUtil.setMethodParams(method, "application/x-www-form-urlencoded; charset=utf-8", null);
            response = IncidentManagementUtil.sendRequest(method, numRetries, "AlarmsOne");
            String data = response.getResponse();
            JSONObject alarmCreationResponse = new JSONObject(data);
            if (response.getStatus() && alarmCreationResponse.length() > 0) {
               responseJson = new JSONObject();
               JSONArray alarmsoneArr = alarmCreationResponse.optJSONArray("alarmid");
               String alarmID = alarmsoneArr != null ? alarmsoneArr.optString(0) : "";
               String resourceURL = "https://alarmsone.manageengine.com/alarmsone#/alarms/$ID".replace("$ID", alarmID);
               JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(alarmID, resourceURL, this.tool_id);
               responseJson.put("integration_data", ticketInfoDetails.toString());
               responseJson.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
               response.setTicketID(alarmID);
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "AlarmsOne Ticket creation failed. StatusCode : {0} , Content-Type : {1}",
                  new Object[]{response.getStatusCode(), response.getContentType()}
               );
               responseJson = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
               response.setError(new JSONObject(new JSONObject(responseJson.getString("integration_data")).getString("error")).optString("display_key", null));
               if (this.isRetryOpted && numRetries > 0 && !response.getContentType().contains("application/json")) {
                  return this.retryCreateTicket(numRetries);
               }
            }
         } else {
            response.setError(IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.ALAMRSONE_INVALID_WEBHOOKS.getMessage());
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred while AlarmsOne Ticket Creation: ", (Throwable)var14);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_CREATION_FAILED.getMessage(), null
         );
      }

      response.setResponseJSON(responseJson);
      return response;
   }

   private IncidentTicketResponse retryCreateTicket(int retryCount) {
      IncidentManagementUtil.waitForRetry(retryCount, 610000L, 0.01, "AlarmsOne");
      return this.createTicket(retryCount - 1, false);
   }

   @Override
   public boolean deleteTicket(String ticketID) {
      boolean status = true;

      try {
         URL serverUrl = new URL(this.protocol, "alarmsone.manageengine.com", "/rest/json/deleteAlarms?alarmid=$ID".replace("$ID", ticketID));
         HttpPost method = new HttpPost(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "AlarmsOne");
         String data = response.getResponse();
         if (!response.getStatus()) {
            status = false;
            LOGGER.log(
               Level.SEVERE,
               "AlarmsOne alarm deletion failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
         }
      } catch (Exception var7) {
         status = false;
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.deleteTicket method : ", (Throwable)var7);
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
         params.add(new BasicNameValuePair("short_message", this.ticket_subject));
         params.add(new BasicNameValuePair("message", this.ticket_message));
         params.add(new BasicNameValuePair("entity_name", this.entityName));
         return new UrlEncodedFormEntity(params, "UTF-8");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.getBodyEntity Method : ", (Throwable)var2);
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
                  this.protocol, "accounts.zoho.com", "/oauth/v2/token", new JSONObject(this.getAuthToken()).getJSONArray("authBody"), this.refreshToken
               );
            } else {
               accessTokenResponse = AuthenticationUtil.getOAuthV2(
                  this.protocol, "accounts.zoho.com", "/oauth/v2/token", new JSONObject(this.getRefreshToken()).getJSONArray("authBody")
               );
            }

            if (!accessTokenResponse.has("error")) {
               String newRefreshToken = accessTokenResponse.optString("refresh_token");
               this.accessToken = "Zoho-oauthtoken " + accessTokenResponse.optString("access_token");
               if (newRefreshToken.length() > 0) {
                  IncidentManagementUtil.saveInCache("ALARMSONE_REFRESH_TOKEN", newRefreshToken);
               }

               if (this.incidentManagementTicketDetailsAdapter != null) {
                  this.incidentManagementTicketDetailsAdapter.setAuthentication(this.accessToken);
               }

               if (this.isRetryOpted || this.isAccessTokenNeededToBeInCache) {
                  this.updateAccessTokenInCache();
               }
            } else {
               LOGGER.log(Level.SEVERE, "Error while generating Alarmsone access token : {0}", accessTokenResponse);
            }
         } else {
            this.accessToken = authentication;
         }

         return this.accessToken;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while AlarmsOne OAuth Authentication : ", (Throwable)var4);
         throw new Exception(var4);
      }
   }

   private void revokeRefreshToken(String refreshToken) {
      try {
         if (this.refreshToken != null) {
            if (AuthenticationUtil.revokeRefreshToken(this.protocol, "accounts.zoho.com", "/oauth/v2/token/revoke", refreshToken)) {
               LOGGER.log(Level.FINE, "AlarmsOne Refresh Token revoked successfully");
            } else {
               LOGGER.log(Level.SEVERE, "AlarmsOne Refresh Token revoke failed");
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while AlarmsOne Revoke Refresh Token : ", (Throwable)var3);
      }
   }

   private String getAccessTokenFromCache() {
      return (String)IncidentManagementUtil.getFromCache("ALARMSONE_ACCESS_TOKEN");
   }

   private void updateAccessTokenInCache() {
      IncidentManagementUtil.saveInCache("ALARMSONE_ACCESS_TOKEN", this.accessToken);
   }

   @Override
   public JSONObject saveConfiguration(JSONObject request, ADSResourceBundle rb) throws Exception {
      this.refreshToken = (String)IncidentManagementUtil.getFromCache("ALARMSONE_REFRESH_TOKEN");
      JSONObject response = new JSONObject();
      if (request.getBoolean("IS_BASIC_AUTH") || !request.getBoolean("IS_BASIC_AUTH") && this.refreshToken != null) {
         JSONObject testConnectionResponse = this.testConnection(request, rb);
         if (testConnectionResponse.getBoolean("STATUS")) {
            IncidentManagementUtil.removeFromCache("ALARMSONE_GENERATE_TOKEN");
            IncidentManagementUtil.removeFromCache("ALARMSONE_REFRESH_TOKEN");
         }

         response = IncidentManagementUtil.saveConfigurationInDb(testConnectionResponse, this.getRowMap(), "ALARMS_ONE_CLOUD");
         if (response.has("PASSWORD") && this.isRefreshTokenChanged) {
            this.revokeRefreshToken(response.getString("PASSWORD"));
         }
      }

      return response;
   }

   private DataObject getConfigDO() throws Exception {
      return IncidentManagementUtil.getConfigDO("ALARMS_ONE_CLOUD");
   }

   private Map<String, Object> getRowMap() {
      Map<String, Object> rowMap = new HashMap<>();
      rowMap.put("SERVER_NAME", this.webhooksURL);
      rowMap.put("PORT", null);
      rowMap.put("PROTOCOL", this.protocol);
      rowMap.put("AUTH_TOKENS", null);
      rowMap.put("API_URL", "");
      if (!this.isBasicAuth) {
         rowMap.put("AUTH_TOKENS", this.getAuthToken());
         rowMap.put("PASSWORD", this.refreshToken);
         rowMap.put("AUTHENTICATION", "ZOAuthV2");
      } else {
         rowMap.put("AUTHENTICATION", "Basic");
         rowMap.put("AUTH_TOKENS", null);
         rowMap.put("PASSWORD", null);
      }

      rowMap.put("CONTENT_TYPE", "application/x-www-form-urlencoded; charset=utf-8");
      rowMap.put("BODY_FIELDS", this.getBodyContent());
      return rowMap;
   }

   private String getAuthToken() {
      JSONObject authToken = new JSONObject();

      try {
         authToken.put("authURL", new URL(this.protocol, "accounts.zoho.com", "/oauth/v2/token").toString());
         authToken.put(
            "authBody",
            AuthenticationUtil.getOAuthV2AccessTokenAuthBody(
               "$PASSWORD", "alarmsone.alarm.ALL,alarmsone.applications.READ", this.clientID, this.clientSecretID, this.redirectURI
            )
         );
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.getAuthToken Method : ", (Throwable)var3);
      }

      return authToken.toString();
   }

   private String getRefreshToken() {
      JSONObject authToken = new JSONObject();

      try {
         authToken.put("authURL", new URL(this.protocol, "accounts.zoho.com", "/oauth/v2/token").toString());
         authToken.put("authBody", AuthenticationUtil.getOAuthV2RefreshTokenAuthBody(this.generateToken, this.clientID, this.clientSecretID, this.redirectURI));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.getRefreshToken Method : ", (Throwable)var3);
      }

      return authToken.toString();
   }

   private String getBodyContent() {
      return "short_message=" + this.subject + "&" + "message" + "=" + this.message + "&" + "entity_name" + "=" + this.entityName;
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

   public boolean checkAlarmsOneConfiguredProperly() {
      return this.authentication.equals("ZOAuthV2");
   }

   @Override
   public JSONObject getTicket(JSONObject requestBody, DataObject dataObject) {
      String ticketID = requestBody.getString("TICKET_ID");
      this.userId = requestBody.getLong("user_id");
      this.timeZone = (TimeZone)requestBody.get("timezone");
      this.locale = (Locale)requestBody.get("locale");
      this.setConfigDetails(dataObject);
      this.isAccessTokenNeededToBeInCache = true;
      JSONObject responseJson;
      if (this.checkAlarmsOneConfiguredProperly()) {
         responseJson = this.getTicket(ticketID);
      } else {
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.ALARMSONE_UPGRADE_MESSAGE.getMessage(),
            "/alerts/alert/ticket?alertProfileID=null"
         );
      }

      return responseJson;
   }

   @Override
   public JSONObject getTicket(String ticketID) {
      JSONObject responseJson = null;

      try {
         boolean result = false;
         URL serverUrl = new URL(this.protocol, "alarmsone.manageengine.com", "/rest/json/alarmDetails?ids=$ID".replace("$ID", ticketID));
         HttpGet method = new HttpGet(serverUrl.toString());
         IncidentManagementUtil.setMethodParams(method, null, this.getAuthentication());
         IncidentTicketResponse response = IncidentManagementUtil.sendRequest(method, 0, "AlarmsOne");
         String data = response.getResponse();
         if (response.getStatus()) {
            JSONObject alarmData = new JSONObject(data);
            JSONArray alarmDetails = alarmData.optJSONArray("alarmDetails");
            JSONObject resultsObj = alarmDetails != null ? alarmDetails.getJSONObject(0).optJSONObject("results") : null;
            if (resultsObj != null && resultsObj.has("alarmid")) {
               result = true;
               LOGGER.log(Level.FINE, "AlarmsOne alarm Details Fetched Successfully");
               responseJson = this.processResponse(data, true);
            }
         }

         if (!result) {
            LOGGER.log(
               Level.SEVERE,
               "AlarmsOne alarm Details Fetch failed. StatusCode : {0},Content-type : {1}",
               new Object[]{response.getStatusCode(), response.getContentType()}
            );
            JSONObject errorResponse = this.processErrorResponse(data, response.getStatusCode(), response.getContentType());
            String errorMessage = new JSONObject(new JSONObject(errorResponse.getString("integration_data")).getString("error")).optString("display_key", null);
            if (this.failed_count == 0
               && IncidentManagementUtil.checkAccessTokenExpired(
                  response.getStatusCode(), errorMessage, IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage()
               )) {
               this.failed_count++;
               IncidentManagementUtil.removeFromCache("ALARMSONE_ACCESS_TOKEN");
               responseJson = this.getTicket(ticketID);
            } else {
               this.failed_count = 0;
               responseJson = errorResponse;
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.getTicket : ", (Throwable)var11);
         responseJson = IncidentManagementUtil.getExceptionMessageForTicket(
            IncidentManagementStatus.IncidentManagementClientStatus.TICKET_FETCH_FAILED.getMessage(), null
         );
      }

      return responseJson;
   }

   @Override
   public JSONObject processResponse(String data, Boolean isResolvedKeysNeeded) throws Exception {
      JSONObject fullTicketDetails = new JSONObject();
      JSONArray ticketDetailsArray = new JSONArray();
      JSONArray ticketDetailsResolvedArray = new JSONArray();
      List<JSONObject> ticketDetailsBody = new ArrayList<>();
      String userDateFormat = null;
      if (this.userId != null) {
         userDateFormat = PersonalizeUtil.getDateTimeFormat(this.userId, this.locale, this.timeZone.toString()).optString("TIME_FORMAT", "yyyy-MM-dd HH:mm:ss");
      }

      try {
         JSONObject responseJson = new JSONObject(data);
         String alarmID = "";
         JSONArray alarmDetailsArr = responseJson != null ? responseJson.optJSONArray("alarmDetails") : null;
         if (alarmDetailsArr != null) {
            JSONObject alarmDetails = alarmDetailsArr.getJSONObject(0);
            JSONObject ticketData = alarmDetails.getJSONObject("results");
            alarmID = alarmDetails.optString("id");
            JSONObject ticketField = new JSONObject()
               .put("key", "alarm_id")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ALARMID.getMessage())
               .put("value", alarmID);
            ticketDetailsBody.add(ticketField);
            String createdTime = ticketData.optString("alarmreceivedtime");
            ticketField = new JSONObject()
               .put("key", "created_time")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_CREATED_TIME.getMessage())
               .put("value", IncidentManagementUtil.getReadableTimeFromUnixTime(createdTime, this.userId, this.timeZone, userDateFormat))
               .put("unix_time", createdTime);
            ticketDetailsBody.add(ticketField);
            String applicationName = ticketData.optString("application");
            ticketField = new JSONObject()
               .put("key", "application")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_APPLICATION.getMessage())
               .put("value", applicationName);
            ticketDetailsBody.add(ticketField);
            String subject = ticketData.optString("displayName".toLowerCase());
            ticketField = new JSONObject()
               .put("key", "subject")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SUBJECT.getMessage())
               .put("value", subject);
            ticketDetailsBody.add(ticketField);
            String statusName = ticketData.optString("actions");
            ticketField = new JSONObject()
               .put("key", "status")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_STATUS.getMessage())
               .put("value", statusName);
            ticketDetailsBody.add(ticketField);
            String severityName = ticketData.optString("severity");
            ticketField = new JSONObject()
               .put("key", "severity")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_SEVERITY.getMessage())
               .put("value", severityName);
            ticketDetailsBody.add(ticketField);
            String entityName = ticketData.optString("entityname");
            ticketField = new JSONObject()
               .put("key", "entity_name")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_ENTITY_NAME.getMessage())
               .put("value", entityName);
            ticketDetailsBody.add(ticketField);
            String description = ticketData.optString("message");
            ticketField = new JSONObject()
               .put("key", "description")
               .put("display_key", IncidentManagementStatus.IncidentManagementClientFields.TICKET_DESCRIPTION.getMessage())
               .put("value", description);
            ticketDetailsBody.add(ticketField);
         }

         String resourceURL = "https://alarmsone.manageengine.com/alarmsone#/alarms/$ID".replace("$ID", alarmID);
         JSONObject ticketInfoDetails = IncidentManagementUtil.getTicketBody(alarmID, resourceURL, this.tool_id);
         IncidentManagementUtil.addTicketResponseData(ticketDetailsArray, ticketDetailsResolvedArray, ticketDetailsBody, isResolvedKeysNeeded, this.userId);
         ticketInfoDetails.put("details", ticketDetailsArray.toString());
         if (isResolvedKeysNeeded) {
            ticketInfoDetails.put("details_resolved_arr", ticketDetailsResolvedArray.toString());
         }

         fullTicketDetails.put("integration_data", ticketInfoDetails.toString());
         fullTicketDetails.put("STATUS", IncidentManagementStatus.IncidentManagementServerStatus.STATUS_SUCCESS);
         return fullTicketDetails;
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception occurred while processing AlarmsOne Ticket response : ", (Throwable)var22);
         throw new Exception(var22);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType) throws Exception {
      String message = "";

      try {
         if (contentType != null && contentType.contains("application/json")) {
            JSONObject responseJson = new JSONObject(data);
            JSONArray alarmDetails = responseJson.optJSONArray("alarmDetails");
            if (alarmDetails != null && alarmDetails.length() > 0) {
               message = alarmDetails.getJSONObject(0).optString("results");
               statusCode = message.equals("No record found!") ? 404 : statusCode;
            } else {
               JSONObject errorResponse = responseJson.optJSONObject("response");
               JSONObject errorObj = errorResponse != null ? errorResponse.optJSONObject("error") : null;
               message = errorObj != null ? errorObj.optString("message") : message;
            }
         } else if (contentType != null && contentType.contains("text/html")) {
            if (data.contains("errorMsgDiv")) {
               String errorMessage = data.substring(data.indexOf("errorMsgDiv"));
               message = errorMessage.contains("<li>")
                  ? this.extractErrorString(errorMessage, "<li>", "</li>")
                  : this.extractErrorString(errorMessage, ">", "</");
            }
         } else if (contentType != null && contentType.contains("NO_CONTENT")) {
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.ALAMRSONE_TICKET_CREATION_FAILED.getMessage();
         }

         LOGGER.log(Level.SEVERE, "Ticket error message : {0}", message);
         message = this.getProperMessage(message);
         if (message.length() == 0) {
            LOGGER.log(Level.SEVERE, "No Cause for ticket failure found . statusCode: {0}, contentType: {1}", new Object[]{statusCode, contentType});
            throw new Exception("No Cause for ticket failure found");
         } else {
            return IncidentManagementUtil.getExceptionMessageForTicket(statusCode, message, null);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in AlarmsOneManager.processErrorResponse method : ", (Throwable)var9);
         throw new Exception(var9);
      }
   }

   @Override
   public JSONObject processErrorResponse(String data, int statusCode, String contentType, Header[] responseHeaders) throws Exception {
      return null;
   }

   private String extractErrorString(String errorMessage, String start, String end) {
      return errorMessage.contains(start) && errorMessage.contains(end)
         ? errorMessage.substring(errorMessage.indexOf(start) + start.length(), errorMessage.indexOf(end))
         : null;
   }

   public String getProperMessage(String message) {
      switch (message) {
         case "No record found!":
            message = IncidentManagementStatus.IncidentManagementClientStatus.ToolRelatedStatus.ALARMSONE_ALARM_NOT_FOUND.getMessage();
            break;
         case "You might not have access.Please contact support":
         case "Invalid Ticket":
            message = IncidentManagementStatus.IncidentManagementClientStatus.TICKET_AUTHENTICATION_FAILED.getMessage();
      }

      if (this.isMessageNeedsToBeResolved) {
         message = IncidentManagementUtil.getResolvedMessage(message);
      }

      return message;
   }

   static {
      String patternString = "plusalarmsone\\.manageengine\\.com\\/CustomAlarm\\?zapikey\\=[0-9]{4}\\.[a-z0-9]{32}\\.[a-z0-9]{32}\\&appkey\\=[a-z0-9]{32}";
      WEBHOOKS_PATTERN = Pattern.compile(patternString);
   }
}
