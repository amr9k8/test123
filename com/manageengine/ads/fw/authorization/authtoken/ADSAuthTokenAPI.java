package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSAuthTokenAPI {
   public static final String REFRESH_TOKEN = "REFRESH_TOKEN";
   public static final String ACCESS_TOKEN = "ACCESS_TOKEN";
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ADSAuthTokenAPI instance = null;

   private ADSAuthTokenAPI() {
   }

   public static ADSAuthTokenAPI getInstance() {
      if (instance == null) {
         synchronized (ADSAuthTokenAPI.class) {
            if (instance == null) {
               instance = new ADSAuthTokenAPI();
            }
         }
      }

      return instance;
   }

   public void getAllTokens(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject tokenDetails = new JSONObject(request.getParameter("tokenDetails"));
      boolean isProductUser = AuthUtil.getUserCredential() != null
         ? CommonUtil.getApplicationDomainName().equals(AuthUtil.getUserCredential().getDomainName())
         : false;
      tokenDetails.put("isProductUser", isProductUser);
      Locale locale = I18NUtil.getLocale(request);
      tokenDetails.put("LOCALE", locale);
      CommonUtil.setResponseJSON(response, ADSAuthTokenHandler.getAllTokens(tokenDetails).toString());
   }

   public void getTokens(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject tokenDetails = new JSONObject(request.getParameter("tokenDetails"));
      CommonUtil.setResponseJSON(response, ADSAuthTokenHandler.getTokens(tokenDetails).toString());
   }

   public void getAllScopes(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject scopeDetails = new JSONObject(request.getParameter("scopeDetails"));
      if (AuthUtil.getUserCredential() == null || AuthUtil.getUserCredential().isEmpty()) {
         JSONObject error = new JSONObject();
         error.put("eSTATUS", "ads.admin.apisettings.no_user_found");
         CommonUtil.setResponseJSON(response, error.toString());
      }

      CommonUtil.setResponseJSON(response, ADSAuthScopeHandler.getAllScopes(scopeDetails).toString());
   }

   public void getAudits(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject auditDetails = new JSONObject(request.getParameter("auditDetails"));
      String tagName = auditDetails.optString("tagName", null);
      if (tagName.equalsIgnoreCase(CommonUtil.getProductTagName())) {
         Long authtokenId = auditDetails.getLong("authtokenId");
         ADSAuthToken authtoken = ADSAuthTokenHandler.getInstance(authtokenId);
         auditDetails = JSONUtil.appendJSON(auditDetails, TimeUtil.getConfiguredSettings());
         JSONObject result = new JSONObject();
         result.put("audits", ADSAuthTokenHandler.getAudits(auditDetails, authtoken.getId()));
         CommonUtil.setResponseJSON(response, result.toString());
      } else {
         try {
            Properties parameters = new Properties();
            parameters.put("auditDetails", auditDetails.toString());
            long productID = CommonUtil.getProductIdByTagName(tagName);
            RestAPI api = new RestAPI();
            api.execute(productID, "GET_API_AUTH_TOKEN_AUDITS", parameters);
            if (api.isCommunicationFailed()) {
               JSONObject result = new JSONObject();
               result.put("eSTATUS", "ads.admin.logonsettings.status.communicationfailed");
               CommonUtil.setResponseJSON(response, result.toString());
            }

            JSONObject result = api.getResponseJSON();
            String configuredDateTimeFormat = TimeUtil.getConfiguredSettings().optString("DATE_TIME_FORMAT", null);
            int pos = configuredDateTimeFormat.contains(" hh") ? configuredDateTimeFormat.indexOf(" hh") : configuredDateTimeFormat.indexOf(" HH");
            String dateFormat = configuredDateTimeFormat.substring(0, pos);
            String timeFormat = configuredDateTimeFormat.substring(pos + 1);
            JSONArray audits = result.getJSONArray("audits");

            for (int i = 0; i < audits.length(); i++) {
               JSONObject audit = audits.getJSONObject(i);
               String accessedDate = audit.optString("accessedDate", null);
               String var18 = audit.optString("accessedTime", null);
            }

            CommonUtil.setResponseJSON(response, result.toString());
         } catch (Exception var19) {
            logger.log(Level.INFO, " ", (Throwable)var19);
            JSONObject result = new JSONObject();
            result.put("eSTATUS", "ads.admin.logonsettings.status.unavailable");
            CommonUtil.setResponseJSON(response, result.toString());
         }
      }
   }

   public void saveSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject tokenDetails = new JSONObject(request.getParameter("tokenDetails"));
      if (tokenDetails.has("scopes")) {
         this.generateToken(request, response);
      } else {
         this.revokeToken(request, response);
      }
   }

   private void generateToken(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      JSONObject tokenDetails = new JSONObject(request.getParameter("tokenDetails"));
      String tagName = tokenDetails.optString("tagName", null);
      if (tagName.equalsIgnoreCase(CommonUtil.getProductTagName())) {
         try {
            String authtoken = ADSAuthTokenHandler.generateToken(tokenDetails);
            status.put("authtoken", authtoken);
         } catch (Exception var11) {
            logger.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
            status.put("eSTATUS", "ads.admin.apisettings.invalid_token");
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } else {
         try {
            Properties parameters = new Properties();
            parameters.put("tokenDetails", tokenDetails.toString());
            long productID = CommonUtil.getProductIdByTagName(tagName);
            RestAPI api = new RestAPI();
            api.execute(productID, "SAVE_API_AUTH_TOKEN", parameters);
            if (api.isCommunicationFailed()) {
               status.put("eSTATUS", "ads.admin.logonsettings.status.communicationfailed");
               CommonUtil.setResponseJSON(response, status.toString());
               return;
            }

            status = api.getResponseJSON();
            CommonUtil.setResponseJSON(response, status.toString());
         } catch (Exception var10) {
            logger.log(Level.INFO, " ", (Throwable)var10);
            status.put("eSTATUS", "ads.admin.logonsettings.status.unavailable");
            CommonUtil.setResponseJSON(response, status.toString());
         }
      }
   }

   private void revokeToken(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      JSONObject tokenDetails = new JSONObject(request.getParameter("tokenDetails"));
      String tagName = tokenDetails.optString("tagName", null);
      if (tagName.equalsIgnoreCase(CommonUtil.getProductTagName())) {
         Long authtokenId = tokenDetails.getLong("authtokenId");
         ADSAuthToken authtoken = ADSAuthTokenHandler.getInstance(authtokenId);
         if (authtoken.isValid()) {
            authtoken.setTokenState(ADSAuthToken.TokenState.REVOKED);
            ADSAuthTokenHandler.setInstance(authtoken);
            status.put("sSTATUS", "ads.admin.apisettings.authtoken_revoked_successfully");
         } else {
            status.put("eSTATUS", "ads.admin.apisettings.invalid_token");
         }

         CommonUtil.setResponseJSON(response, status.toString());
      } else {
         try {
            Properties parameters = new Properties();
            parameters.put("tokenDetails", tokenDetails.toString());
            long productID = CommonUtil.getProductIdByTagName(tagName);
            RestAPI api = new RestAPI();
            api.execute(productID, "SAVE_API_AUTH_TOKEN", parameters);
            if (api.isCommunicationFailed()) {
               status.put("eSTATUS", "ads.admin.logonsettings.status.communicationfailed");
               CommonUtil.setResponseJSON(response, status.toString());
               return;
            }

            status = api.getResponseJSON();
            CommonUtil.setResponseJSON(response, status.toString());
         } catch (Exception var10) {
            logger.log(Level.INFO, " ", (Throwable)var10);
            status.put("eSTATUS", "ads.admin.logonsettings.status.unavailable");
            CommonUtil.setResponseJSON(response, status.toString());
         }
      }
   }

   public void getRefreshToken(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long productId = CommonUtil.getProductId(request.getParameter("PRODUCT_NAME"));
      Long accountId = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getAccountId() : null;
      String username = request.getParameter("userName");
      if (username != null && accountId == null) {
         JSONObject error = new JSONObject();
         error.put("eSTATUS", "ads.admin.apisettings.no_user_found");
         CommonUtil.setResponseJSON(response, error.toString());
      } else {
         ADSAuthToken refreshToken = ADSAuthTokenHandler.generateRefreshToken(productId, accountId);
         ADSAuthToken accessToken = ADSAuthTokenHandler.generateAccessToken(productId, accountId);
         JSONObject result = new JSONObject();
         result.put(
            "REFRESH_TOKEN",
            new JSONObject()
               .put("token", refreshToken.getToken())
               .put("expiryDuration", ADSAuthTokenHandler.getExpiryDuration(ADSAuthToken.TokenType.REFRESH_TOKEN))
         );
         result.put(
            "ACCESS_TOKEN",
            new JSONObject()
               .put("token", accessToken.getToken())
               .put("expiryDuration", ADSAuthTokenHandler.getExpiryDuration(ADSAuthToken.TokenType.ACCESS_TOKEN))
         );
         CommonUtil.setResponseJSON(response, result.toString());
      }
   }

   public void getAccessToken(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSAuthToken refreshToken = ADSAuthTokenHandler.getRefreshTokenInstance(ADSAuthTokenHandler.getFwToken(request));
      ADSAuthToken accessToken = ADSAuthTokenHandler.generateAccessToken(refreshToken.getProductId(), refreshToken.getAccountId());
      JSONObject result = new JSONObject();
      result.put(
         "ACCESS_TOKEN",
         new JSONObject()
            .put("token", accessToken.getToken())
            .put("expiryDuration", ADSAuthTokenHandler.getExpiryDuration(ADSAuthToken.TokenType.ACCESS_TOKEN))
      );
      CommonUtil.setResponseJSON(response, result.toString());
   }
}
