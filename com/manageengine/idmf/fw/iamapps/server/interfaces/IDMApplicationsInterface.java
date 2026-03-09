package com.manageengine.idmf.fw.iamapps.server.interfaces;

import com.adventnet.ds.query.Criteria;
import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMApplicationsInterface {
   String getProductAccessURL();

   JSONObject getProxySettings();

   String getSamlURLPath(String var1, String var2, String var3);

   Integer getDefaultSamlCertVal();

   String getCustomizedDate(Long var1);

   boolean checkDomainNameValidation();

   boolean assignPolicyWhileAppAddition();

   boolean isBulkAssignmentSupported();

   boolean isHttpsEnabledInAccessUrl();

   Criteria getAppConfigListCritForEntityMapping();

   JSONObject getMultiADDomainList(boolean var1);

   JSONObject getMappedADUserDetails(Long var1, String var2, ArrayList var3) throws Exception;

   Long getDefaultDirectoryTypeId();

   boolean isDirectoriesConfigured(Long var1);

   String getDefaultDirSrcAttributeName(Long var1);

   void linkAccount(JSONObject var1) throws Exception;

   void unLinkAccount(Long var1, Long var2) throws Exception;

   boolean isAccountLinked(Long var1, Long var2);

   String getLinkedAccountUserName(Long var1, Long var2);

   boolean isAppAssignedForEntity(JSONObject var1, Long var2);

   String getDefaultDirSrcAttributesforApp();

   JSONObject getSSORediectUrls();

   JSONObject getUserLoginDetails(HttpServletRequest var1);

   void postActionOfSAMLLogin(HttpServletRequest var1, HttpServletResponse var2, JSONObject var3);

   void postOAuthLogin(HttpServletRequest var1, HttpServletResponse var2);

   long auditApplicationAccess(HttpServletRequest var1, JSONObject var2);

   JSONArray getAvailableAssignmentModules();

   IDMAppEntityInterface getInstanceForEntity(String var1);

   JSONObject getOauthUserInfo(Long var1, Long var2, JSONObject var3, JSONObject var4);

   boolean isValidOAuthReqUri(String var1);

   void handlePersistence(String var1);

   void addOAuthCookieSession(Long var1, String var2, HttpServletRequest var3, HttpServletResponse var4);

   void deleteOAuthCookieSession(HttpServletRequest var1, HttpServletResponse var2);

   boolean isAllowHostDetails(JSONObject var1);

   JSONObject getUserDetails(Long var1);

   Long getCurrentUserId();

   Boolean isTechnicianAuthorizedForApp(Long var1, JSONObject var2);

   String getSSOReqID(HttpServletRequest var1, HttpServletResponse var2, String var3);

   String getSSOInitURL(HttpServletRequest var1, String var2, String var3);

   boolean isSSOConfiguredForEntity(Long var1);

   String generatePassword(JSONObject var1);

   boolean isScimAdvConfigSupported(Long var1);

   boolean isUpdateUserAllowedWhileCreateUser();

   boolean isSSOLoginRequest(HttpServletRequest var1);

   void setOauthInitCookies(HttpServletResponse var1);

   boolean isACSValidationEnforcedForApp(Long var1);

   Boolean removeAppFromAcsValidationExclusionList(Long var1);
}
