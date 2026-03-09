package com.manageengine.idmf.fw.iamapps.server.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.directory.IDMDirectoryUtils;
import com.manageengine.idmf.fw.iamapps.server.IDMAppAttribute;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLUtil;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMEntityMappedAppsHandler extends IDMConstants {
   private static final Logger LOGGER = Logger.getLogger(IDMEntityMappedAppsHandler.class.getName());

   public static JSONArray getEntityMappedAppList(long userId, JSONObject userDetails) {
      LOGGER.log(Level.INFO, "Getting Mapped app user accounts starts...");
      JSONArray mappedAppList = new JSONArray();

      try {
         int count = 0;
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         ArrayList<Long> appConfigIdList = getMappedAppConfigIds(userId);
         Long[] appConfigIds = appConfigIdList.toArray(new Long[appConfigIdList.size()]);
         Criteria appConfigCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), appConfigIds, 8, false);
         appConfigCriteria = appConfigCriteria.and(new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0));
         DataObject appConfigDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfig", appConfigCriteria);
         Iterator appConfigItr = appConfigDO.getRows("IDMFAppConfig");

         while (appConfigItr.hasNext()) {
            Boolean addHost = true;
            Row appConfigRow = (Row)appConfigItr.next();
            Long appConfigId = (Long)appConfigRow.get("APP_CONFIG_ID");
            Long appId = (Long)appConfigRow.get("APP_ID");
            String providerName = (String)IDMAppHandler.getAppDetails(appId, "DISPLAY_NAME");
            String appName = (String)IDMAppHandler.getAppDetails(appId, "APP_NAME");
            StringBuilder configuredModules = new StringBuilder();
            Long iamModulesConfigBit = Long.parseLong(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
            JSONObject moduleDetails = IDMAppHandler.getModulesBit();
            JSONObject appConfigProps = new JSONObject();
            appConfigProps.put("APP_CONFIG_ID", appConfigId);
            appConfigProps.put("APP_ID", appId);
            appConfigProps.put("APP_NAME", appName);
            appConfigProps.put("PROVIDER_NAME", providerName);
            String applicationName = (String)appConfigRow.get("APPLICATION_NAME");
            appConfigProps.put("APPLICATION_NAME", applicationName);
            appConfigProps.put("ICON_STYLE", IDMAppHandler.getAppDetails(appId, "ICON_STYLE"));
            appConfigProps.put("SP_BIG_ICON", appConfigRow.get("SP_BIG_ICON"));
            appConfigProps.put("SP_SMALL_ICON", appConfigRow.get("SP_SMALL_ICON"));
            appConfigProps.put("CONFIGURED_MODULES_BIT", iamModulesConfigBit);
            String mappedUserName = "-";
            Object isAutoLinkVal = IDMAttributeHandler.getAccMappingProperty(appConfigId, userDetails.getLong("DIRECTORY_TYPE_ID"), "IS_AUTO_LINKING_ENABLED");
            Boolean isAutoLink = isAutoLinkVal != null && (Boolean)isAutoLinkVal;
            appConfigProps.put("IS_AUTO_LINKING_ENABLED", isAutoLink);
            if (!isAutoLink) {
               appConfigProps.put("AUTH_MODE", IDMAppHandler.getAuthMode(appId));
               IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
               Boolean isAccountLinked = idmApplicationsInterface.isAccountLinked(userDetails.getLong("LOGIN_ID"), appConfigId);
               if (isAccountLinked) {
                  mappedUserName = idmApplicationsInterface.getLinkedAccountUserName(userDetails.getLong("LOGIN_ID"), appConfigId);
               }

               appConfigProps.put("IS_ACCOUNT_LINKED", isAccountLinked);
            } else {
               mappedUserName = getMappedUserName(
                  appConfigId, userDetails.optLong("LOGIN_ID"), userDetails.getLong("DIRECTORY_TYPE_ID"), userDetails.optString("LOGON_NAME")
               );
            }

            Iterator<String> moduleKeys = moduleDetails.keys();

            while (moduleKeys.hasNext()) {
               String key = moduleKeys.next();
               if ((moduleDetails.getLong(key) & iamModulesConfigBit) == moduleDetails.getLong(key)) {
                  if (!configuredModules.toString().equals("")) {
                     configuredModules.append(",");
                  }

                  if (key.equalsIgnoreCase("SCIM")) {
                     appConfigProps.put("IS_SCIM_ENABLED", true);
                  }

                  IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                  idmAppModuleInterface.constructIdpLoginUrl(appConfigId, appConfigProps, mappedUserName);
                  configuredModules.append(key);
               }
            }

            appConfigProps.put("MODULES", configuredModules.toString());
            appConfigProps.put("MAPPED_USER_NAME", mappedUserName);
            appConfigProps.put("DISP_USER_NAME", mappedUserName);
            appConfigProps.put("DISP_APPLICATION_NAME", applicationName);
            Long suppModulesBitForApp = (Long)IDMAppHandler.getAppProperty(appId, "SUPPORTED_MODULES_BIT");
            String hostLabelName = "idm.iamapps.app_config.fields.system_name";
            String hostName;
            if ((suppModulesBitForApp & moduleDetails.getLong("SAML_SSO")) != moduleDetails.getLong("SAML_SSO")
               && !appName.equals("ad")
               && !appName.equals("dynamicscrm")) {
               hostName = IDMAppHandler.getAppConfigParams(appConfigId, "HOST_NAME");
            } else {
               hostLabelName = "idm.iamapps.assign_policy.domain_name";
               hostName = IDMAppHandler.getAppConfigParams(appConfigId, "DOMAIN_NAME");
               appConfigProps.put("DOMAIN_NAME", hostName);
            }

            appConfigProps.put("HOST_LABEL_NAME", hostLabelName);
            appConfigProps.put("HOST_NAME", hostName);
            JSONArray entityList = idmApplicationsImpl.getAvailableAssignmentModules();

            for (int index = 0; index < entityList.length(); index++) {
               String entityType = entityList.getString(index);
               IDMAppEntityInterface entityInterface = idmApplicationsImpl.getInstanceForEntity(entityType);
               entityInterface.setAdditionalAppAttributes(appConfigId, appConfigProps);
            }

            if (appName.equalsIgnoreCase("ad")) {
               appConfigProps.put("PROVIDER_CLASS", IDMAppHandler.getPasswordSyncProperty(appId, "AUTHENTICATION_CLASS"));
               appConfigProps.put("USERNAME", mappedUserName);
               if (isAutoLink && !isUserFoundInApp(appConfigProps)) {
                  addHost = false;
               }

               if (appConfigProps.has("TARGET_USER_NAME")) {
                  appConfigProps.put("DISP_USER_NAME", StringUtil.htmlEscape(appConfigProps.optString("TARGET_USER_NAME", null)));
               }
            }

            if (addHost) {
               mappedAppList.put(count++, appConfigProps);
            }
         }
      } catch (Exception var33) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting entity mapped applications :: " + var33.getMessage(), (Throwable)var33);
      }

      LOGGER.log(Level.INFO, "Getting Mapped app user accounts ends...");
      return mappedAppList;
   }

   public static String getMappedUserName(Long appConfigId, Long loginId, Long dirTypeId, String logonName, Boolean... forSSOSAML) {
      try {
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         String directoryTagName = IDMAppHandler.getDirectoryTagName(dirTypeId);
         Object isAutoLinkedValue = IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "IS_AUTO_LINKING_ENABLED");
         boolean isAutoLinked = isAutoLinkedValue != null && (Boolean)isAutoLinkedValue;
         if (isAutoLinked) {
            Long appId = (Long)IDMAppHandler.getAppConfigProperty(appConfigId, "APP_ID");
            Long selModuleBit = Long.parseLong(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
            JSONArray mappedAttributes = IDMAttributeHandler.getMappedAttributeForDir(
               appConfigId, dirTypeId, IDMAppHandler.getSelModIdByPriority(selModuleBit), appId
            );
            JSONUtil.sortJSONArray(mappedAttributes, "PRIORITY", true);
            String[] srcAttributes = new String[0];
            ArrayList<String> srcAttribNames = new ArrayList<>();

            for (int i = 0; i < mappedAttributes.length(); i++) {
               JSONObject attribDetails = mappedAttributes.getJSONObject(i);
               String attrName = attribDetails.optString("ATTRIBUTE_NAME", null);
               if (!attribDetails.getBoolean("IS_CUSTOM")) {
                  srcAttribNames.add(attrName);
               }
            }

            srcAttribNames.add(idmApplicationsImpl.getDefaultDirSrcAttributeName(dirTypeId));
            srcAttribNames.toArray(srcAttributes);
            JSONObject userAttrDetails = directoryTagName.equalsIgnoreCase("ActiveDirectory")
               ? idmApplicationsImpl.getMappedADUserDetails(loginId, logonName, srcAttribNames)
               : IDMDirectoryUtils.getDirectoryMappedUserDetails(dirTypeId, loginId, logonName, srcAttribNames);
            StringBuilder mappedUserName = new StringBuilder();
            boolean isEmptyAttributes = true;
            String appName = (String)IDMAppHandler.getAppDetails(appId, "APP_NAME");
            Long configuredForModule = Long.parseLong(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
            Long ssoModuleBit = IDMAppHandler.getModuleBitValue("SAML_SSO");
            Boolean needsEncode = false;
            Boolean isSAMLSSO = forSSOSAML != null && forSSOSAML.length > 0 && forSSOSAML[0];

            for (int ix = 0; ix < mappedAttributes.length(); ix++) {
               JSONObject attribDetails = mappedAttributes.getJSONObject(ix);
               String attrName = attribDetails.optString("ATTRIBUTE_NAME", null);
               if (!attribDetails.getBoolean("IS_CUSTOM")) {
                  if (userAttrDetails.has(attrName)) {
                     IDMAppAttribute attr = (IDMAppAttribute)userAttrDetails.get(attrName);
                     String attribValue = (String)attr.getAttribValue();
                     if (attribValue.length() != 0) {
                        isEmptyAttributes = false;
                     }

                     if (isSAMLSSO && appName.equals("office365")) {
                        needsEncode = true;
                        if (directoryTagName.equalsIgnoreCase("ActiveDirectory") && attrName.equals("objectGUID")) {
                           attribValue = attribValue.substring(attribValue.indexOf("{") + 1, attribValue.indexOf("}"));
                           Object includeDomainName = IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "INCLUDE_DOMAIN_NAME");
                           if (mappedAttributes.length() == 1 && includeDomainName != null && !(Boolean)includeDomainName) {
                              attribValue = new String(Base64.getEncoder().encode(SSOSAMLUtil.asByteArray(UUID.fromString(attribValue))));
                              needsEncode = false;
                           } else {
                              attribValue = UUID.fromString(attribValue).toString();
                           }
                        }
                     }

                     mappedUserName.append(attribValue);
                  }
               } else {
                  mappedUserName.append(attrName);
               }
            }

            if (isEmptyAttributes) {
               LOGGER.log(Level.INFO, "Empty attributes found so reverting to sAMAccountName");
               IDMAppAttribute attrx = (IDMAppAttribute)userAttrDetails.get(idmApplicationsImpl.getDefaultDirSrcAttributeName(dirTypeId));
               String defaultAttrValue = (String)attrx.getAttribValue();
               mappedUserName = mappedUserName.append(defaultAttrValue);
            }

            JSONObject appConfigDetails = IDMAppConfigurationHandler.getAppConfigDetails(appConfigId);
            String appendDomainName = appConfigDetails.optString("HOST_NAME", appConfigDetails.optString("DOMAIN_NAME"));
            Object includeDomainName = IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "INCLUDE_DOMAIN_NAME");
            boolean excludeHostName = includeDomainName != null && !(Boolean)includeDomainName;
            if (!selModuleBit.equals(IDMAppHandler.getModuleBitValue("BOOKMARK"))
               && !excludeHostName
               && !StringUtil.isValidEmail(mappedUserName.toString(), new String[0])) {
               mappedUserName.append("@").append(getEmailSuffix(appendDomainName));
            }

            if (needsEncode) {
               mappedUserName = new StringBuilder(new String(Base64.getEncoder().encode(mappedUserName.toString().getBytes())));
            }

            return mappedUserName.toString();
         }
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, "Exception while getting mapped username :: " + var28.getMessage(), (Throwable)var28);
      }

      return null;
   }

   public static Boolean isUserFoundInApp(JSONObject host) {
      Boolean isUserFoundInAd = true;

      try {
         JSONObject userDetails = new JSONObject();
         String userName = host.optString("USERNAME", null);
         if (userName == null) {
            userName = host.optString("END_USER_NAME", null);
         }

         userDetails.put("END_USER_NAME", userName);
         userDetails.put("DOMAIN_NAME", host.optString("DOMAIN_NAME"));
         userDetails.put("IS_AUTO_LINKING_ENABLED", host.optString("IS_AUTO_LINKING_ENABLED"));
         userDetails.put("APP_CONFIG_ID", host.optString("APP_CONFIG_ID"));
         userDetails.put("APP_ID", host.optString("APP_ID"));
         Class providerHandler = Class.forName(host.optString("PROVIDER_CLASS"));
         Object obj = providerHandler.getConstructor(null).newInstance(null);
         Method action = providerHandler.getMethod("isUserFound", JSONObject.class);
         Object isUserFound = action.invoke(obj, userDetails);
         isUserFoundInAd = (Boolean)isUserFound;
         if (userDetails.has("TARGET_USER_NAME")) {
            host.put("TARGET_USER_NAME", userDetails.optString("TARGET_USER_NAME", null));
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while checking user is founded in application or not :: " + var8.getMessage(), (Throwable)var8);
      }

      return isUserFoundInAd;
   }

   public static String getEmailSuffix(String hostName) {
      String emailSuffix = hostName;

      try {
         URL url = new URL(hostName);
         emailSuffix = url.getHost();
         if (emailSuffix.indexOf("www") != -1) {
            emailSuffix = emailSuffix.substring(emailSuffix.indexOf("www") + 4);
         }
      } catch (MalformedURLException var3) {
         LOGGER.log(Level.INFO, "HostName was not in URL format and hence appending it as it is.");
      }

      return emailSuffix;
   }

   public static boolean isAppAssignedForEntity(Long loginId, Long appConfigId) {
      try {
         IDMApplicationsInterface applicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         return applicationsImpl.isAppAssignedForEntity(new JSONObject().put("LOGIN_ID", loginId), appConfigId);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return false;
      }
   }

   public static JSONArray removeExistingUsersFromList(Long configID, JSONArray userIDS) {
      JSONArray resultArray = new JSONArray();

      try {
         DataObject assignmentDObj = DBUtil.getDataObject("IDMFAppUserConfig", "APP_CONFIG_ID", configID);
         if (assignmentDObj.isEmpty()) {
            return userIDS;
         }

         for (int i = 0; i < userIDS.length(); i++) {
            long userID = userIDS.getLong(i);
            Row r = assignmentDObj.getRow("IDMFAppUserConfig", new Criteria(Column.getColumn("IDMFAppUserConfig", "USER_ID"), userID, 0));
            if (r == null) {
               resultArray.put(userID);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Error occured while removing users from assignment list" + var8.getMessage(), (Throwable)var8);
      }

      return resultArray;
   }

   public static ArrayList<Long> getAssignedUserIDS(Long configID) {
      ArrayList<Long> userIDS = new ArrayList<>();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("IDMFAppUserConfig"));
         query.addSelectColumn(Column.getColumn("IDMFAppUserConfig", "APP_CONFIG_ID"));
         query.addSelectColumn(Column.getColumn("IDMFAppUserConfig", "APP_MAPPING_ID"));
         query.addSelectColumn(Column.getColumn("IDMFAppUserConfig", "USER_ID"));
         query.setCriteria(new Criteria(Column.getColumn("IDMFAppUserConfig", "APP_CONFIG_ID"), configID, 0));
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator<Row> itr = dObj.getRows("IDMFAppUserConfig");

         while (itr.hasNext()) {
            Row r = itr.next();
            userIDS.add((Long)r.get("USER_ID"));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Error occurred while getting user id's from user assignment table :: " + var6.getMessage(), (Throwable)var6);
      }

      return userIDS;
   }

   public static JSONArray getMappedUserAccounts(Long policyId, JSONObject userDetails, String operation) {
      JSONArray hosts = new JSONArray();

      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
         JSONArray hostList = getEntityMappedAppList(userDetails.getLong("LOGIN_ID"), userDetails);

         for (int cid = 0; cid < hostList.length(); cid++) {
            JSONObject host = hostList.getJSONObject(cid);
            if (idmApplicationsInterface.isAllowHostDetails(host)) {
               String appName = host.optString("APP_NAME", null);
               if (!appName.equals("google")
                     && !appName.equals("office365")
                     && !appName.equals("dynamicscrm")
                     && !appName.equals("salesforce")
                     && !appName.equals("zoho")
                     && !appName.equals("zendesk")
                     && !appName.equals("postgres")
                     && !appName.equals("openldap")
                     && !appName.equals("oraebs")
                  || !operation.equals("unlock")) {
                  long appConfigId = host.getLong("APP_CONFIG_ID");
                  if (host.getBoolean("IS_AUTO_LINKING_ENABLED")) {
                     String autoLinkedUserName = getMappedUserName(
                        appConfigId, userDetails.getLong("LOGIN_ID"), userDetails.getLong("DIRECTORY_TYPE_ID"), userDetails.optString("LOGON_NAME", null)
                     );
                     if (autoLinkedUserName != null) {
                        host.put("USERNAME", autoLinkedUserName);
                     } else {
                        host.put("USERNAME", userDetails.optString("LOGON_NAME", null));
                     }

                     if (!host.optString("APP_NAME", null).equalsIgnoreCase("ad")) {
                        hosts.put(host);
                     } else if (isUserFoundInApp(host)) {
                        hosts.put(host);
                     }
                  } else if (idmApplicationsInterface.isAccountLinked(userDetails.getLong("LOGIN_ID"), appConfigId)) {
                     String userName = idmApplicationsInterface.getLinkedAccountUserName(userDetails.getLong("LOGIN_ID"), appConfigId);
                     host.put("USERNAME", userName);
                     hosts.put(host);
                  }
               }
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while getting mapped user accounts :: " + var12.getMessage(), (Throwable)var12);
      }

      LOGGER.log(Level.INFO, "linkedaccounts ... ", hosts);
      return hosts;
   }

   public static ArrayList getMappedAppConfigIds(long userId) {
      ArrayList<Long> appConfigIdList = new ArrayList<>();
      IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
      JSONArray entityList = applicationsInterface.getAvailableAssignmentModules();

      for (int index = 0; index < entityList.length(); index++) {
         String entityType = entityList.getString(index);
         IDMAppEntityInterface entityInterface = applicationsInterface.getInstanceForEntity(entityType);
         appConfigIdList.addAll(entityInterface.getMappedAppConfigIds(userId));
      }

      Set<Long> uniqueConfigIdList = new HashSet<>(appConfigIdList);
      return new ArrayList<>(uniqueConfigIdList);
   }
}
