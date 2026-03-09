package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.adventnet.authentication.PAM;
import com.duosecurity.Client;
import com.duosecurity.Client.Builder;
import com.duosecurity.duoweb.Base64;
import com.duosecurity.duoweb.DuoWeb;
import com.duosecurity.duoweb.DuoWebException;
import com.duosecurity.exception.DuoException;
import com.duosecurity.model.Token;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.net.Proxy.Type;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.logging.Level;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HttpsURLConnection;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Hex;
import org.json.JSONObject;

public class ADSDuoWebAuthenticator extends ADSTwoFactorAuthenticator {
   public boolean authenticate() throws LoginException {
      logger.log(Level.FINE, "ADSDuoWebAuthenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});
      boolean isValidCode = false;

      try {
         String reloadRequest = this.request.getParameter("RELOAD_DUO_REQUEST");
         if (reloadRequest != null && Boolean.valueOf(reloadRequest)) {
            throw new LoginException("ads.login.twofactor.duoweb.reload");
         } else {
            boolean isTFASuccess = this.session.getAttribute("TFA_SUCCESS") != null ? (Boolean)this.session.getAttribute("TFA_SUCCESS") : false;
            if (isTFASuccess) {
               this.session.removeAttribute("TFA_SUCCESS");
               return true;
            } else {
               HttpSession session = this.request.getSession();
               String loginName = this.request.getParameter("j_username");
               String domainName = this.request.getParameter(PAM.DOMAINNAME);
               this.request.setAttribute("loginName", loginName);
               this.request.setAttribute("domainName", domainName);
               Boolean trustedBrowser = Boolean.valueOf(this.request.getParameter("enabledCookie"));
               JSONObject duoProps = (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR");
               JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR");
               Integer duoWebSDKVersion = Integer.parseInt(tfaProp.optString("WEB_SDK_VERSION", "2"));
               if (duoWebSDKVersion == 4) {
                  isValidCode = this.verifyDuoV4Response(this.request, duoProps);
               } else {
                  isValidCode = verifyDuoV2Response(this.request, tfaProp);
               }

               if (isValidCode) {
                  ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_DUO_AUTHENTICATOR", true, new String());
                  if (trustedBrowser) {
                     session.setAttribute(
                        "ADSTFACookie", ADSTwoFactorAuthenticatorUtil.createADSTFACookie(this.request, loginName, domainName, "TFA_DUO_AUTHENTICATOR")
                     );
                  }

                  if (duoWebSDKVersion == 4) {
                     session.removeAttribute("TFA_DUO_AUTHENTICATOR");
                  }

                  return isValidCode;
               } else {
                  String errorMsg = duoWebSDKVersion == 4
                     ? "ads.login.twofactor.duoweb.v4.duo_authentication_failed"
                     : "ads.login.twofactor.duoweb.invalid_secret_key";
                  throw new LoginException(errorMsg);
               }
            }
         }
      } catch (LoginException var12) {
         if (var12.getMessage().startsWith("ads.login.twofactor.duoweb.v4")) {
            throw var12;
         } else if ("ads.login.twofactor.duoweb.reload".equalsIgnoreCase(var12.getMessage())) {
            throw var12;
         } else {
            throw new LoginException("ads.login.twofactor.duoweb.invalid_secret_key");
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
         throw new LoginException("ads.login.twofactor.duoweb.invalid_secret_key");
      }
   }

   @Override
   public JSONObject getEnrollmentDetails(HttpServletRequest request) throws Exception {
      JSONObject details = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR");
         String clientId = tfaProp.optString("I_KEY", null);
         String clientSecret = tfaProp.optString("S_KEY", null);
         String apiHostName = tfaProp.optString("API_HOST_NAME", null);
         String duoUserPattern = tfaProp.optString("DUO_USER_NAME", null);
         String duoAuthApiIkey = tfaProp.optString("AUTH_API_I_KEY", null);
         String duoAuthApiSKey = tfaProp.optString("AUTH_API_S_KEY", null);
         Integer duoWebSDKVersion = Integer.parseInt(tfaProp.optString("WEB_SDK_VERSION", "2"));
         boolean isDuoAuthApiEnrolled = false;
         HttpSession session = request.getSession();
         JSONObject duoProps = session.getAttribute("TFA_DUO_AUTHENTICATOR") != null
            ? (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR")
            : new JSONObject();
         duoProps.put("WEBSDK_VERSION", duoWebSDKVersion);
         details.put("WEBSDK_VERSION", duoWebSDKVersion);
         boolean isSelfEnrollment = false;
         String loginName = null;
         String domainName = null;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject userdetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (!StrUtil.isEmpty(duoAuthApiIkey) && !StrUtil.isEmpty(duoAuthApiSKey)) {
            isDuoAuthApiEnrolled = isDuoAuthApiEnrolled(
               apiHostName, duoAuthApiIkey, duoAuthApiSKey, ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, duoUserPattern)
            );
            isEnrollmentNeeded = isEnrollmentNeeded || !isDuoAuthApiEnrolled;
            duoProps.put("IS_DUO_AUTH_API_ENROLLED", isDuoAuthApiEnrolled);
         }

         if (!isEnrollmentNeeded && !userdetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")) {
            throw new Exception("Invalid Authenticator");
         }

         if (duoWebSDKVersion == 4) {
            Client duoClient = this.getDuoV4Client(request);

            try {
               duoClient.healthCheck();
            } catch (Exception var26) {
               logger.log(Level.SEVERE, "Error while connecting to Duo Client", var26.getMessage());
               throw new Exception("ads.login.twofactor.duoweb.v4.invalid_config");
            }

            String duoSessionState = duoClient.generateState();
            String duoUserName = ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, duoUserPattern);
            String authUrl = duoClient.createAuthUrl(duoUserName, duoSessionState);
            details.put("DUO_V4_REDIRECT_URI", authUrl);
            duoProps.put("DUO_USER_NAME", duoUserName);
            duoProps.put("DUO_SESSION_STATE", duoSessionState);
         } else {
            String key = generateUniqueCode(40, I18N.getInstance().getBundle(request));
            String signRequest = "";
            String signErr = "";
            String oldValidKey = getExistingValidKey(loginName, domainName, "TFA_DUO_AUTHENTICATOR");
            if (!oldValidKey.equalsIgnoreCase("")) {
               key = oldValidKey;
            }

            try {
               isValidDuoWebKey(clientId, clientSecret, apiHostName);
               signRequest = getDuoWebSignedRequest(clientId, clientSecret, key, loginName, domainName);
            } catch (Exception var25) {
               logger.log(Level.SEVERE, "", (Throwable)var25);
               signErr = var25.getMessage();
               signErr = rb.getString("ads.login.twofactor.duoweb_invalid_config");
            }

            details.put("SIGN_REQUEST", signRequest);
            details.put("SIGN_ERROR", signErr);
            details.put("API_HOST_NAME", apiHostName);
            putKey(loginName, domainName, key, new String(), "TFA_DUO_AUTHENTICATOR");
         }

         session.setAttribute("TFA_DUO_AUTHENTICATOR", duoProps);
      } catch (Exception var27) {
         logger.log(Level.SEVERE, "", (Throwable)var27);
         if (var27.getMessage().equalsIgnoreCase("ads.admin.logon_settings.tfa_settings.duo.https_not_enabled_api_error_text")
            || var27.getMessage().equalsIgnoreCase("ads.login.twofactor.duoweb.v4.invalid_config")) {
            details.put("DUOV4_ERROR", var27.getMessage());
         } else if (var27.getMessage().equalsIgnoreCase("ads.login.twofactor.duoweb.v4.invalid_access_url")) {
            details.put("DUOV4_ERROR", var27.getMessage());
            details.put("PRODUCT_NAME", CommonUtil.getProductName());
         }
      }

      return details;
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      HttpSession session = request.getSession();
      JSONObject json = new JSONObject();
      Boolean isValidCode = Boolean.FALSE;
      Boolean isAdmin = Boolean.FALSE;
      String statusMessage = null;
      Boolean isHttpEnabledForDuoV4 = false;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject duoProps = session.getAttribute("TFA_DUO_AUTHENTICATOR") != null
         ? (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR")
         : new JSONObject();

      try {
         String loginName = null;
         String domainName = null;
         boolean isSelfEnrollment = false;
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         JSONObject userdetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (duoProps.has("IS_DUO_AUTH_API_ENROLLED")) {
            isEnrollmentNeeded = isEnrollmentNeeded || !duoProps.optBoolean("IS_DUO_AUTH_API_ENROLLED");
         }

         if (!isEnrollmentNeeded && !userdetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")) {
            throw new Exception("Invalid Authenticator");
         }

         if (request.getSession().getAttribute("isAdmin") != null && (Boolean)request.getSession().getAttribute("isAdmin")) {
            isAdmin = Boolean.TRUE;
         }

         isHttpEnabledForDuoV4 = isAdmin && session.getAttribute("IS_HTTP_ENABLED_FOR_DUOV4") != null;
         session.removeAttribute("IS_HTTP_ENABLED_FOR_DUOV4");
         if (isSkipped(loginName, domainName, modeDetails, isAdmin) || isHttpEnabledForDuoV4) {
            session.setAttribute("TFA_SUCCESS", true);
            json.put("IS_VALID", Boolean.TRUE);
            return json;
         }

         Boolean trustedBrowser = Boolean.valueOf(request.getParameter("enabledCookie"));
         request.setAttribute("loginName", loginName);
         request.setAttribute("domainName", domainName);
         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR");
         Integer duoWebSDKVersion = Integer.parseInt(tfaProp.optString("WEB_SDK_VERSION", "2"));
         if (duoWebSDKVersion == 4) {
            isValidCode = this.verifyDuoV4Response(request, duoProps);
         } else {
            isValidCode = verifyDuoV2Response(request, tfaProp);
         }

         if (isValidCode) {
            statusMessage = "ads.login.twofactor.two_factor_enrollment_success";
            if (isSelfEnrollment) {
               ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
            }

            session.setAttribute("TFA_SUCCESS", true);
            if (isEnrollmentNeeded) {
               ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_DUO_AUTHENTICATOR", true, new String());
            }

            if (trustedBrowser) {
               ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_DUO_AUTHENTICATOR");
            }

            updateTwoFactorAudit(request, loginName, domainName, "TFA_DUO_AUTHENTICATOR", isValidCode, statusMessage);
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, "", (Throwable)var20);
         json.put("ERROR_MESSAGE", var20.getMessage());
      }

      json.put("STATUS_MSG", statusMessage);
      json.put("IS_VALID", isValidCode);
      return json;
   }

   public static boolean isValidDuoWebKey(String ikey, String skey, String apiHostName) throws Exception {
      String akey = StrUtil.generateUniqueCode(40, StringUtil.SecureRandomDRBGType.CTR_DRBG);
      getDuoWebSignedRequest(ikey, skey, akey, "abcd", "abcd");

      try {
         String apiKeyCheckUri = "/auth/v2/check";
         HashMap apiResponse = sendDuoAPIRequest(apiHostName, ikey, skey, apiKeyCheckUri, null, "GET");
         if (!apiResponse.containsKey("ERROR") && (Integer)apiResponse.get("RESPONSE_CODE") == 200) {
            return true;
         } else {
            String errorMsg = (String)apiResponse.get("ERROR");
            if (errorMsg != null) {
               throw new Exception(errorMsg);
            } else {
               return false;
            }
         }
      } catch (Exception var7) {
         throw var7;
      }
   }

   public static String getDuoWebSignedRequest(String ikey, String skey, String akey, String loginName, String domainName) throws Exception {
      String signErr = "";
      JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR");
      String duoUserPattern = tfaProp.optString("DUO_USER_NAME", null);
      String duoUserName = ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, duoUserPattern);
      String signRequest = DuoWeb.signRequest(ikey, skey, akey, duoUserName);
      if ("ERR|The username passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "ads.login.twofactor.duoweb_not_configured";
      } else if ("ERR|The Duo integration key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "ads.login.twofactor.duoweb_ikey_error";
      } else if ("ERR|The Duo secret key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "ads.login.twofactor.duoweb_skey_error";
      } else if ("ERR|The application secret key passed to sign_request() must be at least 40 characters.".equals(signRequest)) {
         signErr = "ads.login.twofactor.duoweb_akey_error";
      } else if ("ERR|An unknown error has occurred.".equals(signRequest)) {
         signErr = "ads.login.twofactor.duoweb_unknown_error";
      }

      if (!"".equals(signErr)) {
         throw new Exception(signErr);
      } else {
         return signRequest;
      }
   }

   public static String generateUniqueCode(int len, ADSResourceBundle rb) throws Exception {
      String chars = rb.getString("ads.common.unique.code");
      return generateUniqueCode(len, chars);
   }

   public static String generateUniqueCode(int len, String chars) {
      SecureRandom r = new SecureRandom();
      chars = chars.trim();
      char[] buf = new char[len];

      for (int i = 0; i < buf.length; i++) {
         buf[i] = chars.charAt(r.nextInt(chars.length()));
      }

      return new String(buf);
   }

   public static Boolean verifyDuoV2Response(HttpServletRequest request, JSONObject duoAuthProp) throws LoginException {
      Boolean isValidCode = Boolean.FALSE;
      String loginName = (String)request.getAttribute("loginName");
      String domainName = (String)request.getAttribute("domainName");
      String sig_reponse = request.getParameter("sig_response");

      try {
         String iKey = (String)duoAuthProp.get("I_KEY");
         String sKey = (String)duoAuthProp.get("S_KEY");
         JSONObject aKeyJSON = getKey(loginName, domainName);
         String aKey = (String)aKeyJSON.get("KEY");
         if (isValidKey(loginName, domainName, aKey)) {
            try {
               DuoWeb.verifyResponse(iKey, sKey, aKey, sig_reponse);
               isValidCode = Boolean.TRUE;
            } catch (DuoWebException var11) {
               throw new LoginException(var11.getMessage());
            } catch (NoSuchAlgorithmException var12) {
               throw new LoginException(var12.getMessage());
            } catch (InvalidKeyException var13) {
               throw new LoginException(var13.getMessage());
            } catch (IOException var14) {
               throw new LoginException(var14.getMessage());
            }
         }

         return isValidCode;
      } catch (Exception var15) {
         logger.log(Level.INFO, "", (Throwable)var15);
         throw new LoginException(var15.getMessage());
      }
   }

   private Boolean verifyDuoV4Response(HttpServletRequest request, JSONObject duoProps) throws Exception {
      try {
         String duoUserName = duoProps.optString("DUO_USER_NAME");
         String duoCode = duoProps.optString("DUO_CODE");
         String duoReceivedSessionState = duoProps.optString("DUO_SESSION_STATE_RECEIVED");
         String duoSessionState = duoProps.optString("DUO_SESSION_STATE");
         if (!StrUtil.isEmpty(duoReceivedSessionState) && !StrUtil.isEmpty(duoSessionState) && duoReceivedSessionState.equals(duoSessionState)) {
            Client duoClient = this.getDuoV4Client(request);
            Token token = duoClient.exchangeAuthorizationCodeFor2FAResult(duoCode, duoUserName);
            if (token != null && token.getAuth_result() != null && "ALLOW".equalsIgnoreCase(token.getAuth_result().getStatus())) {
               return true;
            } else {
               logger.log(Level.SEVERE, "Error in fetching Token details from Duo Security");
               return false;
            }
         } else {
            logger.log(Level.SEVERE, "Session Mismatched");
            throw new LoginException("ads.login.twofactor.duoweb.v4.session_mismatched");
         }
      } catch (DuoException var9) {
         logger.log(Level.SEVERE, "Authentication Failed", (Throwable)var9);
         throw new LoginException("ads.login.twofactor.duoweb.v4.duo_authentication_failed");
      }
   }

   private Client getDuoV4Client(HttpServletRequest request) throws LoginException {
      try {
         JSONObject tfaProp = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR");
         String clientId = tfaProp.optString("I_KEY", null);
         String clientSecret = tfaProp.optString("S_KEY", null);
         String apiHostName = tfaProp.optString("API_HOST_NAME", null);
         Integer duoWebSDKVersion = Integer.parseInt(tfaProp.optString("WEB_SDK_VERSION", "2"));
         if (duoWebSDKVersion != 4) {
            throw new LoginException("ads.login.twofactor.duoweb_unknown_error");
         } else {
            String redirectUrl = ProxyUtil.getRequestURL(request).toString();
            if (request.getContextPath() != null) {
               String noContextURI = request.getRequestURI().replaceFirst(request.getContextPath(), "");
               redirectUrl = redirectUrl.replace(noContextURI, "");
            } else {
               redirectUrl = redirectUrl.replace(request.getRequestURI(), "");
            }

            redirectUrl = redirectUrl + "/" + "DuoCallback";
            if (!redirectUrl.startsWith("https")) {
               throw new LoginException("ads.admin.logon_settings.tfa_settings.duo.https_not_enabled_api_error_text");
            } else {
               URI uri = new URI(redirectUrl);
               String hostName = uri.getHost();
               if (ConnectionUtil.isValidIP(hostName)) {
                  throw new LoginException("ads.login.twofactor.duoweb.v4.invalid_access_url");
               } else {
                  return new Builder(clientId, clientSecret, apiHostName, redirectUrl).build();
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error in Creating Duo Client", var11.getMessage());
         throw new LoginException(var11.getMessage());
      }
   }

   public void checkDuoV4Status(HttpServletRequest request, JSONObject duoV4Status) throws Exception {
      HttpSession session = request.getSession();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject duoProps = (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR");
      String loginName = null;
      String domainName = null;
      if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
         Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         loginName = prop.getProperty("NAME");
         domainName = prop.getProperty("DOMAINNAME");
      } else {
         loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
         domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
      }

      if (loginName != null && domainName != null) {
         if (duoProps != null) {
            Boolean isDuoCallbackReceived = duoProps.optBoolean("IS_DUO_CALLBACK_RECEIVED");
            if (isDuoCallbackReceived) {
               duoV4Status.put("STATUS", 1);
            } else {
               duoV4Status.put("STATUS", 2);
            }
         } else {
            duoV4Status.put("STATUS", 0);
            duoV4Status.put("STATUS_MSG", rb.getString("ads.statuscode.displaytext.invalidparams"));
         }
      } else {
         throw new Exception("ads.restapi.error.tech_mgmt.user_not_authorized");
      }
   }

   public Boolean clearDuoV4State(HttpServletRequest request) throws Exception {
      String loginName = null;
      String domainName = null;
      HttpSession session = request.getSession();
      JSONObject duoProps = (JSONObject)session.getAttribute("TFA_DUO_AUTHENTICATOR");
      if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
         Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         loginName = prop.getProperty("NAME");
         domainName = prop.getProperty("DOMAINNAME");
      } else {
         loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
         domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
      }

      if (loginName == null || domainName == null) {
         throw new Exception("ads.restapi.error.tech_mgmt.user_not_authorized");
      } else if (duoProps != null) {
         duoProps.remove("IS_DUO_CALLBACK_RECEIVED");
         duoProps.remove("STATUS");
         return true;
      } else {
         return false;
      }
   }

   private static String getHmacSHA1Hash(String message, String secretKey) throws Exception {
      Mac sha1HMAC;
      try {
         sha1HMAC = Mac.getInstance("HmacSHA1");
      } catch (NoSuchAlgorithmException var4) {
         sha1HMAC = Mac.getInstance("HMAC-SHA-1");
      }

      SecretKeySpec sKeySpec = new SecretKeySpec(secretKey.getBytes(), "RAW");
      sha1HMAC.init(sKeySpec);
      return Hex.encodeHexString(sha1HMAC.doFinal(message.getBytes()));
   }

   public static void verifyDuoV4Params(String clientId, String clientSecret, String apiHostName) throws Exception {
      try {
         Client duoClient = new Client(clientId, clientSecret, apiHostName, CommonUtil.getProductAccessUrl());
         duoClient.healthCheck();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Error while connecting to Duo Client", var4.getMessage());
         if (var4.getMessage().equals("Invalid client id")) {
            throw new Exception("ads.login.twofactor.duoweb.v4.invalid_client_id");
         } else if (var4.getMessage().equals("Invalid client secret")) {
            throw new Exception("ads.login.twofactor.duoweb.v4.invalid_client_secret");
         } else {
            throw new Exception("ads.login.twofactor.duoweb.v4.invalid_config");
         }
      }
   }

   private static boolean isDuoAuthApiEnrolled(String apiHostName, String ikey, String skey, final String duoUserName) throws Exception {
      boolean isEnrolled = false;

      try {
         String preAuthApiUri = "/auth/v2/preauth";
         HashMap<String, String> authParams = new HashMap<String, String>() {
            {
               this.put("username", duoUserName);
            }
         };
         HashMap apiResponse = sendDuoAPIRequest(apiHostName, ikey, skey, preAuthApiUri, authParams, "POST");
         if (!apiResponse.containsKey("ERROR") && (Integer)apiResponse.get("RESPONSE_CODE") == 200 && apiResponse.containsKey("RESPONSE_TEXT")) {
            JSONObject preAuthResponse = new JSONObject((String)apiResponse.get("RESPONSE_TEXT"));
            if ("OK".equals(preAuthResponse.optString("stat", null))) {
               String preAuthResult = preAuthResponse.getJSONObject("response").optString("result", null);
               isEnrolled = !"enroll".equals(preAuthResult);
            }
         }

         String errorMsg = (String)apiResponse.get("ERROR");
         if (errorMsg != null) {
            throw new Exception(errorMsg);
         } else {
            return isEnrolled;
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isDuoAuthApiEnrolled : Exception - ", (Throwable)var10);
         throw new Exception(var10);
      }
   }

   public static HashMap sendDuoAPIRequest(String apiHostName, String ikey, String skey, String apiUri, HashMap apiParamsMap, String apiReqMethod) throws Exception {
      HashMap responseMap = new HashMap();
      DataOutputStream dos = null;
      BufferedReader in = null;
      int responseCode = -1;

      try {
         String apiParamsString = getDuoApiQueryString(apiParamsMap);
         if ("GET".equals(apiReqMethod) && !StrUtil.isEmpty(apiParamsString)) {
            apiUri = apiUri + "?" + apiParamsString;
         }

         String apiUrl = new String("https://" + apiHostName + apiUri);
         URL obj = new URL(apiUrl);
         HttpsURLConnection con = null;
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         if (proxySettings != null && proxySettings.length() > 0) {
            Proxy proxy = new Proxy(
               Type.HTTP, new InetSocketAddress((String)proxySettings.get("SERVER_NAME"), Integer.parseInt((String)proxySettings.get("PORT")))
            );
            con = (HttpsURLConnection)obj.openConnection(proxy);
            if (proxySettings.has("USER_NAME")) {
               String encodedUserPwd = MimeUtility.encodeText((String)proxySettings.get("USER_NAME") + ":" + (String)proxySettings.get("PASSWORD"));
               con.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
            }
         } else {
            con = (HttpsURLConnection)obj.openConnection();
         }

         con.setRequestMethod(apiReqMethod);
         con.setRequestProperty("Host", apiHostName);
         SimpleDateFormat RFC_2822_DATE_FORMAT = new SimpleDateFormat("EEE', 'dd' 'MMM' 'yyyy' 'HH:mm:ss' 'Z", Locale.US);
         String date = RFC_2822_DATE_FORMAT.format(new Date());
         con.setRequestProperty("Date", date);
         StringBuilder canonRequest = new StringBuilder(date);
         canonRequest.append("\n");
         canonRequest.append(apiReqMethod);
         canonRequest.append("\n");
         canonRequest.append(apiHostName.toLowerCase());
         canonRequest.append("\n");
         canonRequest.append(apiUri);
         canonRequest.append("\n");
         if (!StrUtil.isEmpty(apiParamsString)) {
            canonRequest.append(apiParamsString);
         }

         String sig = getHmacSHA1Hash(canonRequest.toString(), skey);
         String auth = ikey + ":" + sig;
         String header = "Basic " + Base64.encodeBytes(auth.getBytes());
         con.setRequestProperty("Authorization", header);
         if ("POST".equals(apiReqMethod) && !StrUtil.isEmpty(apiParamsString)) {
            con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            con.setRequestProperty("Content-Length", Integer.toString(apiParamsString.getBytes("UTF-8").length));
            con.setDoOutput(true);
            dos = new DataOutputStream(con.getOutputStream());
            dos.writeBytes(apiParamsString);
            dos.flush();
         }

         responseCode = con.getResponseCode();
         in = new BufferedReader(new InputStreamReader(con.getInputStream()));
         StringBuilder response = new StringBuilder();

         String inputLine;
         while ((inputLine = in.readLine()) != null) {
            response.append(inputLine);
         }

         responseMap.put("RESPONSE_TEXT", response.toString());
      } catch (ConnectException var28) {
         logger.log(Level.SEVERE, "ADSDUOAuthenticator :: sendDuoAPIRequest : Exception - ", (Throwable)var28);
         responseMap.put("ERROR", "ads.login.twofactor.duoweb_connection_timed_out");
      } catch (FileNotFoundException | UnknownHostException var29) {
         logger.log(Level.SEVERE, "ADSDUOAuthenticator :: sendDuoAPIRequest : Exception - ", (Throwable)var29);
         responseMap.put("ERROR", "ads.login.twofactor.duoweb_akey_error");
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception while receiving the response from Duo's Auth API: " + var30.getMessage());
         if (responseCode == 401 || responseCode == 403) {
            responseMap.put("ERROR", "ads.login.twofactor.duoweb_skey_error");
         } else if (responseCode <= 0) {
            responseMap.put("ERROR", "ads.login.twofactor.duoweb_akey_error");
         } else {
            responseMap.put("ERROR", var30.getMessage());
         }
      } finally {
         if (dos != null) {
            dos.close();
         }

         if (in != null) {
            in.close();
         }

         responseMap.put("RESPONSE_CODE", responseCode);
      }

      return responseMap;
   }

   private static String getDuoApiQueryString(HashMap requestDataParams) {
      TreeMap<String, ?> sortedParams = new TreeMap<>();
      StringBuilder paramBuilder = new StringBuilder();
      if (requestDataParams != null && !requestDataParams.isEmpty()) {
         try {
            sortedParams.putAll(requestDataParams);

            for (Entry<String, ?> entry : sortedParams.entrySet()) {
               String key = entry.getKey();
               String value = entry.getValue().toString();
               key = URLEncoder.encode(key, "UTF-8").replace("+", "%20").replace("*", "%2A").replace("%7E", "~");
               value = URLEncoder.encode(value, "UTF-8").replace("+", "%20").replace("*", "%2A").replace("%7E", "~");
               paramBuilder.append(key);
               paramBuilder.append("=");
               paramBuilder.append(value);
               paramBuilder.append("&");
            }

            paramBuilder.deleteCharAt(paramBuilder.length() - 1);
         } catch (Exception var7) {
            logger.log(Level.SEVERE, "ADSDUOAuthenticator :: getDuoApiQueryString : Exception - ", (Throwable)var7);
            return null;
         }
      }

      return paramBuilder.toString();
   }
}
