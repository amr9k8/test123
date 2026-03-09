package com.manageengine.ads.fw.oauth;

import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.oauth.token.TokenRequest;
import com.manageengine.ads.fw.oauth.util.OAuthUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class OAuthSettingAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile OAuthSettingAPI instance = null;
   private static HashMap<String, JSONObject> oAuthSettingStatus = new HashMap<>();

   private OAuthSettingAPI() {
   }

   public static OAuthSettingAPI getInstance() {
      if (instance == null) {
         synchronized (OAuthSettingAPI.class) {
            if (instance == null) {
               instance = new OAuthSettingAPI();
            }
         }
      }

      return instance;
   }

   public String oAuthMailSetting(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         if (request.getParameter("uuid") != null) {
            String uuid = request.getParameter("uuid");
            JSONObject settingStatus = new JSONObject();
            settingStatus.put("STATUS", false);
            settingStatus.put("MESSAGE", "ads.text.oauth.message.no_action_performed");
            String setRedirectMode = request.getParameter("setRedirectMode");
            if (setRedirectMode != null && Boolean.valueOf(setRedirectMode)) {
               settingStatus.put("REDIRECT_MODE", true);
            }

            oAuthSettingStatus.put(uuid, settingStatus);
            JSONObject oauthJson = (JSONObject)CacheHandler.get("OAUTH_MAIL_SETTING_" + uuid);
            String requestUrl = ProxyUtil.getRequestURL(request).toString();
            String redirectUri = null;
            boolean useRequestUrlAsOAuthRedirectUri = CommonUtil.getProductParamValue("USE_REQUEST_URL_AS_OAUTH_REDIRECT_URI", "false").equals("true");
            OAuthState state;
            if (!requestUrl.contains("localhost") && !useRequestUrlAsOAuthRedirectUri) {
               state = new OAuthState(uuid, requestUrl);
            } else {
               state = new OAuthState(uuid);
               redirectUri = requestUrl;
            }

            request.getSession().setAttribute("OutOauthState", state);
            String[] params = null;
            if (oauthJson.has("ADDITIONAL_PARAMS")) {
               params = OAuthUtil.getAdditionalParams(oauthJson);
            }

            BaseCredential oauth2Cred = CredentialHandler.getCustomCredential(oauthJson.getJSONObject("CREDENTIAL"));
            AuthRequestIBuilder authRequest = new AuthRequestIBuilder(oauthJson.getString("ENVIRONMENT"), oauth2Cred, params);
            authRequest.setState(state);
            if (redirectUri != null) {
               authRequest.setRedirectUri(redirectUri);
            }

            if (oauthJson.getString("ENVIRONMENT").equals("GoogleCloud")) {
               authRequest.setAdditionalURLParams(new JSONObject().put("access_type", "offline"));
            }

            if (oauthJson.getString("ENVIRONMENT").contains("Azure")) {
               authRequest.setPrompt("select_account");
               authRequest.appendToScope("offline_access");
            }

            response.sendRedirect(authRequest.toString());
         } else if (request.getParameter("code") != null || request.getParameter("error") != null) {
            this.process(request, response);
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occurred at OAuthServlet ", (Throwable)var14);
      }

      return null;
   }

   protected void process(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String uuid = OAuthState.parse(request.getParameter("state")).getParam();
      JSONObject settingStatus = oAuthSettingStatus.get(uuid);
      boolean isRedirectMode = settingStatus.optBoolean("REDIRECT_MODE", false);
      String requestUrl = ProxyUtil.getRequestURL(request).toString();
      String refereUrl = getRefereURL(request);

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         OAuthState oauthSessionState = (OAuthState)request.getSession().getAttribute("OutOauthState");
         String authorizationCode = OAuthUtil.parseCodeResponse(request.getParameterMap(), oauthSessionState);
         JSONObject oauthJson = (JSONObject)CacheHandler.get("OAUTH_MAIL_SETTING_" + uuid);
         String[] params = null;
         if (oauthJson.has("ADDITIONAL_PARAMS")) {
            params = OAuthUtil.getAdditionalParams(oauthJson);
         }

         OAuthGrant oAuthGrant = new OAuthGrant("authorization_code");
         BaseCredential oauth2Cred = CredentialHandler.getCustomCredential(oauthJson.getJSONObject("CREDENTIAL"));
         TokenRequest tokenRequest = new TokenRequest(oauthJson.getString("ENVIRONMENT"), oauth2Cred, oAuthGrant, params);
         tokenRequest.setAdditionalURLParams(new JSONObject().put("code", authorizationCode));
         boolean useRequestUrlAsOAuthRedirectUri = CommonUtil.getProductParamValue("USE_REQUEST_URL_AS_OAUTH_REDIRECT_URI", "false").equals("true");
         if (requestUrl.contains("localhost") || useRequestUrlAsOAuthRedirectUri) {
            tokenRequest.setRedirectUri(requestUrl);
         }

         Token tokens = tokenRequest.getToken();
         oauthJson.put("TOKENS", new JSONObject(tokens));
         oauthJson.put("PERSIST_TOKEN", false);
         JSONObject sendTestMailAndSaveStatus = MailHandler.sendTestMailAndSaveSettings(oauthJson, oauthJson.getJSONObject("QUERY_PARAMS"), rb);
         handleSuccessOrError(sendTestMailAndSaveStatus, settingStatus, isRedirectMode, refereUrl, response);
      } catch (Exception var25) {
         handleSuccessOrError(new JSONObject().put("eSTATUS", var25.getMessage()), settingStatus, isRedirectMode, refereUrl, response);
      }

      response.setContentType("text/html");
      String html = "<script>";
      html = html + "if(window.opener!=null)";
      html = html + "window.close();";
      html = html + "</script>";
      PrintWriter PW = null;

      try {
         PW = response.getWriter();
         PW.write(html);
         PW.close();
      } catch (IOException var23) {
         var23.printStackTrace();
      } finally {
         if (PW != null) {
            PW.close();
         }
      }
   }

   public static void handleSuccessOrError(
      JSONObject mailStatus, JSONObject settingStatus, boolean isRedirectMode, String refereUrl, HttpServletResponse response
   ) throws IOException {
      if (mailStatus.has("sSTATUS")) {
         if (isRedirectMode) {
            String statusMsg = "configStatus=" + mailStatus.getString("sSTATUS");
            response.sendRedirect(refereUrl + statusMsg);
         } else {
            settingStatus.put("STATUS", true);
            settingStatus.put("MESSAGE", mailStatus.getString("sSTATUS"));
         }
      } else {
         String errorMessage = mailStatus.getString("eSTATUS");
         if (errorMessage.contains("invalid_client")) {
            errorMessage = "ads.admin.server_setting.error.invalid_client";
         }

         if (isRedirectMode) {
            String statusMsg = "configError=" + errorMessage;
            response.sendRedirect(refereUrl + statusMsg);
         } else {
            settingStatus.put("STATUS", false);
            settingStatus.put("MESSAGE", errorMessage);
         }
      }
   }

   public static JSONObject getOAuthSettingStatus(String uuid) throws Exception {
      if (oAuthSettingStatus.containsKey(uuid)) {
         return oAuthSettingStatus.get(uuid);
      } else {
         throw new Exception("UUID missing in tracker");
      }
   }

   public static void removeOAuthSettingStatus(String uuid) {
      if (oAuthSettingStatus.containsKey(uuid)) {
         oAuthSettingStatus.remove(uuid);
      }
   }

   public static String getRefereURL(HttpServletRequest request) throws Exception {
      String refereUrl = ProxyUtil.getRequestURL(request).toString().replaceAll("/RestAPI/WC/OAuthSetting", "")
         + ADSObjectBuilder.getInstance().getProductDataProviderImpl().getOAuthRefereURLPath();
      return refereUrl.indexOf("?") != -1 ? refereUrl + "&" : refereUrl + "?";
   }
}
