package com.manageengine.adssp.server.api.idmf;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.ConnectionHandler;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.directory.ad.IDMADAppAttributesImpl;
import com.manageengine.idmf.fw.iamapps.server.IDMAppAttribute;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractApplicationsImpl;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler.SCIM_OPERATION;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMApplicationsDataProviderImpl extends IDMAbstractApplicationsImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private static final String IDM_PS_LINKED_ACCOUNTS_TABLE = "SSPPSLinkedAccounts";
   private static final String SSP_APP_ACCESS_DETAILS_TABLE = "SSPAppAccessDetails";

   public String getProductAccessURL() {
      String accessUrl = AccessURLHandler.getAccessURL().toLowerCase();

      try {
         URL accessURL = new URL(accessUrl);
         int port = accessURL.getPort();
         if (port == 80 || port == 443) {
            URL newAccessURL = new URL(accessURL.getProtocol(), accessURL.getHost(), accessURL.getPath());
            accessUrl = newAccessURL.toString();
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getProductAccessURL method ", (Throwable)var5);
      }

      return accessUrl;
   }

   public boolean isHttpsEnabledInAccessUrl() {
      return AccessURLHandler.isHttpsEnabled();
   }

   public JSONObject getProxySettings() {
      return ConnectionHandler.getProxySettings();
   }

   public String getSamlURLPath(String appName, String configIdentifier, String urlFor) {
      String consPath = "/iamapps/sso" + urlFor;
      String appIdentityPath = (appName != null ? "/" + appName : "") + (configIdentifier != null ? "/" + configIdentifier : "");
      return consPath + appIdentityPath;
   }

   public Integer getDefaultSamlCertVal() {
      String validity = ADSSPPersUtil.getSyMParameter("SAML_CERT_VALIDITY");
      return validity != null ? Integer.valueOf(validity) : 2;
   }

   public Criteria getAppConfigListCritForEntityMapping() {
      return IDMEntityMappingDataAPI.getAppConfigListCritForEntityMapping();
   }

   public JSONObject getMappedADUserDetails(Long loginId, String logonName, ArrayList attributeList) throws Exception {
      JSONObject ADUserDetails = new JSONObject();

      try {
         String domainName = DomainHandler.getDomainName(loginId);
         Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         ArrayList<String> attrList = new ArrayList<>(new HashSet<>(attributeList));
         if (attributeList.contains("memberOf")) {
            if (!attributeList.contains("primaryGroupID")) {
               attrList.add("primaryGroupID");
            }

            if (!attributeList.contains("objectSID")) {
               attrList.add("objectSID");
            }
         }

         properties.put("REAL_TIME", true);
         Properties userDetails = UserUtil.getObjValList(logonName, properties, attrList);
         if (attributeList.contains("memberOfWithDN")) {
            ArrayList<String> attrArray = new ArrayList<>();
            attrArray.add("memberOf");
            attrList.add("primaryGroupID");
            attrList.add("objectSID");
            ArrayList userlist = UserUtil.getUserObjectList(logonName, domainName, attrArray, true, "samAccountName", true);
            Properties userprop = (Properties)userlist.get(0);
            if (userprop.containsKey("memberOf")) {
               userDetails.put("memberOfWithDN", userprop.get("memberOf"));
            }
         }

         for (int i = 0; i < attributeList.size(); i++) {
            String attrName = (String)attributeList.get(i);
            IDMADAppAttributesImpl idmADAppAttributesImpl = new IDMADAppAttributesImpl();
            boolean isMultiValued = (Boolean)idmADAppAttributesImpl.getAttributeProperty(idmADAppAttributesImpl.getAttributeId(attrName), "IS_MULTI_VALUED");
            Object value = null;
            ArrayList propValue = (ArrayList)userDetails.get(attrName);
            JSONArray userDetailsArr = new JSONArray();
            if (propValue != null && propValue.size() != 0) {
               for (int j = 0; j < propValue.size(); j++) {
                  userDetailsArr.put(propValue.get(j).toString());
               }
            } else if (attrName.equalsIgnoreCase("domainFlatName")) {
               Properties domainDetails = ADAuthHandler.getDomainDetails(domainName, "DOMAIN_NAME");
               String userDomainFlatName = domainDetails.getProperty("DOMAIN_FLAT_NAME");
               userDetailsArr.put(userDomainFlatName);
            } else if (attrName.equalsIgnoreCase("domainName")) {
               userDetailsArr.put(domainName);
            }

            if (!userDetailsArr.isEmpty()) {
               if (isMultiValued) {
                  Long maxLimit = Long.valueOf(ADSSPPersUtil.getSyMParameter("MAX_LIMIT_FOR_SAML_ASSERTION_MULTI_VALUED_ATTRIBUTE"));
                  IDMAppAttribute attr = new IDMAppAttribute(userDetailsArr, isMultiValued);
                  JSONArray attrValue = (JSONArray)attr.getAttribValue();
                  if (attrValue.length() > maxLimit) {
                     throw new Exception("idmf.iamapps.sso.saml.error.attribute_value_limit_exceeded");
                  }

                  value = attr;
               } else {
                  value = new IDMAppAttribute((String)userDetailsArr.get(0), isMultiValued);
               }
            }

            if (value != null) {
               ADUserDetails.put(attrName, value);
            }
         }

         return ADUserDetails;
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Exception in getMappedADUserDetails method ", (Throwable)var19);
         if (var19.getMessage().equalsIgnoreCase("idmf.iamapps.sso.saml.error.attribute_value_limit_exceeded")) {
            throw var19;
         } else {
            return ADUserDetails;
         }
      }
   }

   public JSONObject getMultiADDomainList(boolean isDataForAssignment) {
      JSONObject fieldValue = new JSONObject();
      JSONObject domainList = new JSONObject();

      try {
         JSONArray domainListArray = DomainHandler.getDomainListObject();
         if (isDataForAssignment) {
            fieldValue.put("OPTIONS", domainListArray);
         } else {
            for (int i = 0; i < domainListArray.length(); i++) {
               JSONObject domainData = domainListArray.getJSONObject(i);
               domainList.put(domainData.optString("SERVER_VALUE", null), domainData.optString("CLIENT_VALUE", null));
            }

            fieldValue.put("OPTIONS", domainList);
         }

         Credential userCredential = AuthUtil.getUserCredential();
         if (userCredential != null) {
            fieldValue.put("SELECTED_VALUE", DomainHandler.getDefaultDomain(userCredential.getLoginId()));
            if (!isDataForAssignment && !ADSSPRoleHandler.isADSSPUser(userCredential.getLoginId())) {
               fieldValue.put("HAS_ERROR", true);
               fieldValue.put("ERROR_OBJECT", JSONAPIUtil.getErrorObject("ads.nonad.pwdsync.activedirectory.need_super_admin"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getMultiADDomainList method ", (Throwable)var7);
      }

      return fieldValue;
   }

   public Long getDefaultDirectoryTypeId() {
      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFDirectoryTypes", new Criteria(Column.getColumn("IDMFDirectoryTypes", "TAG_NAME"), "ActiveDirectory", 0));
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("IDMFDirectoryTypes");
            return (Long)row.get("DIRECTORY_TYPE_ID");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getDefaultDirectoryTypeId method ", (Throwable)var3);
      }

      return null;
   }

   public boolean isDirectoriesConfigured(Long dirTypeID) {
      return true;
   }

   public String getDefaultDirSrcAttributeName(Long dirTypeId) {
      return "sAMAccountName";
   }

   public void linkAccount(JSONObject accountDetails) throws Exception {
      try {
         DataObject dataobject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("SSPPSLinkedAccounts");
         r.set("LOGIN_ID", accountDetails.get("LOGIN_ID"));
         r.set("APP_CONFIG_ID", accountDetails.get("APP_CONFIG_ID"));
         r.set("USER_NAME", accountDetails.get("USER_NAME"));
         dataobject.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dataobject);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in linkAccount method ", (Throwable)var4);
         throw var4;
      }
   }

   public void unLinkAccount(Long loginId, Long configId) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPSLinkedAccounts", "APP_CONFIG_ID"), configId, 0);
         c = c.and(Column.getColumn("SSPPSLinkedAccounts", "LOGIN_ID"), loginId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in unLinkAccount method ", (Throwable)var4);
         throw var4;
      }
   }

   public boolean isAccountLinked(Long loginId, Long pSConfigId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPSLinkedAccounts", "APP_CONFIG_ID"), pSConfigId, 0);
         c = c.and(Column.getColumn("SSPPSLinkedAccounts", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPPSLinkedAccounts", c);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isAccountLinked method ", (Throwable)var5);
      }

      return false;
   }

   public String getLinkedAccountUserName(Long loginId, Long pSConfigId) {
      String username = null;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPSLinkedAccounts", "APP_CONFIG_ID"), pSConfigId, 0);
         c = c.and(Column.getColumn("SSPPSLinkedAccounts", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPPSLinkedAccounts", c);
         Row r = dataObject.getFirstRow("SSPPSLinkedAccounts");
         username = (String)r.get("USER_NAME");
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getLinkedAccountUserName method ", (Throwable)var7);
      }

      return username;
   }

   public void checkAndDisableUnassignedConf() {
      try {
         SelectQuery policyQuery = new SelectQueryImpl(Table.getTable("SSPPSPolicies"));
         policyQuery.addSelectColumn(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"));
         DerivedColumn policyColumn = new DerivedColumn("APP_CONFIG_ID", policyQuery);
         policyColumn.setDataType("BIGINT");
         SelectQuery groupQuery = new SelectQueryImpl(Table.getTable("SSPGroupsAppAssignment"));
         groupQuery.addSelectColumn(Column.getColumn("SSPGroupsAppAssignment", "APP_CONFIG_ID"));
         DerivedColumn groupColumn = new DerivedColumn("APP_CONFIG_ID", groupQuery);
         groupColumn.setDataType("BIGINT");
         Criteria criteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), policyColumn, 9);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), groupColumn, 9));
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfig", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("IDMFAppConfig");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long appConfigId = (Long)row.get("APP_CONFIG_ID");
               IDMAppConfigurationHandler.setConfigStatus(appConfigId, false);
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in checkAndDisableUnassignedConf method ", (Throwable)var10);
      }
   }

   public void deleteADPwdSyncConfiguration(String domainName) {
      try {
         ArrayList configIds = new ArrayList();
         Criteria crit = new Criteria(new Column("IDMFAppConfigParams", "PARAM_NAME"), "DOMAIN_NAME", 0);
         crit = crit.and(new Criteria(new Column("IDMFAppConfigParams", "PARAM_VALUE"), domainName, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigParams", crit);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("IDMFAppConfigParams");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               configIds.add(String.valueOf((Long)r.get("APP_CONFIG_ID")));
            }
         }

         if (configIds.size() > 0) {
            String[] configIdsArr = configIds.toArray(new String[configIds.size()]);
            crit = new Criteria(new Column("IDMFAppConfig", "APP_ID"), 13, 0);
            crit = crit.and(new Criteria(new Column("IDMFAppConfig", "APP_CONFIG_ID"), configIdsArr, 8));
            CommonUtil.getPersistenceLite().delete(crit);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in deleteADPwdSyncConfiguration method ", (Throwable)var7);
      }
   }

   public JSONObject getSSORediectUrls() {
      JSONObject jspPath = new JSONObject();

      try {
         jspPath.put("SAML_RESP_FORM_JSP_PATH", "/jsp/selfservice/iamapps/sso/SSOSAMLLogin.jsp");
         jspPath.put("SAML_RESP_ERROR_JSP_PATH", "/jsp/selfservice/iamapps/sso/SSOSAMLError.jsp");
         jspPath.put("OAUTH_RESP_FORM_JSP_PATH", "/jsp/selfservice/iamapps/sso/OAuthFormPost.jsp");
         jspPath.put("OAUTH_RESP_ERROR_JSP_PATH", "/jsp/selfservice/iamapps/sso/OAuthError.jsp");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getSSORediectUrls method ", (Throwable)var3);
      }

      return jspPath;
   }

   public String getDefaultDirSrcAttributesforApp() {
      return "[{'ATTRIBUTE_NAME':'mail','DIRECTORY_TAG_NAME':'ActiveDirectory'}]";
   }

   public JSONObject getUserDetails(Long userId) {
      try {
         return ADSSPUserHandler.getLogonUserDetails(userId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getUserDetails method ", (Throwable)var3);
         return null;
      }
   }

   public JSONObject getUserLoginDetails(HttpServletRequest request) {
      JSONObject userLoginDetails = new JSONObject();

      try {
         userLoginDetails.put("IS_VALID_USER", false);
         Credential credential = AuthUtil.getUserCredential();
         if (credential != null) {
            Long loginId = credential.getLoginId();
            Boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(loginId);
            if (LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0 && !isADSSPUser) {
               try {
                  MFAUtil.consumeEMFALicenseIfNot(loginId, null, null);
               } catch (Exception var7) {
                  logger.log(Level.SEVERE, "Error while consuming Endpoint license for the user -" + var7.getMessage(), (Throwable)var7);
                  request.setAttribute("saml_error", "adssp.exception.java.license.emfa_purchase_restrict_array");
                  userLoginDetails.put("USERNAME", credential.getLoginName());
                  userLoginDetails.put("DOMAIN_NAME", credential.getDomainName());
                  userLoginDetails.put("LOGIN_ID", credential.getLoginId());
                  return userLoginDetails;
               }
            }

            if (!isADSSPUser) {
               userLoginDetails.put("USERNAME", credential.getLoginName());
               userLoginDetails.put("USER_DISPLAY_NAME", credential.getLoginName());
               userLoginDetails.put("DOMAIN_NAME", credential.getDomainName());
               userLoginDetails.put("LOGIN_ID", credential.getLoginId());
               userLoginDetails.put("ENTITY_ID", (Long)request.getSession().getAttribute("POLICY_ID"));
               userLoginDetails.put("DIRECTORY_TYPE_ID", this.getDefaultDirectoryTypeId());
               userLoginDetails.put("IS_VALID_USER", true);
            } else {
               request.setAttribute("saml_error", "ads.restapi.error.user_not_authorized");
               userLoginDetails.put("USERNAME", credential.getLoginName());
               userLoginDetails.put("USER_DISPLAY_NAME", credential.getLoginName());
               userLoginDetails.put("DOMAIN_NAME", credential.getDomainName());
               userLoginDetails.put("LOGIN_ID", credential.getLoginId());
            }
         } else {
            JSONObject samlReqData = new JSONObject();
            if (request.getParameter("SAMLRequest") != null) {
               samlReqData.put("SAMLRequest", request.getParameter("SAMLRequest"));
            }

            if (request.getParameter("RelayState") != null) {
               samlReqData.put("RelayState", request.getParameter("RelayState"));
            }

            if (samlReqData.length() > 0) {
               String ssoReqID = (String)request.getAttribute("SSO_REQ_ID");
               SSOSAMLHandler.storeRequestData(ssoReqID, samlReqData);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getUserLoginDetails method ", (Throwable)var8);
      }

      return userLoginDetails;
   }

   public void postActionOfSAMLLogin(HttpServletRequest request, HttpServletResponse response, JSONObject userLoginDetails) {
      try {
         Long objectId = userLoginDetails.getLong("ENTITY_ID");
         boolean isProductMFAEnabled = !MFAConfigurationHandler.getIdentityDetails(objectId, new JSONObject(), true, "LOGIN", "PRODUCT", true).isEmpty();
         boolean isSSOAuthBeforeLogin = "1"
            .equals(
               CommonUtil.getCookie(request, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN") != null ? CommonUtil.getCookie(request, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN") : "0"
            );
         if (isProductMFAEnabled && isSSOAuthBeforeLogin) {
            request.getSession().invalidate();
         }

         com.manageengine.adssp.server.util.CommonUtil.deleteCookie("APP_SSO_LOGIN_REQ_BEFORE_LOGIN", response);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in postActionOfSAMLLogin method ", (Throwable)var7);
      }
   }

   public void postOAuthLogin(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject userLoginDetails = this.getUserLoginDetails(request);
         Long objectId = userLoginDetails.getLong("ENTITY_ID");
         boolean isProductMFAEnabled = !MFAConfigurationHandler.getIdentityDetails(objectId, new JSONObject(), true, "LOGIN", "PRODUCT", true).isEmpty();
         boolean isSSOAuthBeforeLogin = "1"
            .equals(
               CommonUtil.getCookie(request, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN") != null ? CommonUtil.getCookie(request, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN") : "0"
            );
         if (isProductMFAEnabled && isSSOAuthBeforeLogin) {
            request.getSession().invalidate();
         }

         com.manageengine.adssp.server.util.CommonUtil.deleteCookie("APP_SSO_LOGIN_REQ_BEFORE_LOGIN", response);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in postOAuthLogin method ", (Throwable)var7);
      }
   }

   public String getCustomizedDate(Long time) {
      Long loginId = 1L;
      if (AuthUtil.getUserCredential() != null) {
         loginId = AuthUtil.getUserCredential().getLoginId();
      }

      ResourceBundleMgr rmGr = ResourceBundleMgr.getInstance();
      return TimeZoneUtil.getTimeInCustomFormat(time, loginId, rmGr.getLocale(rmGr.getUserLocaleId(loginId)));
   }

   public void postActionOfConfigDeletion(Long configId) {
      PrivilegeAuthorizer.Handler.setIAMAccess();
   }

   public boolean assignPolicyWhileAppAddition() {
      return true;
   }

   public boolean isBulkAssignmentSupported() {
      return false;
   }

   public boolean checkDomainNameValidation() {
      return false;
   }

   public JSONArray getAvailableAssignmentModules() {
      JSONArray availableModules = new JSONArray();
      availableModules.put("POLICY");
      return availableModules;
   }

   public IDMAppEntityInterface getInstanceForEntity(String selectedEntity) {
      IDMAppEntityInterface instance = null;
      if (selectedEntity.equalsIgnoreCase("POLICY")) {
         instance = IDMApplicationsPolicyEntityImpl.getInstance();
      } else if (selectedEntity.equalsIgnoreCase("GROUP")) {
         instance = IDMApplicationsGroupEntityImpl.getInstance();
      }

      return instance;
   }

   public boolean isAppAssignedForEntity(JSONObject userObject, Long appConfigId) {
      IDMAppEntityInterface policyEntityInterface = this.getInstanceForEntity("POLICY");
      return policyEntityInterface.isAppAssignedForEntity(userObject, appConfigId);
   }

   public boolean isValidOAuthReqUri(String configIdentifier) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthConfigProps", new Criteria(new Column("IDMFOAuthConfigProps", "OAUTH_CONFIG_IDENTIFIER"), configIdentifier, 0));
         return !dataObject.isEmpty();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
         return false;
      }
   }

   public JSONObject getOauthUserInfo(Long userId, Long appConfigId, JSONObject oauthUserAttributes, JSONObject oauthLoginAttributeList) {
      JSONObject userObject = new JSONObject();

      try {
         JSONObject userLogonDetails = ADSSPUserHandler.getLogonUserDetails(userId);
         String userName = userLogonDetails.optString("LOGON_NAME");
         Long dirTypeId = userLogonDetails.optLong("DIRECTORY_TYPE_ID");
         String mappedUsername = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, userId, dirTypeId, userName, new Boolean[0]);
         String upn = null;
         String mail = null;
         ArrayList<String> attributesList = new ArrayList<>();
         if (oauthUserAttributes != null) {
            Iterator<String> itr = oauthUserAttributes.keys();

            while (itr.hasNext()) {
               attributesList.add(oauthUserAttributes.optString(itr.next(), null));
            }
         }

         if (!attributesList.contains("userPrincipalName")) {
            attributesList.add("userPrincipalName");
         }

         if (!attributesList.contains("mail")) {
            attributesList.add("mail");
         }

         JSONObject attributeValues = this.getMappedADUserDetails(userId, userName, attributesList);
         if (oauthUserAttributes != null) {
            Iterator<String> iterator = oauthUserAttributes.keys();

            while (iterator.hasNext()) {
               String key = iterator.next();
               if (attributeValues.has(oauthUserAttributes.optString(key, null))) {
                  IDMAppAttribute attr = (IDMAppAttribute)attributeValues.get(oauthUserAttributes.optString(key, null));
                  if (attr.isMultiValued()) {
                     JSONArray attrValue = (JSONArray)attr.getAttribValue();
                     Long maxLimit = Long.valueOf(ADSSPPersUtil.getSyMParameter("MAX_LIMIT_FOR_SAML_ASSERTION_MULTI_VALUED_ATTRIBUTE"));
                     if (attrValue.length() > maxLimit) {
                        throw new Exception("idmf.iamapps.sso.oauth.error.claim_value_limit_exceeded");
                     }

                     userObject.put(key, attrValue);
                  } else {
                     String value = (String)attr.getAttribValue();
                     userObject.put(key, value);
                  }
               }
            }
         }

         if (attributeValues.has("userPrincipalName")) {
            IDMAppAttribute attr = (IDMAppAttribute)attributeValues.get("userPrincipalName");
            upn = (String)attr.getAttribValue();
         }

         if (attributeValues.has("mail")) {
            IDMAppAttribute attr = (IDMAppAttribute)attributeValues.get("mail");
            mail = (String)attr.getAttribValue();
         }

         userObject.put("email", mail != null ? mail : upn);
         userObject.put("name", userName);
         userObject.put("uid", userId);
         userObject.put("sub", mappedUsername != null ? mappedUsername : upn);
         userObject.put("preferred_username", mappedUsername != null ? mappedUsername : upn);
         Iterator<String> keys = oauthLoginAttributeList.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            String attribute = oauthLoginAttributeList.optString(key);
            if (mappedUsername != null && userObject.has(attribute)) {
               userObject.put(attribute, mappedUsername);
            }
         }

         userObject.put("STATUS", true);
      } catch (Exception var19) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var19);
      }

      return userObject;
   }

   public long auditApplicationAccess(HttpServletRequest request, JSONObject auditParams) {
      Long accessId = -1L;

      try {
         long timeStamp = System.currentTimeMillis();
         JSONObject hostDetails = com.manageengine.adssp.server.util.CommonUtil.getHostDetails(
            com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request)
         );
         auditParams.put("TIMESTAMP", timeStamp);
         auditParams.put("HOST", hostDetails.optString("host"));
         auditParams.put("IP", hostDetails.optString("ip"));
         accessId = super.auditApplicationAccess(request, auditParams);
         JSONObject userDetails = this.getUserLoginDetails(request);
         String domainName = userDetails.has("DOMAIN_NAME") ? userDetails.optString("DOMAIN_NAME") : auditParams.optString("DOMAIN_NAME");
         Long policyId = userDetails.has("ENTITY_ID") ? userDetails.optLong("ENTITY_ID") : auditParams.optLong("ENTITY_ID");
         Row sspAudit = new Row("SSPAppAccessDetails");
         sspAudit.set("ACCESS_ID", accessId);
         sspAudit.set("DOMAIN_NAME", domainName);
         sspAudit.set("POLICY_ID", policyId);
         sspAudit.set("POLICY_NAME", PolicyHandler.getPolicyName(policyId));
         sspAudit.set("TIMESTAMP", timeStamp);
         DataObject writableObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         writableObj.addRow(sspAudit);
         CommonUtil.getPersistence(new boolean[0]).add(writableObj);
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in auditApplicationAccess method :: ", (Throwable)var12);
      }

      return accessId;
   }

   public void addOAuthCookieSession(Long appConfigId, String oauthRequestId, HttpServletRequest request, HttpServletResponse response) {
      try {
         Credential credential = AuthUtil.getUserCredential();
         if (credential == null) {
            Cookie cookie = new Cookie("OAUTH_REQUEST_ID", oauthRequestId);
            cookie.setPath("/");
            cookie.setMaxAge(21600);
            if (request.isSecure()) {
               cookie.setSecure(true);
            }

            cookie.setHttpOnly(true);
            response.addCookie(cookie);
         } else {
            request.getSession().setAttribute("SSO_INITIATED_AFTER_AUTH", true);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error while adding  OAuthCookieSession " + var7.getMessage(), (Throwable)var7);
      }
   }

   public void deleteOAuthCookieSession(HttpServletRequest request, HttpServletResponse response) {
      try {
         Cookie oauthRequestCookie = new Cookie("OAUTH_REQUEST_ID", "");
         oauthRequestCookie.setMaxAge(0);
         response.addCookie(oauthRequestCookie);
         Cookie oauthCookie = new Cookie("OAUTH_SSO_LOGIN", "");
         oauthCookie.setMaxAge(0);
         response.addCookie(oauthCookie);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while deleting  OAuthCookieSession " + var5.getMessage(), (Throwable)var5);
      }
   }

   public String generatePassword(JSONObject details) {
      Long loginId = details.getLong("USER_LOGIN_ID");
      Long policyId = PolicyHandler.getPolicyId(loginId);
      Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
      return PasswordGenerator.generatePassword(policyId, domainDetails.getProperty("LOGIN_NAME"), domainDetails.getProperty("LOGIN_DOMAIN_NAME"));
   }

   public Boolean isTechnicianAuthorizedForApp(Long configId, JSONObject request) {
      try {
         JSONObject assignedPolicies = IDMEntityMappingDataAPI.getAssignedPolicies(configId, request);
         JSONObject assignedGroups = IDMEntityMappingDataAPI.getAssignedUnAssignedGroups(configId, request, true);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         if (assignedPolicies != null && assignedPolicies.length() != 0
            || assignedGroups != null && assignedGroups.length() != 0 && ADSSPRoleHandler.isAdminUser(loginId)) {
            String domainName = ADAuthHandler.getLoginUserDetails(loginId).getProperty("LOGIN_DOMAIN_NAME");
            if (domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
               return true;
            } else {
               JSONArray policyList = assignedPolicies.optJSONArray("data");
               JSONArray groupsList = assignedGroups.optJSONArray("data");
               return !policyList.isEmpty() || !groupsList.isEmpty();
            }
         } else {
            return false;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "::Exception in the isTechnicianAuthorizedForApp::" + var9.getMessage());
         return false;
      }
   }

   public Long getCurrentUserId() {
      Long loginId = 0L;

      try {
         if (AuthUtil.getUserCredential() != null) {
            loginId = AuthUtil.getUserCredential().getLoginId();
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error while getting current user Login ID :: " + var3.getMessage(), (Throwable)var3);
      }

      return loginId;
   }

   public boolean isScimAdvConfigSupported(Long appId) {
      Boolean isScimAdvSupported = false;
      JSONObject scimProps = IDMSCIMHandler.getSCIMProps(appId);
      if (scimProps != null) {
         isScimAdvSupported = scimProps.optLong("SUPPORTED_SCIM_OPERATIONS_BIT", -1L) != SCIM_OPERATION.CREATE_USER;
      }

      return isScimAdvSupported;
   }

   public boolean isUpdateUserAllowedWhileCreateUser() {
      return false;
   }

   public void auditUnassignedApplicationAccess(
      HttpServletRequest request, Long appConfigId, String loginName, String domainName, long policyId, boolean isSamlLogin
   ) {
      JSONObject auditParams = new JSONObject();
      auditParams.put("APP_CONFIG_ID", appConfigId);
      auditParams.put("USER_ID", ADSSPUserHandler.getLoginId(loginName, domainName));
      auditParams.put("USER_NAME", loginName);
      auditParams.put("TIMESTAMP", System.currentTimeMillis());
      auditParams.put("ACCESS_STATUS", false);
      auditParams.put("REMARKS", "idmf.iamapps.sso.saml.error.app_not_assigned");
      auditParams.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
      auditParams.put("IS_IDP_INITIATED", false);
      auditParams.put("MODULE", isSamlLogin ? "idmf.iamapps.module.sso.saml" : "idmf.iamapps.module.sso.oauth");
      auditParams.put("MODULE_NAME", isSamlLogin ? "SAML_SSO" : "OAUTH_SSO");
      auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(appConfigId).optString("APPLICATION_NAME"));
      auditParams.put("DOMAIN_NAME", domainName);
      auditParams.put("ENTITY_ID", policyId);
      this.auditApplicationAccess(request, auditParams);
   }

   public String getSSOReqID(HttpServletRequest request, HttpServletResponse response, String ssoModule) {
      String ssoReqId = null;

      try {
         Boolean ssoInitiatedAttribute = (Boolean)request.getSession().getAttribute("SSO_INITIATED_AFTER_AUTH");
         boolean ssoInitiatedAfterLogin = ssoInitiatedAttribute != null ? ssoInitiatedAttribute : false;
         if (ssoInitiatedAfterLogin) {
            return request.getParameter("SSO_REQ_ID");
         }

         if (ssoModule.equals("SAML")) {
            ssoReqId = CommonUtil.getCookie(request, "SAML_REQ_ID");
            com.manageengine.adssp.server.util.CommonUtil.deleteCookie("SAML_REQ_ID", response);
         } else {
            ssoReqId = CommonUtil.getCookie(request, "OAUTH_REQUEST_ID");
            com.manageengine.adssp.server.util.CommonUtil.deleteCookie("OAUTH_REQUEST_ID", response);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error while getting SSO Request ID :: " + var7.getMessage());
      }

      return ssoReqId;
   }

   public String getSSOInitURL(HttpServletRequest request, String ssoReqId, String ssoModule) {
      String url = null;

      try {
         Boolean ssoInitiatedAttribute = (Boolean)request.getSession().getAttribute("SSO_INITIATED_AFTER_AUTH");
         boolean ssoInitiatedAfterLogin = ssoInitiatedAttribute != null ? ssoInitiatedAttribute : false;
         if (ssoInitiatedAfterLogin) {
            url = request.getContextPath() + "/showLogin.cc?" + "SSO_REQ_ID" + "=" + ssoReqId + "&" + "SSO_MODULE" + "=" + ssoModule;
         } else {
            url = this.getProductAccessURL();
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error in getting sso init URL ::  " + var7.getMessage());
      }

      return url;
   }

   public boolean isSSOConfiguredForEntity(Long entityID) {
      boolean isSSOConfiguredForEntity = false;

      try {
         if (!ADSSPRoleHandler.isADSSPUser(entityID)) {
            ArrayList configIds = IDMEntityMappedAppsHandler.getMappedAppConfigIds(entityID);
            if (!configIds.isEmpty()) {
               SelectQuery getApplicationConfigParams = new SelectQueryImpl(Table.getTable("IDMFAppConfigParams"));
               Criteria appConfigParamsCriteria = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), configIds.toArray(), 8);
               appConfigParamsCriteria = appConfigParamsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
               getApplicationConfigParams.setCriteria(appConfigParamsCriteria);
               getApplicationConfigParams.addSelectColumn(Column.getColumn("IDMFAppConfigParams", "*"));
               DataObject appConfigParamsDO = CommonUtil.getPersistence(new boolean[0]).get(getApplicationConfigParams);
               if (!appConfigParamsDO.isEmpty()) {
                  Long samlModuleBit = IDMAppHandler.getModuleBitValue("SAML_SSO");
                  Long oauthSSOModuleBit = IDMAppHandler.getModuleBitValue("OAUTH_SSO");
                  Long bookMarkModuleBit = IDMAppHandler.getModuleBitValue("BOOKMARK");
                  Iterator it = appConfigParamsDO.getRows("IDMFAppConfigParams");

                  while (it.hasNext()) {
                     Row appConfigParamRow = (Row)it.next();
                     Long configuredModuleBit = Long.parseLong((String)appConfigParamRow.get("PARAM_VALUE"));
                     if ((configuredModuleBit & samlModuleBit) == samlModuleBit
                        || (configuredModuleBit & oauthSSOModuleBit) == oauthSSOModuleBit
                        || (configuredModuleBit & bookMarkModuleBit) == bookMarkModuleBit) {
                        isSSOConfiguredForEntity = true;
                        break;
                     }
                  }
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Error in getting Entity SSO applications ::  " + var13.getMessage());
      }

      return isSSOConfiguredForEntity;
   }

   public boolean isSSOLoginRequest(HttpServletRequest request) {
      boolean isProductMFAEnabled = !MFAConfigurationHandler.getIdentityDetails(
            (Long)request.getSession().getAttribute("POLICY_ID"), new JSONObject(), true, "LOGIN", "PRODUCT", true
         )
         .isEmpty();
      return isProductMFAEnabled && CommonUtil.getCookie(request, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN") != null;
   }

   public void setOauthInitCookies(HttpServletResponse response) {
      if (AuthUtil.getUserCredential() == null) {
         CommonUtil.setCookie(response, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN", "1", true);
      }
   }

   public boolean isACSValidationEnforcedForApp(Long appConfigId) {
      try {
         String notAllowedAppConfigIds = ADSSPPersUtil.getSyMParameter("EXCLUDE_APP_FROM_ACS_VALIDATION", true);
         if (!StringUtil.isEmpty(notAllowedAppConfigIds)) {
            JSONArray appConfigIds = new JSONArray(notAllowedAppConfigIds);

            for (int i = 0; i < appConfigIds.length(); i++) {
               if (appConfigId.equals(appConfigIds.getLong(i))) {
                  return false;
               }
            }
         }

         return true;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in checking if acs url validation enforced for application ::  " + var5.getMessage());
         return true;
      }
   }

   public Boolean removeAppFromAcsValidationExclusionList(Long appConfigID) {
      try {
         String notAllowedAppConfigIds = ADSSPPersUtil.getSyMParameter("EXCLUDE_APP_FROM_ACS_VALIDATION");
         if (!StringUtil.isEmpty(notAllowedAppConfigIds)) {
            JSONArray appConfigIds = new JSONArray(notAllowedAppConfigIds);

            for (int i = 0; i < appConfigIds.length(); i++) {
               if (appConfigID.equals(appConfigIds.getLong(i))) {
                  appConfigIds.remove(i);
                  if (appConfigIds.isEmpty()) {
                     ADSSPPersUtil.removeSyMParameter("EXCLUDE_APP_FROM_ACS_VALIDATION");
                  } else {
                     ADSSPPersUtil.updateSyMParameter("EXCLUDE_APP_FROM_ACS_VALIDATION", appConfigIds.toString());
                  }

                  return true;
               }
            }
         }

         return false;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in removing application to ACS validation  ::  " + var5.getMessage());
         return false;
      }
   }
}
