package com.manageengine.idmf.fw.iamapps.server.impl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.directory.IDMDirectory;
import com.manageengine.idmf.fw.directory.IDMDirectoryHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.user.IDMUser;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class IDMAbstractApplicationsImpl implements IDMApplicationsInterface {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractApplicationsImpl.class.getName());

   @Override
   public String getProductAccessURL() {
      return null;
   }

   @Override
   public JSONObject getProxySettings() {
      return null;
   }

   @Override
   public String getSamlURLPath(String appName, String configIdentifier, String urlFor) {
      return null;
   }

   @Override
   public Integer getDefaultSamlCertVal() {
      return 1;
   }

   @Override
   public boolean checkDomainNameValidation() {
      return true;
   }

   @Override
   public boolean assignPolicyWhileAppAddition() {
      return false;
   }

   @Override
   public boolean isBulkAssignmentSupported() {
      return true;
   }

   @Override
   public boolean isHttpsEnabledInAccessUrl() {
      return true;
   }

   @Override
   public Criteria getAppConfigListCritForEntityMapping() {
      return null;
   }

   @Override
   public Long getDefaultDirectoryTypeId() {
      return null;
   }

   @Override
   public String getDefaultDirSrcAttributesforApp() {
      return null;
   }

   @Override
   public boolean isDirectoriesConfigured(Long dirTypeID) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDirectories", new Criteria(Column.getColumn("IDMFDirectories", "DIRECTORY_TYPE_ID"), dirTypeID, 0));
         return dataObject.containsTable("IDMFDirectories");
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   @Override
   public JSONObject getMappedADUserDetails(Long loginId, String logonName, ArrayList attributeList) throws Exception {
      return null;
   }

   @Override
   public JSONObject getMultiADDomainList(boolean isDataForAssignment) {
      return null;
   }

   @Override
   public String getDefaultDirSrcAttributeName(Long dirId) {
      return null;
   }

   @Override
   public void linkAccount(JSONObject accountDetails) throws Exception {
   }

   @Override
   public void unLinkAccount(Long loginId, Long appConfigID) throws Exception {
   }

   @Override
   public String getCustomizedDate(Long time) {
      Date date = new Date(time);
      SimpleDateFormat format = new SimpleDateFormat(IDMCommonUtil.getCurrentDateFormat());
      format.setTimeZone(TimeZone.getTimeZone(IDMCommonUtil.getCurrentTimeZone()));
      return format.format(date);
   }

   @Override
   public boolean isAccountLinked(Long loginId, Long appConfigId) {
      return false;
   }

   @Override
   public String getLinkedAccountUserName(Long loginId, Long appConfigID) {
      return null;
   }

   @Override
   public boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      return false;
   }

   @Override
   public JSONObject getSSORediectUrls() {
      return null;
   }

   @Override
   public JSONObject getUserLoginDetails(HttpServletRequest request) {
      JSONObject userLoginDetails = new JSONObject();

      try {
         userLoginDetails.put("IS_VALID_USER", false);
         IDMUser user = IDMAPIFactory.getUserImpl().getCurrentUser();
         if (user != null) {
            JSONObject directoryType = IDMDirectoryHandler.getDirectoryTypeForDirectory(user.getDirectoryId());
            userLoginDetails.put("USERNAME", user.getLoginName());
            userLoginDetails.put("LOGIN_ID", user.getUserId());
            userLoginDetails.put("USER_DISPLAY_NAME", user.getDisplayName());
            userLoginDetails.put("ENTITY_ID", user.getUserId());
            userLoginDetails.put("DIRECTORY_TYPE_ID", directoryType.getLong("id"));
            userLoginDetails.put("IS_VALID_USER", true);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return userLoginDetails;
   }

   @Override
   public void postActionOfSAMLLogin(HttpServletRequest request, HttpServletResponse response, JSONObject userLoginDetails) {
   }

   @Override
   public void postOAuthLogin(HttpServletRequest request, HttpServletResponse response) {
   }

   @Override
   public long auditApplicationAccess(HttpServletRequest request, JSONObject auditParams) {
      try {
         Row appAccessAudit = new Row("IDMFAppAccessAudit");
         appAccessAudit.set("APP_CONFIG_ID", auditParams.optLong("APP_CONFIG_ID"));
         appAccessAudit.set("USER_ID", auditParams.opt("USER_ID"));
         appAccessAudit.set("USER_NAME", auditParams.opt("USER_NAME"));
         appAccessAudit.set("MODULE", auditParams.opt("MODULE"));
         appAccessAudit.set("TIMESTAMP", auditParams.has("TIMESTAMP") ? auditParams.optLong("TIMESTAMP") : System.currentTimeMillis());
         appAccessAudit.set("ACCESS_STATUS", auditParams.opt("ACCESS_STATUS"));
         appAccessAudit.set("REMARKS", auditParams.opt("REMARKS"));
         appAccessAudit.set("CLIENT_DETAILS", auditParams.opt("CLIENT_DETAILS"));
         appAccessAudit.set("IS_IDP_INITIATED", auditParams.opt("IS_IDP_INITIATED"));
         appAccessAudit.set("APPLICATION_NAME", auditParams.optString("APPLICATION_NAME"));
         if (auditParams.has("HOST")) {
            appAccessAudit.set("HOST", auditParams.optString("HOST"));
         }

         if (auditParams.has("IP")) {
            appAccessAudit.set("IP", auditParams.optString("IP"));
         }

         DataObject writableObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         writableObj.addRow(appAccessAudit);
         CommonUtil.getPersistence(new boolean[0]).add(writableObj);
         return (Long)appAccessAudit.get("ACCESS_ID");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while auditing application access ::", (Throwable)var5);
         return -1L;
      }
   }

   @Override
   public JSONArray getAvailableAssignmentModules() {
      return new JSONArray();
   }

   @Override
   public IDMAppEntityInterface getInstanceForEntity(String selectedEntity) {
      return null;
   }

   @Override
   public JSONObject getOauthUserInfo(Long userId, Long appConfigId, JSONObject requestedAttributes, JSONObject oauthLoginAttributeList) {
      JSONObject userObject = new JSONObject();

      try {
         IDMUser user = IDMAPIFactory.getUserImpl().getUser(userId);
         JSONObject directory = IDMDirectoryHandler.getDirectoryTypeForDirectory(user.getDirectoryId()).getJSONObject("attributes");
         String mappedUsername = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, userId, directory.getLong("DIRECTORY_TYPE_ID"), user.getLoginName());
         if (requestedAttributes == null) {
            userObject.put("uid", user.getUserId());
            userObject.put("email", user.getLoginName());
            userObject.put("name", user.getFirstName());
         } else {
            ArrayList<String> attributesList = new ArrayList<>();
            Iterator<String> itr = requestedAttributes.keys();

            while (itr.hasNext()) {
               attributesList.add(requestedAttributes.optString(itr.next(), null));
            }

            IDMDirectory directoryImpl = (IDMDirectory)Class.forName(directory.optString("IMPL_CLASS", null)).newInstance();
            JSONObject attributeValues = directoryImpl.getMappedUserDetails(userId, user.getLoginName(), attributesList);
            Iterator<String> iterator = requestedAttributes.keys();

            while (iterator.hasNext()) {
               String key = iterator.next();
               if (attributeValues.has(requestedAttributes.optString(key, null))) {
                  userObject.put(key, attributeValues.get(requestedAttributes.optString(key, null)));
               }
            }
         }

         Iterator<String> keys = oauthLoginAttributeList.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            String attribute = oauthLoginAttributeList.optString(key);
            if (mappedUsername != null && userObject.has(attribute)) {
               userObject.put(attribute, mappedUsername);
            }
         }

         userObject.put("sub", mappedUsername);
         userObject.put("preferred_username", mappedUsername);
         userObject.put("STATUS", user.getStatus().equalsIgnoreCase("ACTIVE"));
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
      }

      return userObject;
   }

   @Override
   public JSONObject getUserDetails(Long userId) {
      JSONObject userDetails = new JSONObject();

      try {
         IDMUser userObj = IDMAPIFactory.getUserImpl().getUser(userId);
         if (userObj != null) {
            userDetails.put("LOGIN_ID", userId);
            userDetails.put("LOGON_NAME", userObj.getLoginName());
            userDetails.put("FIRST_NAME", userObj.getFirstName());
            userDetails.put("LAST_NAME", userObj.getLastName());
            userDetails.put(
               "DIRECTORY_TYPE_ID",
               IDMDirectoryHandler.getDirectoryTypeForDirectory(userObj.getDirectoryId()).getJSONObject("attributes").opt("DIRECTORY_TYPE_ID")
            );
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while getting user details " + var4.getMessage(), (Throwable)var4);
      }

      return userDetails;
   }

   @Override
   public boolean isValidOAuthReqUri(String configIdentifier) {
      return false;
   }

   @Override
   public void handlePersistence(String configIdentifier) {
   }

   @Override
   public void addOAuthCookieSession(Long appConfigId, String oauthRequestId, HttpServletRequest request, HttpServletResponse response) {
      try {
         Cookie cookie = new Cookie("OAUTH_REQUEST_ID", oauthRequestId);
         cookie.setPath("/");
         cookie.setMaxAge(60);
         cookie.setHttpOnly(true);
         response.addCookie(cookie);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error while adding OAuthCookieSession :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   @Override
   public void deleteOAuthCookieSession(HttpServletRequest request, HttpServletResponse response) {
      try {
         Cookie oauthRequestCookie = new Cookie("OAUTH_REQUEST_ID", "");
         oauthRequestCookie.setMaxAge(0);
         response.addCookie(oauthRequestCookie);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while deleting OAuthCookieSession :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   @Override
   public boolean isAllowHostDetails(JSONObject appConfigDetails) {
      try {
         String enabledModules = appConfigDetails.optString("MODULES");
         if (enabledModules != null) {
            String[] modulesList = enabledModules.split(",");

            for (String moduleName : modulesList) {
               if (IDMAppHandler.ALLOW_HOST_LIST.optBoolean(moduleName)) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while deleting isAllowHostDetails :: " + var8.getMessage(), (Throwable)var8);
      }

      return false;
   }

   @Override
   public Boolean isTechnicianAuthorizedForApp(Long configId, JSONObject request) {
      return true;
   }

   @Override
   public String generatePassword(JSONObject details) {
      return null;
   }

   @Override
   public Long getCurrentUserId() {
      try {
         return IDMCommonUtil.getCurrentUser().getUserId();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error while getting current user id :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   @Override
   public boolean isScimAdvConfigSupported(Long appId) {
      return true;
   }

   @Override
   public boolean isUpdateUserAllowedWhileCreateUser() {
      return true;
   }

   @Override
   public String getSSOReqID(HttpServletRequest request, HttpServletResponse response, String ssoModule) {
      String ssoReqId = "";

      try {
         if (ssoModule.equals("OAUTH")) {
            ssoReqId = com.manageengine.ads.fw.util.CommonUtil.getCookie(request, "OAUTH_REQUEST_ID");
            Cookie delCookie = new Cookie("OAUTH_REQUEST_ID", "");
            delCookie.setMaxAge(0);
            response.addCookie(delCookie);
         } else if (ssoModule.equals("SAML")) {
            ssoReqId = com.manageengine.ads.fw.util.CommonUtil.getCookie(request, "SAML_REQ_ID");
            Cookie delCookie = new Cookie("SAML_REQ_ID", "");
            delCookie.setMaxAge(0);
            response.addCookie(delCookie);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error while getting sso request id :: " + var6.getMessage(), (Throwable)var6);
      }

      return ssoReqId;
   }

   @Override
   public String getSSOInitURL(HttpServletRequest request, String ssoReqId, String ssoModule) {
      return this.getProductAccessURL();
   }

   @Override
   public boolean isSSOConfiguredForEntity(Long entityID) {
      return true;
   }

   @Override
   public boolean isSSOLoginRequest(HttpServletRequest request) {
      return false;
   }

   @Override
   public void setOauthInitCookies(HttpServletResponse response) {
   }

   @Override
   public boolean isACSValidationEnforcedForApp(Long appConfigId) {
      return true;
   }

   @Override
   public Boolean removeAppFromAcsValidationExclusionList(Long appConfigId) {
      return true;
   }
}
