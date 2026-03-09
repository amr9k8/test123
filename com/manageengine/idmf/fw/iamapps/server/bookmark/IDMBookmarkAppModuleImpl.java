package com.manageengine.idmf.fw.iamapps.server.bookmark;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMBaseAppModuleImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMBookmarkAppModuleImpl extends IDMBaseAppModuleImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMBookmarkAppModuleImpl.class.getName());

   @Override
   public void preAdd(JSONObject configParams, boolean isUpdateConfig, boolean isCustomApp) throws Exception {
      if (!isCustomApp) {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria appPropsCrit = new Criteria(Column.getColumn("IDMFBookmarkAppProps", "APP_ID"), configParams.opt("APP_ID"), 0, false);
         DataObject appPropsDO = persistence.get("IDMFBookmarkAppProps", appPropsCrit);
         Row appProps = appPropsDO.getRow("IDMFBookmarkAppProps");
         String url = (String)appProps.get("APP_DEF_BASE_LOGIN_URL");
         String replacedUrl = url.replace("%DC%", configParams.optString("APP_DC"));
         configParams.put("APP_BASE_LOGIN_URL", replacedUrl);
      }
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria appPropsCrit = new Criteria(Column.getColumn("IDMFBookmarkAppConfigProps", "APP_CONFIG_ID"), configId, 0, false);
         DataObject appPropsDO = persistence.get("IDMFBookmarkAppConfigProps", appPropsCrit);
         if (appPropsDO.containsTable("IDMFBookmarkAppConfigProps")) {
            Row bookmarkProps = appPropsDO.getRow("IDMFBookmarkAppConfigProps");
            bookmarkProps.set("APP_BASE_LOGIN_URL", configParams.optString("APP_BASE_LOGIN_URL"));
            appPropsDO.updateRow(bookmarkProps);
            persistence.update(appPropsDO);
         } else if (!configParams.optString("APP_BASE_LOGIN_URL").isEmpty()) {
            Row bookmarkProps = new Row("IDMFBookmarkAppConfigProps");
            bookmarkProps.set("APP_CONFIG_ID", configId);
            bookmarkProps.set("APP_BASE_LOGIN_URL", configParams.optString("APP_BASE_LOGIN_URL"));
            appPropsDO.addRow(bookmarkProps);
            persistence.add(appPropsDO);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in postAdd :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   @Override
   public void getModuleAppConfigProps(Long configId, String appName, JSONObject attributes, Boolean isModuleEnabled, Boolean isClientProps) {
      try {
         Row appConfigRow = (Row)DBUtil.getRowFromTable("IDMFBookmarkAppConfigProps", "APP_CONFIG_ID", configId);
         if (appConfigRow != null) {
            String loginUrl = (String)appConfigRow.get("APP_BASE_LOGIN_URL");
            attributes.put("APP_BASE_LOGIN_URL", loginUrl);
            attributes.put("IS_BOOKMARK_ENABLED", isModuleEnabled);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while getting bookmark module config:: " + var8.getMessage(), (Throwable)var8);
      }
   }

   @Override
   public void constructIdpLoginUrl(Long appConfigId, JSONObject appConfigProps, String mappedUsername) {
      try {
         Row appConfigRow = (Row)DBUtil.getRowFromTable("IDMFBookmarkAppConfigProps", "APP_CONFIG_ID", appConfigId);
         String loginUrl = (String)appConfigRow.get("APP_BASE_LOGIN_URL");
         appConfigProps.put("APP_BASE_LOGIN_URL", loginUrl);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error while getting url for bookmark :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defAttributeColumn) {
      return "[{\"ATTRIBUTE_NAME\":\"sAMAccountName\",\"DIRECTORY_TAG_NAME\":\"ActiveDirectory\"}]";
   }

   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      if (configParams.optBoolean("IS_CUSTOM_APP", false) && IDMAppHandler.isMandatoryFieldEmpty(configParams, "APP_BASE_LOGIN_URL", isUpdateConfig)) {
         throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
      }
   }

   @Override
   public Long[] getModuleSupportedBit() {
      return IDMAppHandler.BOOKMARK_MODULE_SUPPORTED_BIT;
   }
}
