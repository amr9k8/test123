package com.adventnet.sym.adsm.common.webclient.api.authentication;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class AuthTokenHandler implements AuthConstants {
   private static Logger authTokenLogger = Logger.getLogger(AuthTokenHandler.class.getName());

   private static void saveAuthToken(String newAuthToken, String oldAuthToken, Long loginId, Long pwdLastSet, Long generatedDate, String deviceID) {
      try {
         Criteria oldAuthExistence = new Criteria(Column.getColumn("SSPMobileAuthToken", "AUTH_TOKEN"), oldAuthToken, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMobileAuthToken", oldAuthExistence);
         if (dataObj.isEmpty()) {
            removeAuthTokenWithLoginIDAndDeviceID(loginId, deviceID);
            dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            Row newAuthTokenRow = new Row("SSPMobileAuthToken");
            newAuthTokenRow.set("AUTH_TOKEN", newAuthToken);
            newAuthTokenRow.set("LOGIN_ID", loginId);
            newAuthTokenRow.set("GENERATED_DATE", generatedDate);
            newAuthTokenRow.set("PWD_LAST_SET", pwdLastSet);
            newAuthTokenRow.set("DEVICE_ID", deviceID);
            dataObj.addRow(newAuthTokenRow);
            CommonUtil.getPersistence(new boolean[0]).add(dataObj);
         } else {
            Row userAuthTokenRow = dataObj.getFirstRow("SSPMobileAuthToken");
            userAuthTokenRow.set("AUTH_TOKEN", newAuthToken);
            userAuthTokenRow.set("PWD_LAST_SET", pwdLastSet);
            dataObj.updateRow(userAuthTokenRow);
            CommonUtil.getPersistence(new boolean[0]).update(dataObj);
         }
      } catch (Exception var9) {
         authTokenLogger.log(Level.SEVERE, ":: Exception in the saveAuthToken :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void removeAuthToken(String authToken) {
      try {
         Criteria removeCrit = new Criteria(new Column("SSPMobileAuthToken", "AUTH_TOKEN"), authToken, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(removeCrit);
         authTokenLogger.log(Level.INFO, "Invalidated AuthToken ");
      } catch (Exception var2) {
         authTokenLogger.log(Level.SEVERE, ":: Exception in the removeAuthToken :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   private static void removeAuthTokenWithLoginID(Long loginID) {
      try {
         Criteria removeCrit = new Criteria(new Column("SSPMobileAuthToken", "LOGIN_ID"), loginID, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(removeCrit);
         authTokenLogger.log(Level.INFO, "AuthToken(s) removed");
      } catch (Exception var2) {
         authTokenLogger.log(Level.SEVERE, "Exception :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   private static void removeAuthTokenWithLoginIDAndDeviceID(Long loginID, String deviceID) {
      try {
         if (!StringUtil.isEmpty(deviceID)) {
            Criteria criteria = new Criteria(new Column("SSPMobileAuthToken", "LOGIN_ID"), loginID, 0);
            criteria = criteria.and(new Criteria(new Column("SSPMobileAuthToken", "DEVICE_ID"), deviceID, 0));
            CommonUtil.getPersistence(new boolean[0]).delete(criteria);
            authTokenLogger.log(Level.INFO, "AuthToken(s) removed");
         }
      } catch (Exception var3) {
         authTokenLogger.log(Level.SEVERE, "Exception :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static boolean isAuthTokenExist(String authToken, JSONObject userProps) {
      try {
         Criteria authTokenMatchCrit = new Criteria(Column.getColumn("SSPMobileAuthToken", "AUTH_TOKEN"), authToken, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMobileAuthToken", authTokenMatchCrit);
         if (getTableFirstRowAsJSON(dataObj, "SSPMobileAuthToken", userProps) != null) {
            Long loginId = (Long)userProps.get("LOGIN_ID");
            UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"DOMAINNAME", "NAME"}, userProps);
            authTokenLogger.log(Level.INFO, "AuthToken is exist");
            return true;
         }
      } catch (Exception var5) {
         authTokenLogger.log(Level.SEVERE, ":: Exception in the isAuthTokenExist :: " + var5.getMessage(), (Throwable)var5);
      }

      authTokenLogger.log(Level.INFO, "AuthToken doesn't exist");
      return false;
   }

   private static JSONObject getTableFirstRowAsJSON(DataObject dataObj, String tableName, JSONObject tableDataJSON) {
      try {
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow(tableName);

            for (String columnName : row.getColumns()) {
               Object colValue = row.get(columnName);
               if (colValue != null) {
                  tableDataJSON.put(columnName, colValue);
               }
            }

            return tableDataJSON;
         }
      } catch (Exception var7) {
         authTokenLogger.log(Level.SEVERE, ":: Exception in the getTableFirstRowAsJSON :: " + var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   public static String decryptAuthToken(String authToken) {
      String decryptedAuthToken = new String(ADSNativeHandler.decryptBytes(Base64.decodeBase64(authToken)));
      return decryptedAuthToken.trim();
   }

   public static boolean isExpiredAuthToken(String authToken, Long generatedDate) {
      Long todayDate = System.currentTimeMillis();
      Long expiryDate = TimeZoneUtil.getDateInMillis(generatedDate, getAuthTokenAge());
      if (todayDate > expiryDate) {
         removeAuthToken(authToken);
         authTokenLogger.log(Level.INFO, "AuthToken expired");
         return true;
      } else {
         return false;
      }
   }

   public static boolean isMismatchedPasswordLastSet(Long pwdLastSet, Long pwdLastSetAD) {
      authTokenLogger.log(Level.INFO, "AuthToken mismatched pwdLastSet :" + pwdLastSet + " From AD pwdLastSet:" + pwdLastSetAD);
      return !pwdLastSet.equals(pwdLastSetAD);
   }

   private static String generateAuthToken(Long loginId, String deviceID, String oldAuthToken) throws Exception {
      if (oldAuthToken == null) {
         oldAuthToken = "";
      }

      JSONObject userObj = new JSONObject();
      UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"DOMAINNAME", "NAME"}, userObj);
      String domainName = userObj.optString("DOMAINNAME", null);
      String userName = userObj.optString("NAME", null);
      Properties userObjProp = UserUtil.getUserObjectDetails(userName, domainName, new String[]{"pwdLastSet"}, false, "samAccountName", true);
      Long pwdLastSetAD = 0L;
      if (userObjProp != null && userObjProp.get("pwdLastSet") != null) {
         pwdLastSetAD = Long.valueOf((String)userObjProp.get("pwdLastSet"));
      }

      String newAuthToken = UUID.randomUUID().toString();
      saveAuthToken(newAuthToken.trim(), oldAuthToken.trim(), loginId, pwdLastSetAD, TimeZoneUtil.getDateInMillis(System.currentTimeMillis(), 0), deviceID);
      return encryptAuthToken(newAuthToken);
   }

   public static String encryptAuthToken(String authToken) {
      if (authToken != null && !authToken.equals("")) {
         authToken = Base64.encodeBase64String(ADSNativeHandler.encryptBytes(authToken.getBytes()));
      }

      return authToken;
   }

   public static void invalidateAuthToken(HttpSession session) {
      String authToken = (String)session.getAttribute("AUTH_TOKEN");
      if (authToken != null) {
         removeAuthToken(decryptAuthToken(authToken));
      }
   }

   public static void invalidateAuthToken(String authToken) {
      removeAuthToken(decryptAuthToken(authToken));
   }

   private static int getAuthTokenAge() {
      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return ((Long)appSettingRow.get("AUTH_TOKEN_AGE")).intValue();
         }
      } catch (Exception var2) {
         authTokenLogger.log(Level.SEVERE, ":: Exception in the getAuthTokenAge :: " + var2.getMessage(), (Throwable)var2);
      }

      return -1;
   }

   public static String validateAndGetAutoLoginToken(HttpServletRequest request) throws Exception {
      String authToken;
      try {
         if (MobileUtil.isAutoLoginTokenHashSupportedNativeApp(request)) {
            authTokenLogger.log(Level.INFO, "AuthTokenHandler :: validateAndGetAutoLoginToken :: new version app");
            String deviceID = request.getParameter("DEVICE_ID");
            String clientHash = request.getParameter("AUTH_TOKEN");
            if (StringUtil.isEmpty(clientHash)) {
               throw new Exception("NULL_CLIENT_HASH");
            }

            if (!StringUtil.isEmpty(deviceID)) {
               deviceID = StringUtil.base64Decode(deviceID);
               if (isDeviceIDMappedWithAuthToken(deviceID)) {
                  authTokenLogger.log(Level.INFO, "AuthTokenHandler :: validateAndGetAutoLoginToken :: auth token is mapped with device id");
                  request.setAttribute("DEVICE_ID", deviceID);
                  String hashData = MobileOneAuthHandler.buildHashData(request);
                  authToken = getAuthTokenForDevice(deviceID);
                  if (!StringUtil.isEmpty(authToken)) {
                     authToken = encryptAuthToken(authToken);
                     String serverHash = SecurityHandler.getHMACHash(authToken, hashData, "HmacSHA256");
                     if (StringUtil.isEmpty(serverHash)) {
                        authTokenLogger.log(Level.SEVERE, "AuthTokenHandler :: validateAndGetAutoLoginToken : unable to construct server hash.");
                        throw new Exception("SERVER_HASH_ERROR");
                     }

                     if (!clientHash.equals(Base64.encodeBase64String(serverHash.getBytes()))) {
                        authTokenLogger.log(Level.SEVERE, "AuthTokenHandler :: validateAndGetAutoLoginToken : Client hash and Server hash mismatch.");
                        throw new Exception("HASH_MISMATCH");
                     }
                  }
               } else {
                  authTokenLogger.log(Level.INFO, "AuthTokenHandler :: validateAndGetAutoLoginToken :: auth token is not mapped with device id");
                  authToken = checkBackwardCompatibility(clientHash);
               }
            } else {
               authTokenLogger.log(Level.INFO, "AuthTokenHandler :: validateAndGetAutoLoginToken :: no device id in request param");
               authToken = checkBackwardCompatibility(clientHash);
            }
         } else {
            authTokenLogger.log(Level.INFO, "AuthTokenHandler :: validateAndGetAutoLoginToken :: old version app");
            authToken = checkBackwardCompatibility(request.getParameter("AUTH_TOKEN"));
         }
      } catch (Exception var6) {
         authToken = null;
         if (!var6.getMessage().equalsIgnoreCase("NULL_DEVICE_ID") && !var6.getMessage().equalsIgnoreCase("NULL_CLIENT_HASH")) {
            authTokenLogger.log(Level.SEVERE, "AuthTokenHandler :: validateAndGetAutoLoginToken " + var6.getMessage());
         } else {
            authTokenLogger.log(Level.SEVERE, "AuthTokenHandler :: validateAndGetAutoLoginToken " + var6.getMessage());
            authToken = "";
         }
      }

      return authToken;
   }

   private static String checkBackwardCompatibility(String valueToBeAssigned) throws Exception {
      if (ADSSPPersUtil.getSymParamInBool("IGNORE_AUTO_LOGIN_TOKEN_HASHING")) {
         return valueToBeAssigned;
      } else {
         authTokenLogger.log(Level.SEVERE, "AuthTokenHandler :: checkBackwardCompatibility : Please update the mobile app.");
         throw new Exception("UNAUTHORIZED_ACCESS");
      }
   }

   public static String getAuthTokenForDevice(String deviceID) {
      JSONObject authTokenDetails = new JSONObject();
      String authTokenFromServer = "";

      try {
         Criteria authTokenMatchCrit = new Criteria(Column.getColumn("SSPMobileAuthToken", "DEVICE_ID"), deviceID, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMobileAuthToken", authTokenMatchCrit);
         authTokenDetails = getTableFirstRowAsJSON(dataObj, "SSPMobileAuthToken", authTokenDetails);
         if (authTokenDetails != null) {
            authTokenFromServer = authTokenDetails.optString("AUTH_TOKEN");
         }
      } catch (Exception var5) {
         authTokenLogger.log(Level.SEVERE, "Exception :: " + var5.getMessage(), (Throwable)var5);
      }

      return authTokenFromServer;
   }

   public static boolean isDeviceIDMappedWithAuthToken(String deviceID) {
      try {
         if (!StringUtil.isEmpty(deviceID)) {
            Criteria criteria = new Criteria(Column.getColumn("SSPMobileAuthToken", "DEVICE_ID"), deviceID, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPMobileAuthToken", criteria);
            if (!dataObj.isEmpty()) {
               return true;
            }
         }
      } catch (Exception var3) {
         authTokenLogger.log(Level.SEVERE, "Exception :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static void expireAndGenerateAuthToken(
      Long loginID, HttpSession session, HttpServletRequest request, JSONObject responseObj, boolean setTokenInRequestAttribute, boolean setTokenInSession
   ) throws Exception {
      JSONObject requestObj = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObj);
      MFAUtil.parseRequest(request, requestObj);
      expireAndGenerateAuthToken(loginID, session, requestObj, responseObj, setTokenInSession);
      if (setTokenInRequestAttribute) {
         String authToken = responseObj.getString("AUTH_TOKEN");
         request.setAttribute("AUTH_TOKEN", authToken);
         responseObj.remove("AUTH_TOKEN");
      }
   }

   public static void expireAndGenerateAuthToken(Long loginID, HttpSession session, JSONObject requestObject, JSONObject responseObj, boolean setTokenInSession) throws Exception {
      String deviceID = MobileUtil.isAutoLoginTokenHashSupportedNativeApp(requestObject) ? requestObject.optString("DEVICE_ID", null) : null;
      removeAuthTokenWithLoginID(loginID);
      generateAuthToken(loginID, deviceID, session, requestObject, responseObj, setTokenInSession);
   }

   public static void generateAuthToken(
      Long loginID, String deviceID, HttpSession session, HttpServletRequest request, JSONObject responseObj, boolean setTokenInSession
   ) throws Exception {
      JSONObject requestObj = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObj);
      MFAUtil.parseRequest(request, requestObj);
      generateAuthToken(loginID, deviceID, session, requestObj, responseObj, setTokenInSession);
   }

   public static void generateAuthToken(
      Long loginID, String deviceID, HttpSession session, JSONObject requestObject, JSONObject responseObj, boolean setTokenInSession
   ) throws Exception {
      if (MobileUtil.isAutoLoginTokenHashSupportedNativeApp(requestObject) || ADSSPPersUtil.getSymParamInBool("IGNORE_AUTO_LOGIN_TOKEN_HASHING")) {
         String authToken = generateAuthToken(loginID, deviceID, "");
         if (setTokenInSession) {
            session.setAttribute("IS_NEW_AUTH_TOKEN_GENERATED", true);
            session.setAttribute("AUTH_TOKEN", authToken);
         } else {
            responseObj.put("AUTH_TOKEN", authToken);
         }
      }
   }
}
