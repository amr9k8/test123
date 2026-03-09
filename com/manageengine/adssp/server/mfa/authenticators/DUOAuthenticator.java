package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.duosecurity.Client;
import com.duosecurity.Client.Builder;
import com.duosecurity.duoweb.Base64;
import com.duosecurity.duoweb.DuoWeb;
import com.duosecurity.duoweb.DuoWebException;
import com.duosecurity.model.Token;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketException;
import java.net.URI;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class DUOAuthenticator implements MultiFactAuthenticatorInterface {
   public static final int TFA_DUOWEB_AKEY_LEN = 40;
   public static final String TFA_DUOWEB_ERR_USER = "adssp.login.tfa.tfa_not_configured";
   public static final String TFA_DUOWEB_ERR_IKEY = "adssp.login.tfa.duoweb_ikey_error";
   public static final String TFA_DUOWEB_ERR_SKEY = "adssp.login.tfa.duoweb_skey_error";
   public static final String TFA_DUOWEB_ERR_AKEY = "adssp.login.tfa.duoweb_akey_error";
   public static final String TFA_DUOWEB_ERR_UNKNOWN = "adssp.login.tfa.duoweb_unknown_error";
   public static final String DUO_CONFIG_TABLE = "SSPDuoConfiguration";
   public static final String WEB_SDK_VERSION = "WEB_SDK_VERSION";
   public static final String I_KEY = "I_KEY";
   public static final String S_KEY = "S_KEY";
   public static final String I_KEY_AUTHAPI = "I_KEY_AUTHAPI";
   public static final String S_KEY_AUTHAPI = "S_KEY_AUTHAPI";
   public static final String I_KEY_DMP = "I_KEY_DMP";
   public static final String S_KEY_DMP = "S_KEY_DMP";
   public static final String API_HOST_NAME = "API_HOST_NAME";
   private static final String IS_DEFAULT = "IS_DEFAULT";
   private static final String DUO_CALLBACK_URI = "DuoCallback";
   private static final String ALLOW = "ALLOW";
   public static final String[] SUPPORTED_DUO_USER_PREFIX_SUFIX = new String[]{
      "%domainDNSName%", "%domainFlatName%", "%emailId%", "%%", "%userName%", "%userPrincipalName%"
   };
   public static final String[] SUPPORTED_DUO_USER_PREFIX_SUFIX_LABEL = new String[]{
      "domain_dns_name", "domain_flat_name", "emailId", "EMPTY", "user_name", "userPrincipalName"
   };
   public static final String SUPPORTED_DUO_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String SUPPORTED_DUO_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";
   private static Logger logger = Logger.getLogger(DUOAuthenticator.class.getName());

   public static JSONObject getServerProps(Long policyId) {
      JSONObject duoProps = new JSONObject();

      try {
         duoProps = MFAConfigurationHandler.getServerProps(MFAConfigurationHandler.DUO_VERIFICATION_ID, policyId, "SSPDuoConfiguration");
         if (duoProps.has("S_KEY")) {
            duoProps.put("S_KEY", CryptoUtil.decrypt(duoProps.optString("S_KEY", null)));
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: getServerProps : Exception - ", (Throwable)var3);
      }

      return duoProps;
   }

   public static boolean setServerProps(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      Integer duoWebSDKVersion = requestObject.optInt("WEB_SDK_VERSION", 2);
      String ikeyWebSdk = requestObject.optString("I_KEY", null);
      String skeyWebSdk = requestObject.optString("S_KEY", null);
      String apiHostName = requestObject.optString("API_HOST_NAME", null);
      String ikeyAuthApi = requestObject.optString("I_KEY_AUTHAPI");
      String skeyAuthApi = requestObject.optString("S_KEY_AUTHAPI");
      String ikeyDmp = requestObject.optString("I_KEY_DMP");
      String skeyDmp = requestObject.optString("S_KEY_DMP");

      try {
         Client duoClient = getDuoV4Client(AccessURLHandler.getCustomAccessUrl(), ikeyWebSdk, skeyWebSdk, apiHostName, null);
         duoClient.healthCheck();
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: setServerProps :: Exception - ", (Throwable)var19);
         if (duoWebSDKVersion == 4) {
            throw new Exception("adssp.login.tfa.duoweb_websdk_v4_invalid_key");
         }

         throw new Exception("adssp.login.tfa.duoweb_invalid_key");
      }

      if (!StringUtil.isEmpty(ikeyAuthApi) && !StringUtil.isEmpty(skeyAuthApi)) {
         if (ikeyAuthApi.equals(ikeyWebSdk)) {
            if (duoWebSDKVersion == 4) {
               throw new Exception("adssp.login.tfa.duoweb_websdk_v4_authapi_duplicate_ikey");
            }

            throw new Exception("adssp.login.tfa.duoweb_authapi_duplicate_ikey");
         }

         isValidDuoAuthAPIKeys(ikeyAuthApi, skeyAuthApi, apiHostName, true);
      } else {
         requestObject.put("I_KEY_AUTHAPI", "");
         requestObject.put("S_KEY_AUTHAPI", "");
      }

      if (!StringUtil.isEmpty(ikeyDmp) && !StringUtil.isEmpty(skeyDmp)) {
         if (ikeyDmp.equals(ikeyWebSdk) || ikeyDmp.equals(ikeyAuthApi)) {
            throw new Exception("adssp.login.tfa.duoweb_dmp_duplicate_ikey");
         }

         boolean isValid;
         try {
            isValid = isValidDuoApiKey(ikeyDmp, skeyDmp, apiHostName);
         } catch (Exception var18) {
            if ("adssp.login.tfa.duoweb_ikey_error".equals(var18.getMessage())) {
               throw new Exception("adssp.login.tfa.duoweb_dmp_ikey_error");
            }

            if ("adssp.login.tfa.duoweb_skey_error".equals(var18.getMessage())) {
               throw new Exception("adssp.login.tfa.duoweb_dmp_skey_error");
            }

            throw var18;
         }

         if (!isValid) {
            throw new Exception("adssp.login.tfa.duoweb_invalid_key");
         }
      } else {
         requestObject.put("I_KEY_DMP", "");
         requestObject.put("S_KEY_DMP", "");
      }

      String duoUserNamePrefix = requestObject.optString("DUO_USER_PREFIX");
      String duoUserNameSufix = requestObject.optString("DUO_USER_SUFIX");
      List<String> allowedUserNameValues = new ArrayList<>(Arrays.asList(SUPPORTED_DUO_USER_PREFIX_SUFIX));
      JSONArray customFields = ReportAttributeHandler.getInstance().getFieldList();

      for (int i = 0; i < customFields.length(); i++) {
         JSONObject prop = customFields.getJSONObject(i);
         allowedUserNameValues.add("%" + prop.optString("LDAP_NAME", null) + "%");
      }

      if (allowedUserNameValues.contains(duoUserNamePrefix) && allowedUserNameValues.contains(duoUserNameSufix)) {
         requestObject.put("S_KEY", CryptoUtil.encrypt(skeyWebSdk));
         return MFAConfigurationHandler.setServerDetails(MFAConfigurationHandler.DUO_VERIFICATION_ID, policyId, configId, "SSPDuoConfiguration", requestObject);
      } else {
         throw new Exception("adssp.common.text.failure");
      }
   }

   public static boolean isAuthAPIConfigured(Long policyId) {
      try {
         JSONObject duoProps = MFAConfigurationHandler.getServerProps(MFAConfigurationHandler.DUO_VERIFICATION_ID, policyId, "SSPDuoConfiguration");
         if (duoProps != null && !StringUtil.isEmpty(duoProps.optString("I_KEY_AUTHAPI")) && !StringUtil.isEmpty(duoProps.optString("S_KEY_AUTHAPI"))) {
            return true;
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isAuthAPIConfigured : Exception - ", (Throwable)var2);
      }

      return false;
   }

   public static String generateAKEYforDuo() {
      return StringUtil.generateUniqueCode(40, ResourceBundleMgr.getInstance().getBundle());
   }

   public static String getDuoWebSignedRequest(String ikey, String skey, String akey, String duoUserName) throws Exception {
      String signErr = "";
      String signRequest = DuoWeb.signRequest(ikey, skey, akey, duoUserName);
      if ("ERR|The username passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.tfa_not_configured";
      } else if ("ERR|The Duo integration key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_ikey_error";
      } else if ("ERR|The Duo secret key passed to sign_request() is invalid.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_skey_error";
      } else if ("ERR|The application secret key passed to sign_request() must be at least 40 characters.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_akey_error";
      } else if ("ERR|An unknown error has occurred.".equals(signRequest)) {
         signErr = "adssp.login.tfa.duoweb_unknown_error";
      }

      if (!"".equals(signErr)) {
         throw new Exception(signErr);
      } else {
         return signRequest;
      }
   }

   private static boolean isValidDuoApiKey(String ikey, String skey, String apiHostName) throws Exception {
      String akey = StringUtil.generateUniqueCode(40, ResourceBundleMgr.getInstance().getBundle());
      getDuoWebSignedRequest(ikey, skey, akey, "abcd");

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

   public static boolean isDuoAuthApiEnrolled(String loginName, String domainName, Long policyId, Boolean isDuoUserExist) {
      try {
         if (policyId != null && !StringUtil.isEmpty(loginName) && !StringUtil.isEmpty(domainName)) {
            JSONObject serverSettings = getServerProps(policyId);
            String ikey = serverSettings.optString("I_KEY_AUTHAPI");
            String skey = serverSettings.optString("S_KEY_AUTHAPI");
            String apiHostName = serverSettings.optString("API_HOST_NAME", null);
            String userName = serverSettings.optString("USER_NAME");
            Long loginId = UserUtil.getLoginId(loginName, domainName);
            if (loginId != null & !StringUtil.isEmpty(ikey) && !StringUtil.isEmpty(skey) && !StringUtil.isEmpty(apiHostName)) {
               DomainUtil.getDomainData(domainName, "DOMAIN_DNS_NAME");
               if (isDuoUserExist == null) {
                  Criteria criteria = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
                  DataObject dataObject = CommonUtil.getPersistence().get("SSPDuoAuthenticator", criteria);
                  isDuoUserExist = !dataObject.isEmpty();
               }

               if (!isValidDuoAuthAPIKeys(ikey, skey, apiHostName, false)) {
                  return isDuoUserExist;
               }

               if (isDuoAuthApiEnrolled(apiHostName, ikey, skey, getUserName(userName, domainName, loginName))) {
                  if (!isDuoUserExist) {
                     register(loginId);
                  }

                  return true;
               }

               if (isDuoUserExist) {
                  remove(loginId);
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isDuoAuthApiEnrolled : Exception - ", (Throwable)var12);
      }

      return false;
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
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isDuoAuthApiEnrolled : Exception - ", (Throwable)var10);
      }

      return isEnrolled;
   }

   public static String verifyDuoResponse(String sigResponse, String ikey, String skey, String akey) throws LoginException {
      String authUser = "";

      try {
         if (sigResponse != null) {
            authUser = DuoWeb.verifyResponse(ikey, skey, akey, sigResponse);
         }
      } catch (NoSuchAlgorithmException | InvalidKeyException | IOException | DuoWebException var6) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: verifyDuoResponse : Exception - ", (Throwable)var6);
         throw new LoginException(var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: verifyDuoResponse : Exception - ", (Throwable)var7);
      }

      return authUser;
   }

   public static boolean remove(Long loginId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         CommonUtil.getPersistenceLite().delete(c);
         return true;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: remove : Exception - ", (Throwable)var2);
         return false;
      }
   }

   public static void register(Long loginId) {
      try {
         Long time = System.currentTimeMillis();
         Criteria c = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPDuoAuthenticator", c);
         Row row = obj.getRow("SSPDuoAuthenticator", c);
         if (row == null) {
            row = new Row("SSPDuoAuthenticator");
            row.set("ENROLLED_TIME", time);
            row.set("USER_LOGIN_ID", loginId);
            obj.addRow(row);
         } else {
            row.set("MODIFIED_TIME", time);
            obj.updateRow(row);
         }

         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: register : Exception - ", (Throwable)var5);
      }
   }

   public void validate(String ikey, String skey, String akey, String sigResponse, JSONObject responseObject) throws Exception {
      String status = "success";
      String message = "adssp.common.text.success";

      try {
         if (verifyDuoResponse(sigResponse, ikey, skey, akey).length() == 0) {
            status = "failure";
            message = "Invalid Username";
         }
      } catch (Exception var9) {
         status = "error";
         message = var9.getMessage();
         logger.log(Level.SEVERE, "DUOAuthenticator :: validate : Exception - ", (Throwable)var9);
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message == null ? "Invalid Response" : message);
   }

   public void loadDeviceManagementPortal(HttpSession session, Long policyId, String domainName, String loginName, JSONObject responseObject) throws Exception {
      JSONObject serverSettings = getServerProps(policyId);
      String akey = session.getAttribute("DUO_A_KEY") != null ? session.getAttribute("DUO_A_KEY").toString() : generateAKEYforDuo();
      String apiHostName = serverSettings.optString("API_HOST_NAME", null);
      String userName = serverSettings.optString("USER_NAME");
      String ikey;
      String skey;
      if (serverSettings.optString("I_KEY_DMP") != null && !"".equals(serverSettings.opt("S_KEY_DMP"))) {
         ikey = serverSettings.getString("I_KEY_DMP");
         skey = serverSettings.getString("S_KEY_DMP");
      } else {
         ikey = serverSettings.getString("I_KEY");
         skey = serverSettings.getString("S_KEY");
      }

      this.load(session, ikey, skey, akey, apiHostName, userName, domainName, loginName, responseObject);
   }

   public void load(HttpSession session, Long policyId, String domainName, String loginName, JSONObject responseObject) throws Exception {
      JSONObject serverSettings = getServerProps(policyId);
      String ikey = serverSettings.optString("I_KEY", null);
      String skey = serverSettings.optString("S_KEY", null);
      String akey = session.getAttribute("DUO_A_KEY") != null ? session.getAttribute("DUO_A_KEY").toString() : generateAKEYforDuo();
      String apiHostName = serverSettings.optString("API_HOST_NAME", null);
      String ikeyAuthApi = serverSettings.optString("I_KEY_AUTHAPI");
      String skeyAuthApi = serverSettings.optString("S_KEY_AUTHAPI");
      String userName = serverSettings.optString("USER_NAME");
      if (!StringUtil.isEmpty(ikeyAuthApi) && !StringUtil.isEmpty(skeyAuthApi) && !isValidDuoApiKey(ikeyAuthApi, skeyAuthApi, apiHostName)) {
         throw new Exception("adssp.login.tfa.duoweb_invalid_config");
      } else {
         this.load(session, ikey, skey, akey, apiHostName, userName, domainName, loginName, responseObject);
      }
   }

   public void load(
      HttpSession session,
      String ikey,
      String skey,
      String akey,
      String apiHostName,
      String userName,
      String domainName,
      String loginName,
      JSONObject responseObject
   ) throws Exception {
      try {
         if (!isValidDuoApiKey(ikey, skey, apiHostName)) {
            throw new Exception("adssp.login.tfa.duoweb_invalid_key");
         }

         String signRequest = getDuoWebSignedRequest(ikey, skey, akey, getUserName(userName, domainName, loginName));
         session.setAttribute("DUO_A_KEY", akey);
         responseObject.put("SIG_REQUEST", signRequest);
      } catch (Exception var13) {
         String signErr = var13.getMessage();
         if ("adssp.login.tfa.duoweb_ikey_error".equals(signErr)
            || "adssp.login.tfa.duoweb_skey_error".equals(signErr)
            || "adssp.login.tfa.duoweb_akey_error".equals(signErr)
            || "adssp.login.tfa.duoweb_invalid_key".equals(signErr)) {
            signErr = "adssp.login.tfa.duoweb_invalid_key";
         }

         responseObject.put(signErr.equalsIgnoreCase("adssp.login.tfa.duoweb_username_error") ? "AUTH_ERROR_MESSAGE" : "eSTATUS", signErr);
      }

      responseObject.put("API_HOST_NAME", apiHostName);
   }

   public static Long getEnrolledTime(Long loginId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPDuoAuthenticator", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPDuoAuthenticator");
            if (row.get("MODIFIED_TIME") != null && !row.get("MODIFIED_TIME").equals(new Long(0L))) {
               return (Long)row.get("MODIFIED_TIME");
            }

            return (Long)row.get("ENROLLED_TIME");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: getEnrolledTime : Exception - ", (Throwable)var4);
      }

      return 0L;
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPDuoAuthenticator", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPDuoAuthenticator", criteria);
         Boolean isDuoUserExist = !dataObject.isEmpty();
         JSONObject serverSettings = getServerProps(policyId);
         String ikey = serverSettings.optString("I_KEY_AUTHAPI");
         String skey = serverSettings.optString("S_KEY_AUTHAPI");
         String apiHostName = serverSettings.optString("API_HOST_NAME");
         String userName = serverSettings.optString("USER_NAME");
         if (!StringUtil.isEmpty(ikey)
            && !StringUtil.isEmpty(skey)
            && !StringUtil.isEmpty(apiHostName)
            && !StringUtil.isEmpty(loginName)
            && !StringUtil.isEmpty(domainName)
            && isValidDuoAuthAPIKeys(ikey, skey, apiHostName, false)) {
            if (CommonUtil.isADDomain(domainName)) {
               DomainUtil.getDomainData(domainName, "DOMAIN_DNS_NAME");
            }

            if (isDuoAuthApiEnrolled(apiHostName, ikey, skey, getUserName(userName, domainName, loginName))) {
               if (!isDuoUserExist) {
                  register(loginId);
               }

               return "TRUE";
            }

            if (isDuoUserExist) {
               remove(loginId);
            }
         } else if (isDuoUserExist) {
            return "TRUE";
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isEnrolled : Exception - ", (Throwable)var15);
      }

      return "FALSE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         TOTPUtil.removeEnrollment(domainName, users, isIN, loginId, "SSPDuoAuthenticator", "USER_LOGIN_ID", MFAConfigurationHandler.DUO_VERIFICATION_ID);

         for (int i = 0; i < users.length; i++) {
            if ((32L & usersEnrollmentType.optLong(users[i])) == 32L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.DUO_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         logger.log(Level.INFO, "DUO DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var10) {
         Exception e = var10;

         for (int ix = 0; ix < users.length; ix++) {
            if ((32L & usersEnrollmentType.optLong(users[ix])) == 32L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.DUO_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         throw e;
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      JSONObject serverSettings = getServerProps(enrollmentToken.getPolicyId());
      Integer duoWebSDKVersion = requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isDuoV4SupportedForNativeApp(requestObject)
         ? 2
         : serverSettings.optInt("WEB_SDK_VERSION", 2);
      String ikey = serverSettings.optString("I_KEY", null);
      String skey = serverSettings.optString("S_KEY", null);
      String apiHostName = serverSettings.optString("API_HOST_NAME", null);
      String userName = serverSettings.optString("USER_NAME", null);
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (remove((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"))) {
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject, enrollmentToken, "SELF_DISENROLLMENT", "DisEnroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 3, "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("sig_response") && session.getAttribute("DUO_A_KEY") != null) {
         JSONObject result = new JSONObject();
         this.validate(ikey, skey, (String)session.getAttribute("DUO_A_KEY"), requestObject.optString("sig_response", null), result);
         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            responseObject.put("sSTATUS", "SUCCESS");
            register(enrollmentToken.getLoginId());
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_ENROLLMENT",
            "Enroll",
            MFAConfigurationHandler.DUO_VERIFICATION_ID,
            3,
            result.optString("MESSAGE", "adssp.common.text.failure")
         );
         responseObject.put("eSTATUS", result.optString("MESSAGE", null));
      } else if (hasDuoV4Response(session)) {
         JSONObject result = new JSONObject();
         verifyDuoV4Response(
            session, ikey, skey, apiHostName, getUserName(userName, enrollmentToken.getDomainName(), enrollmentToken.getLoginName()), result, "ENROLLMENT"
         );
         if ("SUCCESS".equalsIgnoreCase(result.optString("STATUS"))) {
            responseObject.put("DUO_V4_sSTATUS", "adssp.domain_user.enrollment.status_msg.success_update_duov4");
            responseObject.put("sSTATUS", "SUCCESS");
            session.removeAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI");
            register(enrollmentToken.getLoginId());
            MFAAudit.addMFAEnrollmentLog(
               requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 1, "adssp.common.text.success"
            );
            throw new ADSSPException("REGISTRATION_SUCCESS");
         }

         responseObject.put("eSTATUS", result.optString("MESSAGE", null));
         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_ENROLLMENT",
            "Enroll",
            MFAConfigurationHandler.DUO_VERIFICATION_ID,
            3,
            result.optString("MESSAGE", "adssp.common.text.failure")
         );
         if (!isDuoV4VerificationInSeparateWebSession(session)) {
            throw new ADSSPException(result.optString("MESSAGE"));
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         String ikeyAuthAPI = serverSettings.optString("I_KEY_AUTHAPI", null);
         String skeyAuthAPI = serverSettings.optString("S_KEY_AUTHAPI", null);
         if (!StringUtil.isEmpty(ikeyAuthAPI) && !StringUtil.isEmpty(skeyAuthAPI) && !StringUtil.isEmpty(apiHostName)) {
            try {
               isValidDuoAuthAPIKeys(ikeyAuthAPI, skeyAuthAPI, apiHostName, true);
            } catch (Exception var16) {
               responseObject.put("AUTH_ERROR_MESSAGE", var16.getMessage());
               return;
            }
         }

         if (duoWebSDKVersion == 4) {
            session.setAttribute("REQUEST_URL", requestObject.opt("REQUEST_URL"));
            Boolean isDuoDMPConfigured = serverSettings.optString("I_KEY_DMP") != null && !"".equals(serverSettings.opt("S_KEY_DMP"));
            if (enrollmentToken.isEnrolled(MFAConfigurationHandler.DUO_VERIFICATION_ID) && isDuoDMPConfigured) {
               ikey = serverSettings.getString("I_KEY_DMP");
               skey = serverSettings.getString("S_KEY_DMP");
               responseObject.put("IS_REDIRECT_TO_DMP", true);
            }

            initDuoV4Session(
               ikey, skey, apiHostName, userName, enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), session, responseObject, "ENROLLMENT"
            );
         } else if (enrollmentToken.isEnrolled(MFAConfigurationHandler.DUO_VERIFICATION_ID)) {
            this.loadDeviceManagementPortal(
               session, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject
            );
         } else {
            this.load(session, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject);
         }
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long policyId = enrollmentToken.getPolicyId();
      Boolean isNativeApp = requestObject.optBoolean("IS_NATIVE_APP");
      JSONObject serverSettings = getServerProps(policyId);
      Integer duoWebSDKVersion = isNativeApp && !MobileUtil.isDuoV4SupportedForNativeApp(requestObject) ? 2 : serverSettings.optInt("WEB_SDK_VERSION", 2);
      session.setAttribute("IS_NATIVE_APP", isNativeApp);
      if (isNativeApp && duoWebSDKVersion == 4) {
         setDuoV4MobileCallbackParams(requestObject, session);
      }

      String ikey = serverSettings.optString("I_KEY", null);
      String skey = serverSettings.optString("S_KEY", null);
      String apiHostName = serverSettings.optString("API_HOST_NAME", null);
      String userName = serverSettings.optString("USER_NAME", null);
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      JSONObject result = new JSONObject();
      if (hasDuoV4Response(session)) {
         verifyDuoV4Response(
            session, ikey, skey, apiHostName, getUserName(userName, enrollmentToken.getDomainName(), enrollmentToken.getLoginName()), result, "AUTH"
         );
         this.postValidateResponse(duoWebSDKVersion, requestObject, responseObject, result);
      } else if (requestObject.has("sig_response")) {
         this.validate(
            ikey, skey, (String)session.getAttribute("DUO_A_KEY"), StringUtil.decodeURIComponent(requestObject.optString("sig_response", null)), result
         );
         this.postValidateResponse(duoWebSDKVersion, requestObject, responseObject, result);
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.DUO_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         mfaProps.put("CURR_AUTH_ID", MFAConfigurationHandler.DUO_VERIFICATION_ID);
         String ikeyAuthAPI = serverSettings.optString("I_KEY_AUTHAPI", null);
         String skeyAuthAPI = serverSettings.optString("S_KEY_AUTHAPI", null);
         if (!StringUtil.isEmpty(ikeyAuthAPI) && !StringUtil.isEmpty(skeyAuthAPI) && !StringUtil.isEmpty(apiHostName)) {
            try {
               isValidDuoAuthAPIKeys(ikeyAuthAPI, skeyAuthAPI, apiHostName, true);
            } catch (Exception var18) {
               responseObject.put("AUTH_ERROR_MESSAGE", var18.getMessage());
               return;
            }
         }

         if (duoWebSDKVersion == 4) {
            session.setAttribute("REQUEST_URL", requestObject.opt("REQUEST_URL"));
            initDuoV4Session(
               ikey, skey, apiHostName, userName, enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), session, responseObject, "AUTH"
            );
         } else {
            this.load(session, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject);
         }

         if (MobileUtil.isMobileSite(session) && responseObject.has("eSTATUS")) {
            responseObject.put("AUTH_ERROR_MESSAGE", responseObject.optString("eSTATUS"));
         }
      }
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject duoProps = getServerProps(policyId);
      JSONArray prefixSufixOptions = new JSONArray();

      for (int i = 0; i < SUPPORTED_DUO_USER_PREFIX_SUFIX_LABEL.length; i++) {
         prefixSufixOptions.put(
            new JSONObject().put("CLIENT_VALUE", SUPPORTED_DUO_USER_PREFIX_SUFIX_LABEL[i]).put("SERVER_VALUE", SUPPORTED_DUO_USER_PREFIX_SUFIX[i])
         );
      }

      JSONArray customfields = ReportAttributeHandler.getInstance().getFieldList();

      for (int i = 0; i < customfields.length(); i++) {
         JSONObject prop = customfields.getJSONObject(i);
         prefixSufixOptions.put(
            new JSONObject().put("CLIENT_VALUE", (String)prop.get("DISPLAY_NAME")).put("SERVER_VALUE", "%" + (String)prop.get("LDAP_NAME") + "%")
         );
      }

      Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
      if ("".equals(duoProps.optString("USER_NAME"))) {
         duoProps.put(
            "DUO_USER_PREFIX",
            isLocalUserPolicy ? new JSONArray(SUPPORTED_DUO_USER_PREFIX_SUFIX).get(4) : new JSONArray(SUPPORTED_DUO_USER_PREFIX_SUFIX).get(0)
         );
         duoProps.put(
            "DUO_USER_INFIX", isLocalUserPolicy ? new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(2) : new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(0)
         );
         duoProps.put(
            "DUO_USER_SUFIX", isLocalUserPolicy ? new JSONArray(SUPPORTED_DUO_USER_PREFIX_SUFIX).get(3) : new JSONArray(SUPPORTED_DUO_USER_PREFIX_SUFIX).get(4)
         );
      } else {
         String userName = duoProps.optString("USER_NAME");
         Pattern pattern = Pattern.compile("%(.*?)%");
         Matcher match = pattern.matcher(userName);
         String preFix = match.find() ? match.group(0) : "%domainFlatName%";
         duoProps.put("DUO_USER_PREFIX", preFix);
         preFix = getUserNamePrefixSufixValue(match.group(0), prefixSufixOptions);
         String inFix = match.find() ? match.group(0) : "%\\%";
         duoProps.put("DUO_USER_INFIX", inFix);
         inFix = new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]")
            .get(getUserNameInfixIndex(match.group(0), new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]")))
            .toString();
         String suFix = match.find() ? match.group(0) : "%userName%";
         duoProps.put("DUO_USER_SUFIX", suFix);
         suFix = getUserNamePrefixSufixValue(match.group(0), prefixSufixOptions);
         duoProps.put("USER_NAME", (preFix + inFix + suFix).replaceAll("EMPTY", ""));
      }

      duoProps.put("S_KEY", "");
      duoProps.put("S_KEY_AUTHAPI", "");
      duoProps.put("IS_SSL_ENABLED", AccessURLHandler.isHttpsEnabled());
      duoProps.put("DUO_USER_PREFIX_SUFIX_OPTIONS", prefixSufixOptions);
      duoProps.put("SUPPORTED_DUO_USER_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
      duoProps.put("SUPPORTED_DUO_USER_INFIX_LABEL", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]"));
      responseObject.put("DUO_PROPS", duoProps);
   }

   public static int getUserNameInfixIndex(String value, JSONArray array) {
      try {
         for (int i = 0; i < array.length(); i++) {
            if (value.equals(array.get(i))) {
               return i;
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: getUserNameInfixIndex : Exception - ", (Throwable)var3);
      }

      return 0;
   }

   public static String getUserNamePrefixSufixValue(String value, JSONArray array) {
      String result = "";

      try {
         for (int i = 0; i < array.length(); i++) {
            if (value.equals(array.getJSONObject(i).optString("SERVER_VALUE", null))) {
               result = array.getJSONObject(i).optString("CLIENT_VALUE", null);
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: getUserNamePrefixSufixValue : Exception - ", (Throwable)var4);
      }

      return result;
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject duoProps = MFAConfigurationHandler.getServerProps(
         MFAConfigurationHandler.DUO_VERIFICATION_ID, enrollmentToken.getPolicyId(), "SSPDuoConfiguration"
      );
      if (!"".equals(duoProps.optString("I_KEY_DMP"))) {
         responseObject.put("IS_DUO_DMP_CONFIGURED", true);
      }

      if (!"".equals(duoProps.optString("I_KEY_AUTHAPI"))) {
         responseObject.put("IS_DUO_AUTH_API_CONFIGURED", true);
      }

      responseObject.put("WEB_SDK_VERSION", duoProps.optString("WEB_SDK_VERSION", "2"));
      responseObject.put(
         "ENROLLED_TIME",
         TimeZoneUtil.getTimeInCustomFormat(getEnrolledTime(enrollmentToken.getLoginId()), enrollmentToken.getLoginId(), (Locale)requestObject.get("LOCALE"))
      );
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      boolean isDuoValuesChanged = requestObject.optBoolean("isDuoValuesChanged");
      Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;

      boolean var11;
      try {
         if (!isDuoValuesChanged) {
            if (configId != null) {
               MFAConfigurationHandler.setAuthConfigVsPolicyMapping(MFAConfigurationHandler.DUO_VERIFICATION_ID, policyId, configId);
            }

            return true;
         }

         if (requestObject.optString("WEB_SDK_VERSION").equals("4")) {
            if (!AccessURLHandler.isHttpsEnabled()) {
               throw new Exception("adssp.login.tfa.duoweb_websdk_v4_https_not_enabled");
            }

            URL url = new URL(AccessURLHandler.getCustomAccessUrl());
            String hostname = url.getHost();
            if (!isValidAccessURLHostnameForDuoV4(hostname)) {
               throw new Exception("adssp.login.tfa.duoweb_websdk_v4_invalid_access_url_hostname");
            }
         }

         if (configId != null && configId == 0L) {
            configId = null;
         }

         requestObject.put("I_KEY", ClientEncryptionHandler.getPlainText(requestObject.optString("I_KEY", null)));
         requestObject.put("S_KEY", ClientEncryptionHandler.getPlainText(requestObject.optString("S_KEY", null)));
         if (requestObject.has("I_KEY_AUTHAPI") && requestObject.has("S_KEY_AUTHAPI")) {
            requestObject.put("I_KEY_AUTHAPI", ClientEncryptionHandler.getPlainText(requestObject.optString("I_KEY_AUTHAPI", null)));
            requestObject.put("S_KEY_AUTHAPI", ClientEncryptionHandler.getPlainText(requestObject.optString("S_KEY_AUTHAPI", null)));
         }

         if (requestObject.has("I_KEY_DMP") && requestObject.has("S_KEY_DMP")) {
            requestObject.put("I_KEY_DMP", ClientEncryptionHandler.getPlainText(requestObject.optString("I_KEY_DMP", null)));
            requestObject.put("S_KEY_DMP", ClientEncryptionHandler.getPlainText(requestObject.optString("S_KEY_DMP", null)));
         }

         requestObject.put(
            "USER_NAME", requestObject.getString("DUO_USER_PREFIX") + requestObject.getString("DUO_USER_INFIX") + requestObject.getString("DUO_USER_SUFIX")
         );
         var11 = setServerProps(policyId, configId, requestObject);
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var11;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPDuoConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }

   private static HashMap sendDuoAPIRequest(String apiHostName, String ikey, String skey, String apiUri, HashMap apiParamsMap, String apiReqMethod) throws Exception {
      HashMap responseMap = new HashMap();
      DataOutputStream dos = null;
      BufferedReader in = null;
      int responseCode = -1;

      try {
         String apiParamsString = getDuoApiQueryString(apiParamsMap);
         if ("GET".equals(apiReqMethod) && !StringUtil.isEmpty(apiParamsString)) {
            apiUri = apiUri + "?" + apiParamsString;
         }

         String apiUrl = new String("https://" + apiHostName + apiUri);
         HttpURLConnection con = ADSURLConnection.openADSURLConnection(apiUrl);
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
         if (!StringUtil.isEmpty(apiParamsString)) {
            canonRequest.append(apiParamsString);
         }

         String sig = SecurityHandler.getHMACHash(skey, canonRequest.toString(), "HmacSHA1");
         if (sig.equals("")) {
            sig = SecurityHandler.getHMACHash(skey, canonRequest.toString(), "HMAC-SHA-1");
         }

         String auth = ikey + ":" + sig;
         String header = "Basic " + Base64.encodeBytes(auth.getBytes());
         con.setRequestProperty("Authorization", header);
         if ("POST".equals(apiReqMethod) && !StringUtil.isEmpty(apiParamsString)) {
            con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            con.setRequestProperty("Content-Length", Integer.toString(apiParamsString.getBytes("UTF-8").length));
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
      } catch (ConnectException var27) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: sendDuoAPIRequest : Exception - ", (Throwable)var27);
         responseMap.put("ERROR", "adssp.login.tfa.duoweb_connection_timed_out");
      } catch (FileNotFoundException | UnknownHostException var28) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: sendDuoAPIRequest : Exception - ", (Throwable)var28);
         responseMap.put("ERROR", "adssp.login.tfa.duoweb_unknown_host_exception");
      } catch (SocketException var29) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: sendDuoAPIRequest : Exception - ", (Throwable)var29);
         responseMap.put("ERROR", "adssp.login.tfa.duoweb_socket_exception");
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception while receiving the response from Duo's Auth API: " + var30.getMessage());
         if (responseCode == 401 || responseCode == 403) {
            responseMap.put("ERROR", "adssp.login.tfa.duoweb_invalid_key");
         } else if (responseCode == 503) {
            responseMap.put("ERROR", "adssp.login.tfa.duoweb_service_unavailable");
         } else if (responseCode <= 0) {
            responseMap.put("ERROR", "adssp.login.tfa.duoweb_unknown_host_exception");
         } else {
            responseMap.put("ERROR", var30.getMessage());
         }
      } finally {
         CommonUtil.closeResources(dos, in);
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
            logger.log(Level.SEVERE, "DUOAuthenticator :: getDuoApiQueryString : Exception - ", (Throwable)var7);
            return null;
         }
      }

      return paramBuilder.toString();
   }

   public static String getUserName(String userName, String domainName, String loginName) throws Exception {
      try {
         if (CommonUtil.isADSSPDomain(domainName)) {
            userName = domainName + "\\" + loginName;
         } else {
            if (userName.toLowerCase().contains("domainDNSName%".toLowerCase())) {
               String domainDNSName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
               userName = userName.replace("%domainDNSName%", domainDNSName.toLowerCase());
            }

            if (userName.toLowerCase().contains("domainFlatName%".toLowerCase())) {
               String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
               userName = userName.replace("%domainFlatName%", domainFlatName.toLowerCase());
            }

            if (userName.toLowerCase().contains("userName%".toLowerCase())) {
               userName = userName.replace("%userName%", loginName.toLowerCase());
            }

            if (userName.toLowerCase().contains("userPrincipalName%".toLowerCase()) || userName.toLowerCase().contains("emailId%".toLowerCase())) {
               Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               ArrayList<String> attrList = new ArrayList<>();
               String userPrincipalName = "";
               String eMail = "";
               attrList.add("userPrincipalName");
               attrList.add("mail");
               Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
               if (userDetails.get("userPrincipalName") != null) {
                  userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
               } else if (userDetails.get("userPrincipalName") == null && userName.toLowerCase().contains("userPrincipalName%".toLowerCase())) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               if (userDetails.get("mail") != null) {
                  eMail = (String)((ArrayList)userDetails.get("mail")).get(0);
               } else if (userDetails.get("mail") == null && userName.toLowerCase().contains("emailId%".toLowerCase())) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               userName = userName.replace("%userPrincipalName%", userPrincipalName);
               userName = userName.replace("%emailId%", eMail);
            }

            JSONArray customfields = ReportAttributeHandler.getInstance().getFieldList();
            if (customfields.length() > 0) {
               ArrayList<String> ldapAttributes = new ArrayList<>();

               for (int i = 0; i < customfields.length(); i++) {
                  JSONObject prop = customfields.getJSONObject(i);
                  ldapAttributes.add(prop.optString("LDAP_NAME", null));
               }

               Properties propertiesx = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               Properties customAttrDetails = UserUtil.getObjValList(loginName, propertiesx, ldapAttributes);

               for (int i = 0; i < customfields.length(); i++) {
                  String customAttrValue = "";
                  JSONObject prop = customfields.getJSONObject(i);
                  if (userName.toLowerCase().contains("%" + prop.optString("LDAP_NAME").toLowerCase() + "%")) {
                     if (customAttrDetails.get(prop.optString("LDAP_NAME", null)) != null) {
                        customAttrValue = (String)((ArrayList)customAttrDetails.get(prop.optString("LDAP_NAME", null))).get(0);
                     }

                     if (StringUtil.isEmpty(customAttrValue)) {
                        throw new Exception("The custom attribute does not have any value associated to the user: " + domainName + "\\" + loginName);
                     }

                     userName = userName.replace("%" + prop.optString("LDAP_NAME", null) + "%", customAttrValue);
                  }
               }
            }

            userName = userName.replace("%\\%", "\\");
            userName = userName.replace("%@%", "@");
            userName = userName.replace("%%", "");
            if ("".equals(userName) || "\\".equals(userName) || "@".equals(userName)) {
               throw new Exception("adssp.login.tfa.duoweb_username_error");
            }
         }

         return userName;
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception while getting the username pattern for the user: " + var10.getMessage());
         throw new Exception("adssp.login.tfa.duoweb_username_error");
      }
   }

   public static boolean isCustomAttrInDuoUserName(String ldapName) {
      try {
         ldapName = "%" + ldapName + "%";
         Criteria criteria = new Criteria(Column.getColumn("SSPDuoConfiguration", "USER_NAME"), ldapName, 12);
         return DBUtil.isRowExist("SSPDuoConfiguration", criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isCustomAttrInDuoUserName : Exception - ", (Throwable)var2);
         return false;
      }
   }

   public static void initDuoV4Session(
      String clientId,
      String clientSecret,
      String apiHostName,
      String userName,
      String domainName,
      String loginName,
      HttpSession session,
      JSONObject responseObject,
      String mfaAction
   ) {
      try {
         String duoUserName = getUserName(userName, domainName, loginName);
         Boolean isGina = session.getAttribute("IS_GINA") != null ? Boolean.valueOf(session.getAttribute("IS_GINA").toString()) : false;
         Boolean isVPNMFA = session.getAttribute("mfa_transaction_id") != null && !StringUtil.isEmpty((String)session.getAttribute("mfa_transaction_id"));
         Boolean isMobile = MobileUtil.isMobileSite(session);
         Boolean isNativeApp = session.getAttribute("IS_NATIVE_APP") != null ? Boolean.valueOf(session.getAttribute("IS_NATIVE_APP").toString()) : false;
         Boolean isEnrollHTA = session.getAttribute("isForceEnrollment") != null
            ? Boolean.valueOf(session.getAttribute("isForceEnrollment").toString())
            : false;
         String accessUrl = session.getAttribute("REQUEST_URL").toString();
         Boolean isRedirectToDmp = responseObject.optBoolean("IS_REDIRECT_TO_DMP");
         String externalContextPath = MFAUtil.hasOWATFASession(session) ? "owa" : "";
         String productRedirectURI = "";
         String duoV4TransactionID = "";
         String duoV4SessionExpiryTime = "";
         HashMap<String, String> duoRedirectUrlParams = new HashMap<>();
         if (isGina) {
            duoRedirectUrlParams.put("isGina", "true");
         } else if ((isEnrollHTA || isNativeApp) && !isRedirectToDmp) {
            JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
            duoV4TransactionID = UUID.randomUUID().toString() + String.valueOf(System.currentTimeMillis());
            Long mfaSessionTime;
            if (mfaAction.equals("AUTH")) {
               mfaSessionTime = mfaProps.has("SESSION_EXPIRY_TIME") ? Long.parseLong(mfaProps.optString("SESSION_EXPIRY_TIME", null)) : 5L;
            } else {
               mfaSessionTime = session.getAttribute("SESSION_EXPIRY_TIME") != null
                  ? Long.parseLong(session.getAttribute("SESSION_EXPIRY_TIME").toString())
                  : 5L;
            }

            duoV4SessionExpiryTime = String.valueOf(System.currentTimeMillis() + mfaSessionTime * 60L * 1000L);
            session.setAttribute("DUO_V4_SESSION_EXPIRY_TIME", duoV4SessionExpiryTime);
            session.setAttribute("DUO_V4_TRANSACTION_ID", duoV4TransactionID);
            duoRedirectUrlParams.put("duoV4TransactionID", duoV4TransactionID);
            duoRedirectUrlParams.put("duoV4SessionExpiryTime", duoV4SessionExpiryTime);
            createDuoV4Transaction(duoV4TransactionID, Long.valueOf(duoV4SessionExpiryTime));
         }

         Client duoClient = getDuoV4Client(accessUrl, clientId, clientSecret, apiHostName, duoRedirectUrlParams);
         duoClient.healthCheck();
         String duoSessionState = duoClient.generateState();
         String authUrl = duoClient.createAuthUrl(duoUserName, duoSessionState);
         session.setAttribute("DUO_SESSION_STATE", duoSessionState);
         responseObject.put("DUO_V4_REDIRECT_URI", authUrl);
         responseObject.put("NAVIGATE_TO_NEW_TAB", isDuoV4VerificationInSeparateWebSession(session));
         if (!isRedirectToDmp) {
            if (isNativeApp) {
               responseObject.put("DUO_V4_TRANSACTION_ID", duoV4TransactionID);
            }

            if (mfaAction.equals("ENROLLMENT") && !isGina && !isVPNMFA && session.getAttribute("PSS_PROPS") == null) {
               productRedirectURI = "/webclient/index.html#/selfservice/enrollment";
               if (isMobile) {
                  productRedirectURI = "/m/mEnrollment";
               }
            } else {
               productRedirectURI = "/accounts/authVerify?operation=" + session.getAttribute("PSS_OPERATION");
               if (isMobile) {
                  productRedirectURI = "/m/mMFA";
                  if (!StringUtil.isEmpty(externalContextPath)) {
                     productRedirectURI = "/" + externalContextPath + productRedirectURI;
                  }
               } else if (isGina) {
                  productRedirectURI = productRedirectURI + "&isGina=true";
               }
            }

            session.setAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI", productRedirectURI);
         }
      } catch (Exception var25) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         logger.log(Level.SEVERE, "DUOAuthenticator :: initDuoV4Session :: Exception - ", (Throwable)var25);
         Boolean invalidAccessUrl = var25.getMessage().equals("adssp.login.twofactor.duoweb.v4.invalid_access_url");
         Boolean invalidUserName = var25.getMessage().equals("adssp.login.tfa.duoweb_username_error");
         if (!invalidAccessUrl && !invalidUserName) {
            responseObject.put("eSTATUS", rb.getString("adssp.login.tfa.duoweb_websdk_v4_invalid_healthcheck"));
         } else {
            responseObject.put(
               "AUTH_ERROR_MESSAGE",
               invalidAccessUrl ? rb.getString("adssp.login.twofactor.duoweb.v4.invalid_access_url") : rb.getString("adssp.login.tfa.duoweb_username_error")
            );
         }
      }
   }

   public static Client getDuoV4Client(String accessUrl, String clientId, String clientSecret, String apiHostName, HashMap<String, String> duoRedirectUrlParams) throws LoginException {
      try {
         URI uri = new URI(accessUrl);
         String hostName = uri.getHost();
         if (ConnectionUtil.isValidIP(hostName)) {
            throw new Exception("adssp.login.twofactor.duoweb.v4.invalid_access_url");
         } else {
            String redirectUrl = accessUrl + "/" + "DuoCallback";
            if (duoRedirectUrlParams != null && duoRedirectUrlParams.size() > 0) {
               redirectUrl = redirectUrl + "?";

               for (Entry<String, String> entry : duoRedirectUrlParams.entrySet()) {
                  redirectUrl = redirectUrl + entry.getKey() + "=" + entry.getValue() + "&";
               }
            }

            return getDuoV4Client(clientId, clientSecret, apiHostName, redirectUrl);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error in Creating Duo Client", var10.getMessage());
         throw new LoginException(var10.getMessage());
      }
   }

   public static Client getDuoV4Client(String clientId, String clientSecret, String apiHostName, String redirectUrl) throws LoginException {
      try {
         return new Builder(clientId, clientSecret, apiHostName, redirectUrl).build();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in Creating Duo Client", var5.getMessage());
         throw new LoginException(var5.getMessage());
      }
   }

   public static void verifyDuoV4Response(
      HttpSession session, String clientId, String clientSecret, String apiHostName, String duoUserName, JSONObject responseObject, String mfaAction
   ) {
      String duoReceivedSessionState = (String)session.getAttribute("DUO_SESSION_STATE_RECEIVED");
      String duoSessionState = (String)session.getAttribute("DUO_SESSION_STATE");
      String accessUrl = session.getAttribute("REQUEST_URL").toString();

      try {
         if (StringUtil.isEmpty(duoReceivedSessionState) || StringUtil.isEmpty(duoSessionState) || !duoReceivedSessionState.equals(duoSessionState)) {
            throw new Exception("Session mismatched while verifying Duo's response.");
         }

         String status = "";
         String message = "";
         Token token = null;
         String duoV4TransactionID = "";
         String duoV4SessionExpiryTime = "";
         HashMap<String, String> duoRedirectUrlParams = new HashMap<>();
         Boolean isGina = session.getAttribute("IS_GINA") != null ? Boolean.valueOf(session.getAttribute("IS_GINA").toString()) : false;
         if (isGina) {
            duoRedirectUrlParams.put("isGina", "true");
         } else if (session.getAttribute("DUO_V4_TRANSACTION_ID") != null && session.getAttribute("DUO_V4_SESSION_EXPIRY_TIME") != null) {
            duoV4TransactionID = session.getAttribute("DUO_V4_TRANSACTION_ID").toString();
            duoV4SessionExpiryTime = session.getAttribute("DUO_V4_SESSION_EXPIRY_TIME").toString();
            duoRedirectUrlParams.put("duoV4TransactionID", duoV4TransactionID);
            duoRedirectUrlParams.put("duoV4SessionExpiryTime", duoV4SessionExpiryTime);
         }

         Client duoClient = getDuoV4Client(accessUrl, clientId, clientSecret, apiHostName, duoRedirectUrlParams);
         token = duoClient.exchangeAuthorizationCodeFor2FAResult(session.getAttribute("DUO_CODE").toString(), duoUserName);
         if (token != null && token.getAuth_result() != null && "ALLOW".equalsIgnoreCase(token.getAuth_result().getStatus())) {
            status = "success";
            message = "adssp.common.text.success";
         } else {
            status = "failure";
            logger.log(Level.INFO, "Error in fetching Token details from Duo Security");
         }

         responseObject.put("STATUS", status);
         responseObject.put("MESSAGE", message != null ? message : "Invalid Response");
      } catch (Exception var21) {
         responseObject.put("STATUS", "failure");
         String eMessage = "adssp.login.tfa.duoweb_websdk_v4_auth_failed";
         if (mfaAction.equals("ENROLLMENT")) {
            eMessage = "adssp.domain_user.enrollment.status_msg.failure_update_duov4";
         }

         responseObject.put("MESSAGE", eMessage);
         logger.log(Level.SEVERE, "DUOAuthenticator :: verifyDuoV4Response : Exception - ", (Throwable)var21);
      } finally {
         clearDuoV4State(session);
      }
   }

   private void postValidateResponse(Integer duoWebSDKVersion, JSONObject requestObject, JSONObject responseObject, JSONObject result) {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if ("SUCCESS".equalsIgnoreCase(result.optString("STATUS"))) {
         session.removeAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI");
         responseObject.put("sSTATUS", result.optString("MESSAGE", null));
         MFAAudit.addMFAAccessAuthenticatorAudit(
            MFAConfigurationHandler.DUO_VERIFICATION_ID, "adssp.admin.policies.duo_gen_name", 1, "adssp.common.text.success"
         );
         throw new ADSSPException("VERIFICATION_SUCCESS");
      } else {
         MFAAudit.addMFAAccessAuthenticatorAudit(
            MFAConfigurationHandler.DUO_VERIFICATION_ID, "adssp.admin.policies.duo_gen_name", 3, result.optString("MESSAGE", "adssp.common.text.failure")
         );
         responseObject.put("eSTATUS", result.optString("MESSAGE", null));
         if (!isDuoV4VerificationInSeparateWebSession(session) && duoWebSDKVersion == 4) {
            throw new ADSSPException(result.optString("MESSAGE"));
         }
      }
   }

   public static boolean hasDuoV4Response(HttpSession session) {
      Boolean isEnrollHTA = session.getAttribute("isForceEnrollment") != null ? Boolean.valueOf(session.getAttribute("isForceEnrollment").toString()) : false;
      if (session != null && session.getAttribute("DUO_SESSION_STATE_RECEIVED") != null && session.getAttribute("DUO_CODE") != null) {
         return true;
      } else {
         if (session != null
            && session.getAttribute("DUO_V4_TRANSACTION_ID") != null
            && session.getAttribute("DUO_V4_SESSION_EXPIRY_TIME") != null
            && isEnrollHTA) {
            JSONObject duoV4Props = getDuoV4TransactionDetails(String.valueOf(session.getAttribute("DUO_V4_TRANSACTION_ID")));
            if (duoV4Props != null) {
               session.setAttribute("DUO_SESSION_STATE_RECEIVED", duoV4Props.optString("DUO_SESSION_STATE_RECEIVED"));
               session.setAttribute("DUO_CODE", duoV4Props.optString("DUO_CODE"));
               return true;
            }
         }

         return false;
      }
   }

   public static void clearDuoV4State(HttpSession session) {
      session.removeAttribute("DUO_SESSION_STATE_RECEIVED");
      session.removeAttribute("DUO_CODE");
   }

   public static void setDuoV4MobileCallbackParams(JSONObject requestObject, HttpSession session) {
      String duoV4TransactionID = requestObject.optString("duoV4TransactionID");
      if (!StringUtil.isEmpty(duoV4TransactionID)) {
         session.removeAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI");
         JSONObject duoV4Props = getDuoV4TransactionDetails(duoV4TransactionID);
         if (duoV4Props != null) {
            session.setAttribute("DUO_SESSION_STATE_RECEIVED", duoV4Props.optString("DUO_SESSION_STATE_RECEIVED"));
            session.setAttribute("DUO_CODE", duoV4Props.optString("DUO_CODE"));
         }
      }
   }

   public static void createDuoV4Transaction(String duoV4TransactionID, Long sessionExpiryTime) {
      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPRequestSession");
         row.set("EXPIRY_TIME", sessionExpiryTime);
         row.set("TOKEN", duoV4TransactionID);
         row.set("DATA", "{}");
         dataObject.addRow(row);
         DBUtil.getPersistence().add(dataObject);
      } catch (DataAccessException var4) {
         logger.log(Level.SEVERE, "Exception while setting the Duo V4 transaction details : ", var4.getMessage());
      }
   }

   public static JSONObject getDuoV4TransactionDetails(String duoV4TransactionID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPRequestSession", "TOKEN"), duoV4TransactionID, 0);
         JSONObject duoV4Props = new JSONObject((String)DBUtil.getColumnValue("SSPRequestSession", "DATA", criteria));
         if (duoV4Props.length() > 0) {
            DBUtil.delete(criteria);
            return duoV4Props;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while getting the Duo V4 transaction details : ", var3.getMessage());
      }

      return null;
   }

   public static void updateDuoV4TransactionDetails(JSONObject duoV4Props, String duoV4TransactionID) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPRequestSession");
         updateQuery.setCriteria(new Criteria(Column.getColumn("SSPRequestSession", "TOKEN"), duoV4TransactionID, 0));
         updateQuery.setUpdateColumn("DATA", duoV4Props.toString());
         DBUtil.getPersistence().update(updateQuery);
      } catch (DataAccessException var3) {
         logger.log(Level.SEVERE, "Exception while updating the Duo V4 transaction details : ", var3.getMessage());
      }
   }

   public static boolean isDuoV4VerificationInSeparateWebSession(HttpSession session) {
      Boolean isLoadedIniFrame = Boolean.valueOf(String.valueOf(session.getAttribute("IS_SUBFRAME_REQUEST")));
      Boolean isTFASkippedUser = Boolean.valueOf(String.valueOf(session.getAttribute("IS_TFA_SKIPPED_USER")));
      Boolean isGina = session.getAttribute("IS_GINA") != null ? Boolean.valueOf(session.getAttribute("IS_GINA").toString()) : false;
      Boolean isMobileSite = MobileUtil.isMobileSite(session);
      Boolean isVPNTFA = !StringUtil.isEmpty((String)session.getAttribute("mfa_transaction_id"));
      return (isLoadedIniFrame || !isTFASkippedUser && AuthUtil.getUserCredential() != null) && !isMobileSite && !isGina && !isVPNTFA;
   }

   public static boolean isValidAccessURLHostnameForDuoV4(String hostname) {
      Boolean isValidHostName = false;

      try {
         String hostnameRegex = "^(?!((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.?\\b){4}$)(?=^.{1,1024}$).*";
         isValidHostName = Pattern.matches(hostnameRegex, hostname);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while validating the access URL hostname : ", var3.getMessage());
      }

      return isValidHostName;
   }

   public static boolean isValidDuoAuthAPIKeys(String ikeyAuthApi, String skeyAuthApi, String apiHostName, boolean shouldThrowException) throws Exception {
      String preAuthApiUri = "/auth/v2/preauth";
      HashMap apiResponse = sendDuoAPIRequest(apiHostName, ikeyAuthApi, skeyAuthApi, preAuthApiUri, null, "POST");
      String errorMsg = (String)apiResponse.get("ERROR");
      int responseCode = (Integer)apiResponse.get("RESPONSE_CODE");
      if (!StringUtil.isEmpty(errorMsg) && responseCode != 400) {
         logger.log(Level.SEVERE, "DUOAuthenticator :: isValidDuoAuthAPIKeys : There is an error with the ikey and skey used for Auth API - ", errorMsg);
         if (shouldThrowException) {
            throw new Exception(errorMsg);
         } else {
            return false;
         }
      } else {
         return true;
      }
   }
}
