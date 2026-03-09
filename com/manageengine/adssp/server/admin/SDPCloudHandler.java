package com.manageengine.adssp.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.credentials.types.Oauth2Credentials;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SDPCloudHandler {
   private static final Logger LOGGER = Logger.getLogger(SDPCloudHandler.class.getName());

   public static void getSDPCloudConfig(JSONObject productDetails) {
      Long productId = null;
      productDetails.put("IS_INTEGRATED", false);

      try {
         LOGGER.log(Level.INFO, "SDPCloudHandler::getSDPCloudConfig:: Get SDP Cloud integration details.");
         productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
         JSONObject oAuthCredential = getSDPCloudOAuthCredentials();
         String dataCenter = CommonUtil.getProductParamValue(productId, "DATA_CENTER");
         productDetails.put(
            "IS_INTEGRATED", !StringUtil.isEmpty(oAuthCredential.optString("ACCESS_TOKEN")) && !StringUtil.isEmpty(oAuthCredential.optString("REFRESH_TOKEN"))
         );
         productDetails.put("IS_PORTAL_FETCHED", false);
         productDetails.put("CLIENT_ID", oAuthCredential.optString("CLIENT_ID", ""));
         String accessURL = AccessURLHandler.computeAccessURL(AccessURLHandler.getAccessURLProperties());
         productDetails.put("REDIRECT_URL", accessURL + "/OAuthCallback");
         productDetails.put("ZOHO_ACCOUNTS_URL", new JSONObject(CommonUtil.getProductParamValue(CommonUtil.getProductId(), "ZOHOACCOUNTS_DOMAIN_API_URLS")));
         productDetails.put("DATA_CENTER", "US");
         if (productDetails.getBoolean("IS_INTEGRATED")) {
            productDetails.put("DATA_CENTER", dataCenter);
            productDetails.put("SDP_CLOUD_PORTAL_NAME", CommonUtil.getProductParamValue(productId, "SDP_CLOUD_PORTAL_NAME"));
            productDetails.put(
               "PORTAL_DETAILS",
               getSDPCloudPortals(
                  oAuthCredential.optLong("AUTH_CREDENTIAL_ID"),
                  oAuthCredential.optLong("OAUTH_CREDENTIAL_CLIENT_ID"),
                  oAuthCredential.optString("ACCESS_TOKEN"),
                  oAuthCredential.optString("REFRESH_TOKEN"),
                  dataCenter,
                  oAuthCredential.optLong("ACCESS_TOKEN_EXPIRATION_TIME"),
                  oAuthCredential.optString("CLIENT_ID"),
                  oAuthCredential.optString("CLIENT_SECRET")
               )
            );
         }
      } catch (ADSSPException var5) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: getSDPCloudConfig :: Get SDPCloud integration details failed.", (Throwable)var5);
         productDetails.keySet().clear();
         productDetails.put("eSTATUS", var5.getMessage());
      } catch (UnknownHostException var6) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: getSDPCloudConfig :: Get SDPCloud integration details failed.", (Throwable)var6);
         productDetails.put("eSTATUS", "adssp.common.layout.demo_quote.network_error");
         if (productDetails.optBoolean("IS_INTEGRATED", false)) {
            JSONObject portalObj = new JSONObject();
            portalObj.put("name", productDetails.optString("SDP_CLOUD_PORTAL_NAME", ""));
            portalObj.put("display_name", CommonUtil.getProductParamValue(productId, "SDP_CLOUD_PORTAL_DISPLAY_NAME"));
            productDetails.put("PORTAL_DETAILS", new JSONArray().put(portalObj));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: getSDPCloudConfig :: Get SDPCloud integration details failed. ", (Throwable)var7);
         productDetails.put("eSTATUS", "adssp.common.text.unexpected_error");
      }
   }

   public static JSONObject saveSDPCloudConfig(JSONObject requestObj, HttpServletRequest request) throws Exception {
      JSONObject result = new JSONObject();
      DataOutputStream outputStream = null;
      BufferedReader responseData = null;

      try {
         String dataCenter = "";
         String accessToken = "";
         String refreshToken = "";
         String clientId = "";
         String clientSecret = "";
         Long accessTokenExpTime = 0L;
         JSONObject sdpCloudResponseObj = null;
         Long productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
         String sdpCloudAction = requestObj.optString("SDP_CLOUD_ACTION");
         JSONArray portals = new JSONArray();
         HttpSession session = request.getSession();
         if (!"FETCH".equalsIgnoreCase(sdpCloudAction)) {
            if ("SAVE".equalsIgnoreCase(sdpCloudAction)) {
               JSONObject sdpCloudDetailsObj = (JSONObject)session.getAttribute("SDP_CLOUD_DETAILS");
               session.removeAttribute("SDP_CLOUD_DETAILS");
               clientId = sdpCloudDetailsObj.optString("CLIENT_ID");
               clientSecret = sdpCloudDetailsObj.optString("CLIENT_SECRET");
               dataCenter = sdpCloudDetailsObj.optString("DATA_CENTER");
               accessToken = sdpCloudDetailsObj.optString("ACCESS_TOKEN");
               refreshToken = sdpCloudDetailsObj.optString("REFRESH_TOKEN");
               accessTokenExpTime = sdpCloudDetailsObj.optLong("ACCESS_TOKEN_EXPIRATION_TIME");
               portals = getSDPCloudPortals(-1L, 0L, accessToken, refreshToken, dataCenter, accessTokenExpTime, clientId, clientSecret);
               result = getSelectedPortal(portals, requestObj.optString("SDP_CLOUD_PORTAL_NAME", ""), requestObj.optString("SDP_CLOUD_PORTAL_DISPLAY_NAME"));
               updateSDPCloudConfig(clientId, clientSecret, accessToken, refreshToken, accessTokenExpTime);
            } else {
               LOGGER.log(Level.INFO, "SDPCloudHandler :: saveSDPCloudConfig : Update SDP Cloud portal.");
               JSONObject oAuthCredential = getSDPCloudOAuthCredentials();
               dataCenter = CommonUtil.getProductParamValue(productId, "DATA_CENTER");
               portals = getSDPCloudPortals(
                  oAuthCredential.optLong("AUTH_CREDENTIAL_ID"),
                  oAuthCredential.optLong("OAUTH_CREDENTIAL_CLIENT_ID"),
                  oAuthCredential.optString("ACCESS_TOKEN"),
                  oAuthCredential.optString("REFRESH_TOKEN"),
                  dataCenter,
                  oAuthCredential.optLong("ACCESS_TOKEN_EXPIRATION_TIME"),
                  oAuthCredential.optString("CLIENT_ID"),
                  oAuthCredential.optString("CLIENT_SECRET")
               );
               result = getSelectedPortal(portals, requestObj.optString("SDP_CLOUD_PORTAL_NAME", ""), requestObj.optString("SDP_CLOUD_PORTAL_DISPLAY_NAME"));
            }

            CommonUtil.setProductParamValue(productId.toString(), "DATA_CENTER", dataCenter);
            CommonUtil.setProductParamValue(productId.toString(), "SDP_CLOUD_PORTAL_NAME", result.optString("SDP_CLOUD_PORTAL_NAME"));
            CommonUtil.setProductParamValue(productId.toString(), "SDP_CLOUD_PORTAL_DISPLAY_NAME", result.optString("SDP_CLOUD_PORTAL_DISPLAY_NAME"));
            result.put("IS_INTEGRATED", true);
         } else {
            String authToken = CommonUtil.getProductParamValue(productId, "AUTH_TOKEN");
            dataCenter = CommonUtil.getProductParamValue(productId, "AUTH_DC");
            CommonUtil.removeProductParams(productId, new String[]{"AUTH_DC", "AUTH_TOKEN"});
            if (StringUtil.isEmpty(authToken) || StringUtil.isEmpty(dataCenter)) {
               throw new Exception("adssp.admin.integration.sdp_cloud.invalid_authorization_code");
            }

            LOGGER.log(Level.INFO, "SDPCloudHandler :: saveSDPCloudConfig : Saving SDP Cloud integration config.");
            clientId = requestObj.optString("CLIENT_ID", "");
            clientSecret = requestObj.optString("CLIENT_SECRET", "");
            JSONObject accountDomainApis = new JSONObject(CommonUtil.getProductParamValue(CommonUtil.getProductId(), "ZOHOACCOUNTS_DOMAIN_API_URLS"));
            JSONObject accessURLProperties = AccessURLHandler.getAccessURLProperties();
            String redirectURl = AccessURLHandler.computeAccessURL(accessURLProperties) + "/OAuthCallback";
            LOGGER.log(Level.INFO, "SDPCloudHandler :: saveSDPCloudConfig :: RedirectURL :: " + redirectURl);
            String sdpCloudData = "client_id="
               + clientId
               + "&client_secret="
               + clientSecret
               + "&grant_type="
               + "authorization_code"
               + "&access_type="
               + "offline"
               + "&redirect_uri="
               + redirectURl
               + "&code="
               + authToken;
            HttpURLConnection sdpCloudConnection = ADSURLConnection.openADSURLConnection(accountDomainApis.optString(dataCenter) + "/oauth/v2/token", 0, "POST");
            outputStream = new DataOutputStream(sdpCloudConnection.getOutputStream());
            outputStream.writeBytes(sdpCloudData);
            responseData = new BufferedReader(new InputStreamReader(sdpCloudConnection.getInputStream()));
            StringBuffer response = new StringBuffer();

            String inputLine;
            while ((inputLine = responseData.readLine()) != null) {
               response.append(inputLine);
            }

            sdpCloudResponseObj = new JSONObject(response.toString());
            if (!sdpCloudResponseObj.has("error")) {
               LOGGER.log(Level.INFO, "SDPCloudHandler :: saveSDPCloudConfig :: SDP Could Integration success.");
               accessTokenExpTime = System.currentTimeMillis() + sdpCloudResponseObj.optLong("expires_in") * 1000L;
               accessToken = sdpCloudResponseObj.optString("access_token");
               refreshToken = sdpCloudResponseObj.optString("refresh_token");
               portals = getSDPCloudPortals(-1L, 0L, accessToken, refreshToken, dataCenter, accessTokenExpTime, clientId, clientSecret);
               result = getSelectedPortal(portals, requestObj.optString("SDP_CLOUD_PORTAL_NAME", ""), requestObj.optString("SDP_CLOUD_PORTAL_DISPLAY_NAME"));
               JSONObject sdpCloudDetailsObj = new JSONObject();
               sdpCloudDetailsObj.put("CLIENT_ID", clientId);
               sdpCloudDetailsObj.put("CLIENT_SECRET", clientSecret);
               sdpCloudDetailsObj.put("DATA_CENTER", dataCenter);
               sdpCloudDetailsObj.put("ACCESS_TOKEN", accessToken);
               sdpCloudDetailsObj.put("REFRESH_TOKEN", refreshToken);
               sdpCloudDetailsObj.put("ACCESS_TOKEN_EXPIRATION_TIME", accessTokenExpTime);
               session.setAttribute("SDP_CLOUD_DETAILS", sdpCloudDetailsObj);
               result.put("IS_PORTAL_FETCHED", true);
            } else {
               String var49 = sdpCloudResponseObj.getString("error");
               switch (var49) {
                  case "invalid_client":
                     throw new Exception("adssp.admin.integration.sdp_cloud.invalid_client");
                  case "invalid_client_secret":
                     throw new Exception("adssp.admin.integration.sdp_cloud.invalid_client_secret");
                  case "invalid_code":
                     throw new Exception("adssp.admin.integration.sdp_cloud.invalid_authorization_code");
                  case "invalid_redirect_uri":
                     throw new Exception("adssp.admin.integration.sdp_cloud.invalid_redirect_uri");
               }
            }
         }

         result.put("DATA_CENTER", dataCenter);
         result.put("PORTALS", portals);
      } catch (UnknownHostException var31) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: saveSDPCloudConfig :: SDP Could Integration Failed :: ", (Throwable)var31);
         throw new Exception("adssp.common.layout.demo_quote.network_error");
      } catch (ADSSPException var32) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: saveSDPCloudSettings :: SDP Could Integration Failed.", (Throwable)var32);
         throw new Exception(var32.getMessage());
      } catch (Exception var33) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: saveSDPCloudSettings :: SDP Could Integration Failed.", (Throwable)var33);
         throw new Exception(var33.getMessage());
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(responseData, outputStream);
      }

      return result;
   }

   public static void updateSDPCloudConfig(String clientId, String clientSecret, String accessToken, String refreshToken, Long accessTokenExpiry) {
      try {
         JSONObject sdpCloudCredential = getSDPCloudOAuthCredentials();
         Long authCredentialId = sdpCloudCredential.optLong("AUTH_CREDENTIAL_ID", 0L);
         CredentialType credentialType = new CredentialType("OAUTH2");
         Oauth2Credentials oauth2Credentials = new Oauth2Credentials();
         oauth2Credentials.setClientKey(clientId);
         oauth2Credentials.setSecretKey(clientSecret);
         oauth2Credentials.setAccessToken(accessToken);
         oauth2Credentials.setRefreshToken(refreshToken);
         oauth2Credentials.setAccessTokenExpirationTime(accessTokenExpiry);
         if (authCredentialId == 0L) {
            oauth2Credentials.setCredentialType(credentialType);
            oauth2Credentials.setAuthCredName("sdp-cloud");
            CredentialHandler.createNewCredentialEntry(oauth2Credentials, DBUtil.getPersistence().constructDataObject(), true);
         } else {
            oauth2Credentials.setAuthCredentialId(authCredentialId);
            oauth2Credentials.setOauthClientDetailsId(sdpCloudCredential.optLong("OAUTH_CREDENTIAL_CLIENT_ID"));
            CredentialHandler.updateCredentialEntry(oauth2Credentials);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler ::  Exception in updateSDPCloudConfig method :: " + var9.getMessage(), (Throwable)var9);
         throw new RuntimeException("adssp.common.text.unexpected_error");
      }
   }

   public static JSONObject getSelectedPortal(JSONArray portals, String selectedPortal, String selectedPortalDN) {
      JSONObject result = new JSONObject();
      String portalName = portals.getJSONObject(0).getString("name");
      String portalDN = portals.getJSONObject(0).getString("display_name");

      for (int index = 0; portals.length() > index; index++) {
         if (portals.getJSONObject(index).getBoolean("is_default")) {
            portalName = portals.getJSONObject(index).getString("name");
            portalDN = portals.getJSONObject(index).getString("display_name");
         }

         if (selectedPortal.equalsIgnoreCase(portals.getJSONObject(index).getString("name"))
            && selectedPortalDN.equalsIgnoreCase(portals.getJSONObject(index).getString("display_name"))) {
            portalName = selectedPortal;
            portalDN = selectedPortalDN;
            break;
         }
      }

      result.put("SDP_CLOUD_PORTAL_NAME", portalName);
      result.put("SDP_CLOUD_PORTAL_DISPLAY_NAME", portalDN);
      return result;
   }

   public static void removeSDPCloudConfig() throws Exception {
      try {
         LOGGER.log(Level.INFO, "SDPCloudHandler::removeSDPCloudConfig: Remove SDP Cloud details");
         Long productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
         JSONObject oAuthCredential = getSDPCloudOAuthCredentials();
         JSONObject accountDomainApis = new JSONObject(CommonUtil.getProductParamValue(CommonUtil.getProductId(), "ZOHOACCOUNTS_DOMAIN_API_URLS"));
         String revokeTokenUrl = accountDomainApis.optString(CommonUtil.getProductParamValue(productId, "DATA_CENTER"))
            + "/oauth/v2/token"
            + "/revoke?token="
            + oAuthCredential.optString("REFRESH_TOKEN");
         HttpURLConnection revokeConn = ADSURLConnection.openADSURLConnection(revokeTokenUrl, 0, "POST");
         UpdateQuery policyNotificationsUpdateQuery = new UpdateQueryImpl("PolicyNotifications");
         policyNotificationsUpdateQuery.setCriteria(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), 33L, 0));
         policyNotificationsUpdateQuery.setUpdateColumn("ENABLED", 0);
         DBUtil.getPersistence().update(policyNotificationsUpdateQuery);
         CommonUtil.removeProductParams(
            productId, new String[]{"DATA_CENTER", "SDP_CLOUD_PORTAL_NAME", "SDP_CLOUD_PORTAL_DISPLAY_NAME", "AUTH_TOKEN", "SDP_CLOUD_ERROR", "AUTH_DC"}
         );
         Long authCredentialId = oAuthCredential.optLong("AUTH_CREDENTIAL_ID");
         CredentialHandler.deleteCredential(authCredentialId);
         LOGGER.log(
            Level.INFO,
            "SDPCloudHandler :: removeSDPCloudConfig :: Revoke refresh token"
               + (revokeConn.getResponseCode() == 200 ? " success:: " : "failed:: ")
               + revokeConn.getResponseCode()
         );
      } catch (UnknownHostException var7) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler :: removeSDPCloudConfig :: internet connection failed but config removed from DB.");
      }
   }

   public static String renewAccessToken(
      String refreshToken, Long authCredentialId, Long oAuthCredentialId, String clientID, String clientSecret, String accountsDomain
   ) throws Exception {
      String accessToken = "";
      DataOutputStream outputStream = null;

      try {
         LOGGER.log(Level.INFO, "SDPCloudHandler::renewAccessToken: Renew the Access token");
         String renewTokenData = "client_id="
            + clientID
            + "&client_secret="
            + clientSecret
            + "&grant_type="
            + "refresh_token"
            + "&refresh_token="
            + refreshToken;
         HttpURLConnection renewTokenConn = ADSURLConnection.openADSURLConnection(accountsDomain + "/oauth/v2/token", 0, "POST");
         outputStream = new DataOutputStream(renewTokenConn.getOutputStream());
         outputStream.writeBytes(renewTokenData);
         BufferedReader responseData = new BufferedReader(new InputStreamReader(renewTokenConn.getInputStream()));
         StringBuffer response = new StringBuffer();

         String inputLine;
         while ((inputLine = responseData.readLine()) != null) {
            response.append(inputLine);
         }

         responseData.close();
         JSONObject responseObj = new JSONObject(response.toString());
         if (!responseObj.has("error")) {
            LOGGER.log(Level.INFO, "SDPCloudHandler.renewAccessToken:: Access Token Renewed");
            accessToken = responseObj.getString("access_token");
            if (authCredentialId != -1L) {
               Oauth2Credentials oauth2Credentials = new Oauth2Credentials();
               oauth2Credentials.setRefreshToken(refreshToken);
               oauth2Credentials.setAccessToken(accessToken);
               oauth2Credentials.setAccessTokenExpirationTime(System.currentTimeMillis() + responseObj.getLong("expires_in") * 1000L);
               oauth2Credentials.setClientKey(clientID);
               oauth2Credentials.setSecretKey(clientSecret);
               oauth2Credentials.setOauthClientDetailsId(oAuthCredentialId);
               oauth2Credentials.setAuthCredentialId(authCredentialId);
               CredentialHandler.updateCredentialEntry(oauth2Credentials);
            }
         } else {
            String var21 = responseObj.getString("error");
            switch (var21) {
               case "invalid_client":
                  throw new Exception("adssp.admin.integration.sdp_cloud.invalid_client");
               case "invalid_client_secret":
                  throw new Exception("adssp.admin.integration.sdp_cloud.invalid_client_secret");
               case "invalid_code":
                  throw new Exception("adssp.admin.integration.sdp_cloud.invalid_authorization_code");
            }
         }
      } catch (UnknownHostException var19) {
         throw new UnknownHostException("adssp.common.layout.demo_quote.network_error");
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(outputStream);
      }

      return accessToken;
   }

   public static JSONArray getSDPCloudPortals(
      Long authCredentialId,
      Long oAuthCredentialId,
      String accessToken,
      String refreshToken,
      String dataCenter,
      long accessTokenExpTime,
      String clientID,
      String clientSecret
   ) throws Exception {
      LOGGER.log(Level.INFO, "SDPCloudDHandler::getSDPCloudPortals: Get SDP Portals.");
      JSONArray portals = new JSONArray();
      if (!StringUtil.isEmpty(refreshToken) && !StringUtil.isEmpty(accessToken)) {
         Long productId = CommonUtil.getProductId();
         if (accessTokenExpTime != 0L && System.currentTimeMillis() >= accessTokenExpTime) {
            LOGGER.log(Level.INFO, "ConnectionHandler.CallSDPCloudAPI :: ACCESS_TOKEN Expired");
            JSONObject accountDomainApis = new JSONObject(CommonUtil.getProductParamValue(productId, "ZOHOACCOUNTS_DOMAIN_API_URLS"));
            accessToken = renewAccessToken(refreshToken, authCredentialId, oAuthCredentialId, clientID, clientSecret, accountDomainApis.optString(dataCenter));
         }

         JSONObject sdpCloudDomainApis = new JSONObject(CommonUtil.getProductParamValue(productId, "SDPONDEMAND_DOMAIN_API_URLS"));
         HttpURLConnection sdpCloudConn = ADSURLConnection.openADSURLConnection(sdpCloudDomainApis.optString(dataCenter) + "/api/v3/portals", 0, "GET");
         sdpCloudConn.setRequestProperty("Accept", "application/vnd.manageengine.sdp.v3+json");
         sdpCloudConn.setRequestProperty("Authorization", "Zoho-oauthtoken " + accessToken);
         int responseCode = sdpCloudConn.getResponseCode();
         if (responseCode != 200 && responseCode != 201) {
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(sdpCloudConn.getErrorStream()));
            StringBuilder errorResponse = new StringBuilder();

            String errLine;
            while ((errLine = errorReader.readLine()) != null) {
               errorResponse.append(errLine);
            }

            errorReader.close();
            JSONObject errorObj = new JSONObject(errorResponse.toString());
            String errorMsg = "adssp.common.text.unexpected_error";
            if (errorObj.has("MESSAGE")) {
               errorMsg = errorObj.optString("MESSAGE");
               LOGGER.log(
                  Level.SEVERE,
                  "SDPCloudHandler ::  getSDPCloudPortals :: getting SDPCloud portals failed :: status code :: "
                     + errorObj.getString("STATUS")
                     + " :: error message :: "
                     + errorMsg
               );
            } else {
               JSONObject msgObj = errorObj.optJSONObject("response_status").optJSONArray("messages").optJSONObject(0);
               errorMsg = msgObj.optString("message", errorMsg);
               LOGGER.log(
                  Level.SEVERE,
                  "SDPCloudHandler ::  getSDPCloudPortals :: getting SDPCloud portals failed :: status code :: "
                     + msgObj.optString("status_code")
                     + " :: error message :: "
                     + errorMsg
               );
            }

            throw new Exception(errorMsg);
         }

         BufferedReader responseData = new BufferedReader(new InputStreamReader(sdpCloudConn.getInputStream()));
         StringBuffer response = new StringBuffer();

         String responseLine;
         while ((responseLine = responseData.readLine()) != null) {
            response.append(responseLine);
         }

         responseData.close();
         JSONObject responseObj = new JSONObject(response.toString());
         if (responseObj.getJSONArray("portals").length() == 0) {
            throw new ADSSPException("adssp.admin.integration.sdp_cloud.alert_no_portal");
         }

         for (int i = 0; responseObj.getJSONArray("portals").length() > i; i++) {
            JSONObject portal = responseObj.getJSONArray("portals").getJSONObject(i);
            JSONObject filteredObject = new JSONObject();
            filteredObject.put("display_name", portal.getString("display_name"));
            filteredObject.put("is_default", portal.getBoolean("is_default"));
            filteredObject.put("name", portal.getString("name"));
            portals.put(filteredObject);
         }
      }

      return portals;
   }

   public static void createSDPCloudRequest(Properties prop) {
      LOGGER.log(Level.INFO, "SDPCloudHandler :: createSDPCloudRequest: Creating SDP Cloud Ticket.");
      Long sdpCloudProductId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
      Long adsspProductId = CommonUtil.getProductId();
      JSONObject oAuthCredential = getSDPCloudOAuthCredentials();
      String accessToken = oAuthCredential.optString("ACCESS_TOKEN");
      String dataCenter = CommonUtil.getProductParamValue(sdpCloudProductId, "DATA_CENTER");
      JSONObject sdpCloudDomainApis = new JSONObject(CommonUtil.getProductParamValue(adsspProductId, "SDPONDEMAND_DOMAIN_API_URLS"));
      String sdpCreateReqURL = sdpCloudDomainApis.optString(dataCenter)
         + SDPCloudConstants.sdpCloudRequestAPI.replace("<portal>", CommonUtil.getProductParamValue(sdpCloudProductId, "SDP_CLOUD_PORTAL_NAME"));
      String sdpCloudData = !StringUtil.isEmpty(prop.getProperty("mailText"))
         ? "input_data=+" + URLEncoder.encode(String.valueOf(prop.getProperty("mailText")))
         : "";
      DataOutputStream outputStream = null;

      try {
         if (System.currentTimeMillis() >= oAuthCredential.optLong("ACCESS_TOKEN_EXPIRATION_TIME")) {
            LOGGER.log(Level.INFO, "SDPCloudHandler :: createSDPCloudRequest :: ACCESS_TOKEN Expired");
            JSONObject accountDomainApis = new JSONObject(CommonUtil.getProductParamValue(adsspProductId, "ZOHOACCOUNTS_DOMAIN_API_URLS"));
            accessToken = renewAccessToken(
               oAuthCredential.optString("REFRESH_TOKEN"),
               oAuthCredential.optLong("AUTH_CREDENTIAL_ID"),
               oAuthCredential.optLong("OAUTH_CREDENTIAL_CLIENT_ID"),
               oAuthCredential.optString("CLIENT_ID"),
               oAuthCredential.optString("CLIENT_SECRET"),
               accountDomainApis.optString(dataCenter)
            );
         }

         HttpURLConnection sdpCloudConn = ADSURLConnection.openADSURLConnection(sdpCreateReqURL, 0, "POST");
         sdpCloudConn.setRequestProperty("Accept", "application/vnd.manageengine.sdp.v3+json");
         sdpCloudConn.setRequestProperty("Authorization", "Zoho-oauthtoken " + accessToken);
         outputStream = new DataOutputStream(sdpCloudConn.getOutputStream());
         outputStream.writeBytes(sdpCloudData);
         int responseCode = sdpCloudConn.getResponseCode();
         if (responseCode != 200 && responseCode != 201) {
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(sdpCloudConn.getErrorStream()));
            StringBuilder errorResponse = new StringBuilder();

            String errLine;
            while ((errLine = errorReader.readLine()) != null) {
               errorResponse.append(errLine);
            }

            errorReader.close();
            JSONObject errorObj = new JSONObject(errorResponse.toString());
            JSONObject msgObj = errorObj.getJSONObject("response_status").getJSONArray("messages").getJSONObject(0);
            String errorMsg = msgObj.has("message") ? msgObj.getString("message") : "SDPCloud Request not created";
            LOGGER.log(
               Level.INFO, "SDPCloudHandler ::  createSDPCloudRequest :: creating SDPCloud request failed :: status code :: " + msgObj.get("status_code")
            );
            LOGGER.log(Level.INFO, "SDPCloudHandler :: createSDPCloudRequest :: " + errorResponse);
            throw new Exception(errorMsg);
         }

         LOGGER.log(Level.INFO, "SDPCloudHandler:: createSDPCloudRequest :: Request Created Successfully:: " + responseCode);
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler ::  createSDPCloudRequest :: SDPCloud request creation failed.");
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(outputStream);
      }
   }

   public static JSONObject getSDPCloudOAuthCredentials() {
      JSONObject oAuthDetails = new JSONObject();

      try {
         Long authTypeID = DBUtil.getRowData("ADSAuthCredentialTypes", new Criteria(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"), "OAUTH2", 0))
            .optLong("AUTH_TYPE_ID");
         Criteria oAuthCriteria = new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_TYPE_ID"), authTypeID, 0);
         oAuthCriteria = oAuthCriteria.and(new Criteria(Column.getColumn("ADSAuthCredentials", "AUTH_CREDENTIAL_NAME"), "sdp-cloud", 0));
         DataObject dObj = DBUtil.getPersistence().get("ADSAuthCredentials", oAuthCriteria);
         if (!dObj.isEmpty()) {
            Long authCredentialId = (Long)dObj.getRow("ADSAuthCredentials").get("AUTH_CREDENTIAL_ID");
            Oauth2Credentials credential = (Oauth2Credentials)CredentialHandler.getCredential(authCredentialId);
            oAuthDetails.put("CLIENT_ID", credential.getClientKey());
            oAuthDetails.put("CLIENT_SECRET", credential.getSecretKey());
            oAuthDetails.put("ACCESS_TOKEN", credential.getAccessToken());
            oAuthDetails.put("REFRESH_TOKEN", credential.getRefreshToken());
            oAuthDetails.put("ACCESS_TOKEN_EXPIRATION_TIME", credential.getAccessTokenExpirationTime());
            oAuthDetails.put("AUTH_CREDENTIAL_ID", authCredentialId);
            oAuthDetails.put("OAUTH_CREDENTIAL_CLIENT_ID", credential.getOauthClientDetailsId());
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "SDPCloudHandler ::  getSDPCloudOAuthCredentials :: Getting OAuth credential failed.", (Throwable)var6);
      }

      return oAuthDetails;
   }

   public static boolean isSDPCloudIntegrated() {
      JSONObject oAuthCredential = getSDPCloudOAuthCredentials();
      return !oAuthCredential.optString("ACCESS_TOKEN", "").equalsIgnoreCase("") && !oAuthCredential.optString("REFRESH_TOKEN", "").equalsIgnoreCase("");
   }
}
