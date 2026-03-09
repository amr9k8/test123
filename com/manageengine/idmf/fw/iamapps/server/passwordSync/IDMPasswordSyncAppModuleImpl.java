package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMBaseAppModuleImpl;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMPasswordSyncAppModuleImpl extends IDMBaseAppModuleImpl {
   private static Logger logger = Logger.getLogger(IDMPasswordSyncAppModuleImpl.class.getName());
   String[] passwordSyncConfigParams = new String[]{
      "HOST_NAME",
      "USER_NAME",
      "PASSWORD",
      "PORT_NO",
      "ENABLE_LDAP_SSL",
      "SERVICE_ACC_EMAIL",
      "P12_KEY",
      "SCHEMA_NAME",
      "SECURITY_KEY",
      "CLIENT_ID",
      "CLIENT_SECRET",
      "AUTH_TOKEN",
      "LDAP_PORT",
      "SSL_PORT",
      "DATABASE_NAME",
      "PROTOCOL",
      "SYSTEM_NUMBER",
      "AUTHENTICATION_TYPE",
      "LDAP_EXT_PWD_MODIFY",
      "ENCRYPT_METHOD",
      "PASSWORD_HASH_METHOD",
      "ORCL_CONNECTION_TYPE",
      "AZURE_AUTHENTICATION_TYPE",
      "AZURE_ENVIRONMENT",
      "TENANT_ID",
      "ORCL_CUSTOM_PKG_FOR_CP"
   };

   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      JSONArray moduleFields = IDMAppHandler.getModuleFields(configParams.optLong("APP_ID"), IDMAppHandler.PWD_SYNC_MODULE_FLAG);
      String appName = IDMAppHandler.getAppName(configParams.optLong("APP_ID"));

      for (int index = 0; index < moduleFields.length(); index++) {
         JSONObject fieldData = moduleFields.getJSONObject(index);
         String fieldName = fieldData.optString("FIELD_NAME");
         if (fieldData.optBoolean("IS_MANDATORY", true)) {
            if (appName.equalsIgnoreCase("mssql") && fieldName.equalsIgnoreCase("DOMAIN_NAME")) {
               if (configParams.optString("AUTHENTICATION_TYPE").equalsIgnoreCase("WIN")
                  && IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }
            } else if (!appName.equalsIgnoreCase("office365") && !appName.equalsIgnoreCase("dynamicscrm")) {
               if (IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }
            } else {
               if ((fieldName.equalsIgnoreCase("USERNAME") || fieldName.equalsIgnoreCase("PASSWORD"))
                  && configParams.optString("AZURE_AUTHENTICATION_TYPE").equalsIgnoreCase("PASS_AUTH")
                  && IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }

               if ((
                     fieldName.equalsIgnoreCase("CLIENT_ID")
                        || fieldName.equalsIgnoreCase("CLIENT_SECRET")
                        || fieldName.equalsIgnoreCase("TENANT_ID")
                        || fieldName.equalsIgnoreCase("AZURE_ENVIRONMENT")
                  )
                  && configParams.optString("AZURE_AUTHENTICATION_TYPE").equalsIgnoreCase("CLIENT_CREDENTIAL")
                  && IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }
            }
         }
      }

      String authClassName = (String)IDMAppHandler.getPasswordSyncProperty(configParams.getLong("APP_ID"), "AUTHENTICATION_CLASS");
      logger.log(Level.INFO, "class loading for authentication {0}", authClassName);
      Object cHandler = Class.forName(authClassName).newInstance();
      Method method = cHandler.getClass().getMethod("authenticate", JSONObject.class);
      method.invoke(cHandler, configParams);
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
      String appName = IDMAppHandler.getAppName(IDMAppHandler.getAppIdFromAppConfigId(configId));
      if (appName.equalsIgnoreCase("ad")) {
         Long moduleBit = IDMAppHandler.getModuleBitValue("PASSWORD_SYNC");
         IDMAppHandler.setAppConfigParam(
            configId, "ALLOW_PS_FOR_MULTI_MATCHED_USER_ACC", configParams.optString("ALLOW_PS_FOR_MULTI_MATCHED_USER_ACC", "true"), moduleBit
         );
         IDMAppHandler.setAppConfigParam(
            configId,
            "MULTI_MATCHED_USER_ACC_LIMIT",
            configParams.optString("MULTI_MATCHED_USER_ACC_LIMIT", IDMConstants.DEFAULT_MULTI_MATCHED_USER_ACC_LIMIT.toString()),
            moduleBit
         );
      }
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defaultAttribColumn) {
      try {
         Criteria pwdSyncPropsCriteria = new Criteria(Column.getColumn("IDMFPasswordSyncProps", "APP_ID"), appId, 0);
         DataObject pwdSyncPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFPasswordSyncProps", pwdSyncPropsCriteria);
         if (pwdSyncPropsDO.containsTable("IDMFPasswordSyncProps")) {
            Row pwdSyncPropRow = pwdSyncPropsDO.getFirstRow("IDMFPasswordSyncProps");
            if (pwdSyncPropRow.get(defaultAttribColumn) != null) {
               return (String)pwdSyncPropRow.get(defaultAttribColumn);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error occurred while getting default attribute for a module :: " + var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   @Override
   public String[] getModuleConfigParams() {
      return this.passwordSyncConfigParams;
   }

   @Override
   public Long[] getModuleSupportedBit() {
      return IDMAppHandler.PWD_SYNC_MODULE_SUPPORTED_BIT;
   }

   @Override
   public void removeModuleConfigParams(JSONObject configParams) {
      String appName = IDMAppHandler.getAppName(configParams.optLong("APP_ID"));
      String moduleName = IDMAppHandler.getModuleName(configParams.optLong("MODULES"));
      if ((appName.equalsIgnoreCase("office365") || appName.equalsIgnoreCase("dynamicscrm")) && moduleName.equalsIgnoreCase("PASSWORD_SYNC")) {
         String authType = configParams.optString("AZURE_AUTHENTICATION_TYPE");
         if (authType.equalsIgnoreCase("PASS_AUTH")) {
            configParams.remove("CLIENT_ID");
            configParams.remove("TENANT_ID");
            configParams.remove("CLIENT_SECRET");
            configParams.remove("AZURE_ENVIRONMENT");
         } else if (authType.equalsIgnoreCase("CLIENT_CREDENTIAL")) {
            configParams.remove("USER_NAME");
            configParams.remove("PASSWORD");
         }
      }
   }
}
