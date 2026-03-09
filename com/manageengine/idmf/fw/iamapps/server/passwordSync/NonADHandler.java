package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class NonADHandler extends IDMConstants {
   public static PasswordSynchronizer getPwdSyncInstance(long appId) throws Exception {
      String className = PasswordSyncHandler.getClassName(appId);
      return (PasswordSynchronizer)Class.forName(className).getConstructor(null).newInstance(null);
   }

   public static void getStatusObject(JSONObject status, String configId, Object pwdsyncStatus, long loginId, String endUserName) throws Exception {
      Long appId = (Long)IDMAppHandler.getAppConfigProperty(Long.parseLong(configId), "APP_ID");
      String providerName = (String)IDMAppHandler.getAppDetails(appId, "DISPLAY_NAME");
      String hostName = (String)status.remove(configId);
      hostName = hostName + "[" + I18N.getInstance().getBundle(loginId).getString(providerName) + "]";
      if (pwdsyncStatus instanceof JSONObject) {
         JSONObject result = (JSONObject)pwdsyncStatus;
         result.put("DOMAIN_USER_NAME", endUserName);
         result.put("HOST_NAME", hostName);
         result.put("APP_CONFIG_ID", configId);
         status.put(configId, result);
      } else if (pwdsyncStatus instanceof JSONArray) {
         JSONArray statusArray = (JSONArray)pwdsyncStatus;

         for (int arrayCount = 0; arrayCount < statusArray.length(); arrayCount++) {
            JSONObject result = (JSONObject)statusArray.get(arrayCount);
            String actualUserName = result.optString("ACTUAL_USER_NAME", null);
            result.put("DOMAIN_USER_NAME", actualUserName != null ? actualUserName : endUserName);
            result.put("HOST_NAME", hostName);
            result.put("APP_CONFIG_ID", configId);
            status.put(configId + '_' + arrayCount, result);
         }
      }
   }

   public static JSONObject resetPassword(String tempUsername, long policyId, String password, long loginId, long dirTypeId) throws Exception {
      JSONObject status = new JSONObject();
      JSONArray mappedAppConfigIds = PasswordSyncHandler.getMappedAppConfigIds(loginId);
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONArray mappedAppUserAcc = new JSONArray();
      int mappedAppsCount = 0;
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigDetails.length()];
      ArrayList<Long> autoLinkedAcc = PasswordSyncHandler.getAutoLinkedAppCIds();
      Iterator<String> configIds = mappedAppConfigDetails.keys();

      while (configIds.hasNext()) {
         String cId = configIds.next();
         JSONObject appConfigProps = mappedAppConfigDetails.getJSONObject(cId);
         Long pwdSyncModuleBit = IDMAppHandler.getModuleBitValue("PASSWORD_SYNC");
         if (!appConfigProps.has("MODULES") || (appConfigProps.getLong("MODULES") & pwdSyncModuleBit) == pwdSyncModuleBit) {
            IDMAPIFactory.getInstance();
            IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, Long.parseLong(cId));
            Long appConfigId = appConfigProps.getLong("APP_CONFIG_ID");
            Long appId = appConfigProps.getLong("APP_ID");
            appConfigProps.put("USER_LOGIN_ID", loginId);
            appConfigProps.put("NEW_PASSWORD", password);
            if (autoLinkedAcc != null && autoLinkedAcc.contains(appConfigId)) {
               String mappedUsername = tempUsername;
               String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, tempUsername);
               if (autoLinkedUserName != null) {
                  mappedUsername = autoLinkedUserName;
               }

               String mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
               appConfigProps.put("END_USER_NAME", mappedUsername);
               appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
               if (!appConfigProps.optString("APP_NAME", null).equalsIgnoreCase("ad") || IDMEntityMappedAppsHandler.isUserFoundInApp(appConfigProps)) {
                  pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "resetPassword");
                  mappedAppUserAcc.put(Long.parseLong(cId));
                  status.put(cId, appConfigProps.get("APPLICATION_NAME"));
               }
            } else if (isAccLinked) {
               String username = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
               appConfigProps.put("END_USER_NAME", username);
               String mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
               appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
               pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "resetPassword");
               mappedAppUserAcc.put(Long.parseLong(cId));
               status.put(cId, appConfigProps.get("APPLICATION_NAME"));
            }
         }
      }

      for (int i = 0; i < mappedAppConfigIds.length() && i < mappedAppsCount; i++) {
         pwdsync[i].doAction();
         Object pwdsyncStatus = pwdsync[i].getStatus();
         String endUserName = (String)pwdsync[i].getDetails("END_USER_NAME");
         String configId = mappedAppUserAcc.optString(i);
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static JSONObject resetPassword(String tempUsername, String password, JSONArray mappedAppConfigIds, long loginId, long dirTypeId) throws Exception {
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONObject status = new JSONObject();
      int mappedAppsCount = 0;
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigDetails.length()];

      for (int i = 0; i < mappedAppConfigIds.length(); i++) {
         JSONObject appConfigProps = (JSONObject)mappedAppConfigDetails.get(mappedAppConfigIds.optString(i));
         Long appConfigId = appConfigProps.getLong("APP_CONFIG_ID");
         Long appId = appConfigProps.getLong("APP_ID");
         status.put(mappedAppConfigIds.optString(i), appConfigProps.get("APPLICATION_NAME"));
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
         Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, mappedAppConfigIds.getLong(i));
         Boolean isAutoLinked = (Boolean)IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "IS_AUTO_LINKING_ENABLED");
         String mappedUsername = tempUsername;
         String mappedAppAttribute = null;
         JSONObject mappedAppAttributeList = new JSONObject();
         if (isAutoLinked) {
            String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, tempUsername);
            if (autoLinkedUserName != null) {
               mappedUsername = autoLinkedUserName;
            }

            mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
         } else if (isAccLinked) {
            mappedUsername = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
            mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
            mappedAppAttributeList = IDMAttributeHandler.getDefaultAppAttributeList(appId);
         }

         appConfigProps.put("USER_LOGIN_ID", loginId);
         appConfigProps.put("END_USER_NAME", mappedUsername);
         appConfigProps.put("NEW_PASSWORD", password);
         appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
         appConfigProps.put("MAPPED_APP_ATTRIBUTE_LIST", mappedAppAttributeList);
         pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "resetPassword");
      }

      for (int i = 0; i < mappedAppConfigIds.length() && i < mappedAppsCount; i++) {
         pwdsync[i].doAction();
         Object pwdsyncStatus = pwdsync[i].getStatus();
         String endUserName = (String)pwdsync[i].getDetails("END_USER_NAME");
         String configId = mappedAppConfigIds.optString(i);
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static JSONObject changePassword(Long policyId, String userName, String newPassword, long loginId, long dirTypeId) throws Exception {
      JSONObject status = new JSONObject();
      JSONArray mappedAppConfigIds = PasswordSyncHandler.getMappedAppConfigIds(loginId);
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONArray mappedAppUserAcc = new JSONArray();
      int mappedAppsCount = 0;
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigDetails.length()];
      ArrayList<Long> autoLinkedAcc = PasswordSyncHandler.getAutoLinkedAppCIds();
      Iterator<String> configIds = mappedAppConfigDetails.keys();

      while (configIds.hasNext()) {
         String cId = configIds.next();
         JSONObject appConfigProps = mappedAppConfigDetails.getJSONObject(cId);
         Long pwdSyncModuleBit = IDMAppHandler.getModuleBitValue("PASSWORD_SYNC");
         if (!appConfigProps.has("MODULES") || (appConfigProps.getLong("MODULES") & pwdSyncModuleBit) == pwdSyncModuleBit) {
            IDMAPIFactory.getInstance();
            IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, Long.parseLong(cId));
            Long appConfigId = appConfigProps.getLong("APP_CONFIG_ID");
            Long appId = appConfigProps.getLong("APP_ID");
            appConfigProps.put("USER_LOGIN_ID", loginId);
            appConfigProps.put("NEW_PASSWORD", newPassword);
            if (autoLinkedAcc != null && autoLinkedAcc.contains(appConfigId)) {
               String mappedUsername = userName;
               String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, userName);
               if (autoLinkedUserName != null) {
                  mappedUsername = autoLinkedUserName;
               }

               String mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
               appConfigProps.put("END_USER_NAME", mappedUsername);
               appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
               if (!appConfigProps.optString("APP_NAME", null).equalsIgnoreCase("ad") || IDMEntityMappedAppsHandler.isUserFoundInApp(appConfigProps)) {
                  pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "changePassword");
                  mappedAppUserAcc.put(Long.parseLong(cId));
                  status.put(cId, appConfigProps.get("APPLICATION_NAME"));
               }
            } else if (isAccLinked) {
               String mappedUserName = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
               appConfigProps.put("END_USER_NAME", mappedUserName);
               String mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
               appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
               pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "changePassword");
               mappedAppUserAcc.put(Long.parseLong(cId));
               status.put(cId, appConfigProps.get("APPLICATION_NAME"));
            }
         }
      }

      for (int i = 0; i < mappedAppConfigIds.length() && i < mappedAppsCount; i++) {
         pwdsync[i].doAction();
         Object pwdsyncStatus = pwdsync[i].getStatus();
         String endUserName = (String)pwdsync[i].getDetails("END_USER_NAME");
         String configId = mappedAppUserAcc.get(i).toString();
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static JSONObject changePassword(String tempUsername, String newPassword, JSONArray mappedAppConfigIds, long loginId, long dirTypeId) throws Exception {
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONObject status = new JSONObject();
      JSONArray mappedAppUserAcc = new JSONArray();
      int mappedAppsCount = 0;
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigIds.length()];
      ArrayList<Long> autoLinkedAcc = PasswordSyncHandler.getAutoLinkedAppCIds();

      for (int i = 0; i < mappedAppConfigIds.length(); i++) {
         JSONObject appConfigProps = (JSONObject)mappedAppConfigDetails.get(mappedAppConfigIds.optString(i));
         Long appConfigId = appConfigProps.getLong("APP_CONFIG_ID");
         Long appId = appConfigProps.getLong("APP_ID");
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
         Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, mappedAppConfigIds.getLong(i));
         appConfigProps.put("USER_LOGIN_ID", loginId);
         appConfigProps.put("NEW_PASSWORD", newPassword);
         if (autoLinkedAcc != null && autoLinkedAcc.contains(appConfigId)) {
            String mappedUsername = tempUsername;
            String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, tempUsername);
            if (autoLinkedUserName != null) {
               mappedUsername = autoLinkedUserName;
            }

            String mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
            appConfigProps.put("END_USER_NAME", mappedUsername);
            appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
            pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "changePassword");
            mappedAppUserAcc.put(mappedAppConfigIds.getLong(i));
            status.put(mappedAppConfigIds.optString(i), appConfigProps.get("APPLICATION_NAME"));
         } else if (isAccLinked) {
            String mappedUserName = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
            appConfigProps.put("END_USER_NAME", mappedUserName);
            String mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
            pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "changePassword");
            mappedAppUserAcc.put(mappedAppConfigIds.get(i));
            status.put(mappedAppConfigIds.get(i).toString(), appConfigProps.get("APPLICATION_NAME"));
            appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
         }
      }

      for (int ix = 0; ix < mappedAppConfigIds.length() && ix < mappedAppsCount; ix++) {
         pwdsync[ix].doAction();
         Object pwdsyncStatus = pwdsync[ix].getStatus();
         String endUserName = (String)pwdsync[ix].getDetails("END_USER_NAME");
         String configId = mappedAppUserAcc.get(ix).toString();
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static JSONObject unlockUser(String tempUsername, long policyId, long loginId, long dirTypeId) throws Exception {
      JSONObject status = new JSONObject();
      JSONArray mappedAppConfigIds = PasswordSyncHandler.getMappedAppConfigIds(loginId);
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONArray mappedAppUserAcc = new JSONArray();
      int mappedAppsCount = 0;
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigDetails.length()];
      Iterator<String> configIds = mappedAppConfigDetails.keys();

      while (configIds.hasNext()) {
         String cId = configIds.next();
         JSONObject appConfigProps = mappedAppConfigDetails.getJSONObject(cId);
         String providerName = appConfigProps.getString("PROVIDER_NAME");
         if (!providerName.equals("idm.iamapps.config.google")
            && !providerName.equals("idm.iamapps.config.office365")
            && !providerName.equals("idm.iamapps.config.sales_force_text")
            && !providerName.equals("idm.iamapps.config.zoho_text")
            && !providerName.equals("idm.iamapps.config.zendesk")
            && !providerName.equals("idm.iamapps.config.postgres")
            && !providerName.equals("idm.iamapps.config.oracle_ebs")) {
            Long pwdSyncModuleBit = IDMAppHandler.getModuleBitValue("PASSWORD_SYNC");
            if (!appConfigProps.has("MODULES") || (appConfigProps.getLong("MODULES") & pwdSyncModuleBit) == pwdSyncModuleBit) {
               ArrayList<Long> autoLinkedAcc = PasswordSyncHandler.getAutoLinkedAppCIds();
               String mappedUserName = null;
               IDMAPIFactory.getInstance();
               IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
               Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, Long.parseLong(cId));
               Long appConfigId = appConfigProps.getLong("APP_CONFIG_ID");
               Long appId = appConfigProps.getLong("APP_ID");
               String mappedAppAttribute = null;
               if (autoLinkedAcc != null && autoLinkedAcc.contains(appConfigId)) {
                  String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, tempUsername);
                  if (autoLinkedUserName != null) {
                     mappedUserName = autoLinkedUserName;
                  } else {
                     mappedUserName = tempUsername;
                  }

                  mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
               } else if (isAccLinked) {
                  mappedUserName = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
                  mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
               }

               if (mappedUserName != null) {
                  appConfigProps.put("END_USER_NAME", mappedUserName);
                  appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
                  appConfigProps.put("USER_LOGIN_ID", loginId);
                  if (!appConfigProps.optString("APP_NAME", null).equalsIgnoreCase("ad") || IDMEntityMappedAppsHandler.isUserFoundInApp(appConfigProps)) {
                     pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "unlockUser");
                     mappedAppUserAcc.put(Long.parseLong(cId));
                     status.put(cId, appConfigProps.get("APPLICATION_NAME"));
                  }
               }
            }
         }
      }

      for (int i = 0; i < mappedAppsCount; i++) {
         pwdsync[i].doAction();
         Object pwdsyncStatus = pwdsync[i].getStatus();
         String endUserName = (String)pwdsync[i].getDetails("END_USER_NAME");
         String configId = mappedAppUserAcc.get(i).toString();
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static JSONObject unlockUser(String tempUsername, JSONArray mappedAppConfigIds, long loginId, long dirTypeId) throws Exception {
      JSONObject mappedAppConfigDetails = PasswordSyncHandler.getMappedAppConfigDetails(mappedAppConfigIds, dirTypeId);
      JSONObject status = new JSONObject();
      PasswordSyncListener[] pwdsync = new PasswordSyncListener[mappedAppConfigIds.length()];
      ArrayList<Long> autoLinkedAcc = PasswordSyncHandler.getAutoLinkedAppCIds();
      JSONArray mappedAppsList = new JSONArray();
      int mappedAppsCount = 0;

      for (int i = 0; i < mappedAppConfigIds.length(); i++) {
         JSONObject appConfigProps = (JSONObject)mappedAppConfigDetails.get(mappedAppConfigIds.optString(i));
         String providerName = appConfigProps.getString("PROVIDER_NAME");
         if (!providerName.equals("idm.iamapps.config.google")
            && !providerName.equals("idm.iamapps.config.office365")
            && !providerName.equals("idm.iamapps.config.sales_force_text")
            && !providerName.equals("idm.iamapps.config.zoho_text")
            && !providerName.equals("idm.iamapps.config.zendesk")
            && !providerName.equals("idm.iamapps.config.postgres")
            && !providerName.equals("idm.iamapps.config.oracle_ebs")) {
            status.put(mappedAppConfigIds.optString(i), appConfigProps.get("APPLICATION_NAME"));
            IDMAPIFactory.getInstance();
            IDMApplicationsInterface idmApplicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
            Boolean isAccLinked = idmApplicationsInterface.isAccountLinked(loginId, mappedAppConfigIds.getLong(i));
            Long appConfigId = (Long)appConfigProps.get("APP_CONFIG_ID");
            Long appId = (Long)appConfigProps.get("APP_ID");
            String mappedUsername = null;
            String mappedAppAttribute = null;
            if (autoLinkedAcc != null && autoLinkedAcc.contains(appConfigId)) {
               String autoLinkedUserName = IDMEntityMappedAppsHandler.getMappedUserName(appConfigId, loginId, dirTypeId, tempUsername);
               if (autoLinkedUserName != null) {
                  mappedUsername = autoLinkedUserName;
               }

               mappedAppAttribute = IDMAttributeHandler.getMappedAttributeforApp(appConfigId);
            } else if (isAccLinked) {
               mappedUsername = idmApplicationsInterface.getLinkedAccountUserName(loginId, appConfigId);
               mappedAppAttribute = IDMAttributeHandler.getDefaultAppAttribute(appId);
            }

            if (mappedUsername == null) {
               mappedUsername = tempUsername;
            }

            appConfigProps.put("USER_LOGIN_ID", loginId);
            appConfigProps.put("END_USER_NAME", mappedUsername);
            appConfigProps.put("MAPPED_APP_ATTRIBUTE", mappedAppAttribute);
            mappedAppsList.put(mappedAppConfigIds.get(i));
            pwdsync[mappedAppsCount++] = new PasswordSyncListener(appConfigProps, "unlockUser");
         }
      }

      for (int ix = 0; ix < mappedAppsCount; ix++) {
         pwdsync[ix].doAction();
         Object pwdsyncStatus = pwdsync[ix].getStatus();
         String endUserName = (String)pwdsync[ix].getDetails("END_USER_NAME");
         String configId = mappedAppsList.get(ix).toString();
         getStatusObject(status, configId, pwdsyncStatus, loginId, endUserName);
      }

      return status;
   }

   public static boolean connectAccount(JSONObject host) throws Exception {
      Long appId = Long.valueOf(host.getString("APP_ID"));
      PasswordSynchronizer pwdsync = getPwdSyncInstance(appId);
      JSONObject mappedAttributeList = IDMAttributeHandler.getDefaultAppAttributeList(appId);
      host.put("MAPPED_APP_ATTRIBUTE_LIST", mappedAttributeList);
      host.put("MAPPED_APP_ATTRIBUTE", mappedAttributeList.optString("1", null));
      return pwdsync.connectAccount(host);
   }

   public static JSONObject getUserDetails(JSONObject host) throws Exception {
      Long appId = host.getLong("APP_ID");
      PasswordSynchronizer pwdsync = getPwdSyncInstance(appId);
      host.put("MAPPED_APP_ATTRIBUTE", IDMAttributeHandler.getDefaultAppAttribute(appId));
      return pwdsync.getUserDetails(host);
   }

   public static String htmlEscape(String str) {
      if (str != null) {
         String[] keys = new String[]{"&", ">", "<", "\""};
         String[] vals = new String[]{"&amp;", "&gt;", "&lt;", "&quot;"};

         for (int i = 0; i < keys.length; i++) {
            String s = keys[i];
            if (str.contains(s)) {
               str = str.replaceAll(s, vals[i]);
            }
         }
      }

      return str;
   }
}
