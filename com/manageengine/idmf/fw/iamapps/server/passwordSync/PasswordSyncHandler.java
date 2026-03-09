package com.manageengine.idmf.fw.iamapps.server.passwordSync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PasswordSyncHandler {
   private static Logger logger = Logger.getLogger("IDMFLogger");

   public static String getClassName(long appId) throws Exception {
      Criteria pwdSyncPropsCriteria = new Criteria(Column.getColumn("IDMFPasswordSyncProps", "APP_ID"), appId, 0, false);
      DataObject pwdSyncPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFPasswordSyncProps", pwdSyncPropsCriteria);
      if (pwdSyncPropsDO.containsTable("IDMFPasswordSyncProps")) {
         Row pwdSyncPropRow = pwdSyncPropsDO.getFirstRow("IDMFPasswordSyncProps");
         return (String)pwdSyncPropRow.get("PASSWORD_SYNC_CLASS");
      } else {
         return "";
      }
   }

   public static JSONArray getMappedAppConfigIds(Long loginId) {
      JSONArray mappedAppConfigIds = new JSONArray();

      try {
         ArrayList appConfigIdList = IDMEntityMappedAppsHandler.getMappedAppConfigIds(loginId);

         for (int i = 0; i < appConfigIdList.size(); i++) {
            mappedAppConfigIds.put(appConfigIdList.get(i));
         }
      } catch (JSONException var4) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var4);
      }

      return mappedAppConfigIds;
   }

   public static JSONObject getMappedAppConfigDetails(JSONArray mappedAppConfigIds, Long dirTypeId) {
      JSONObject mappedConfigProps = new JSONObject();

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Long[] configIds = new Long[mappedAppConfigIds.length()];

         for (int i = 0; i < mappedAppConfigIds.length(); i++) {
            configIds[i] = mappedAppConfigIds.getLong(i);
         }

         Criteria appConfigCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configIds, 8, false);
         DataObject appConfigDO = persistence.get("IDMFAppConfig", appConfigCriteria);
         Iterator appConfigItr = appConfigDO.getRows("IDMFAppConfig");

         while (appConfigItr.hasNext()) {
            Row appConfigRow = (Row)appConfigItr.next();
            Long appConfigId = (Long)appConfigRow.get("APP_CONFIG_ID");
            Long appId = (Long)appConfigRow.get("APP_ID");
            String appName = (String)IDMAppHandler.getAppDetails(appId, "APP_NAME");
            Long iamModulesConfigBit = Long.parseLong(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
            JSONObject appConfigProps = new JSONObject();
            appConfigProps.put("APP_CONFIG_ID", appConfigId);
            appConfigProps.put("APP_ID", appId);
            appConfigProps.put("APP_NAME", appName);
            appConfigProps.put("PROVIDER_NAME", IDMAppHandler.getAppDetails(appId, "DISPLAY_NAME"));
            appConfigProps.put("APPLICATION_NAME", appConfigRow.get("APPLICATION_NAME"));
            appConfigProps.put("MODULES", iamModulesConfigBit);
            appConfigProps.put("PROVIDER_CLASS", getClassName(appId));
            appConfigProps.put("IS_AUTO_LINKING_ENABLED", (Boolean)IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "IS_AUTO_LINKING_ENABLED"));
            Criteria appConfigParamsCriteria = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0, false);
            DataObject appConfigParamsDO = persistence.get("IDMFAppConfigParams", appConfigParamsCriteria);
            Iterator appConfigParamsItr = appConfigParamsDO.getRows("IDMFAppConfigParams");

            while (appConfigParamsItr.hasNext()) {
               Row appConfigParamRow = (Row)appConfigParamsItr.next();
               if (!appConfigProps.has((String)appConfigParamRow.get("PARAM_NAME"))) {
                  appConfigProps.put((String)appConfigParamRow.get("PARAM_NAME"), appConfigParamRow.get("PARAM_VALUE"));
               }
            }

            mappedConfigProps.put(appConfigId.toString(), appConfigProps);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception occurred while getting mapped application configuration details :: " + var18.getMessage(), (Throwable)var18);
      }

      return mappedConfigProps;
   }

   public static ArrayList<Long> getAutoLinkedAppCIds() {
      try {
         ArrayList<Long> configIds = new ArrayList<>();
         Criteria accLinkingCriteria = new Criteria(Column.getColumn("IDMFAppConfigAccLinkSettings", "IS_AUTO_LINKING_ENABLED"), true, 0);
         DataObject accLinkingDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfigAccLinkSettings", accLinkingCriteria);
         if (accLinkingDO.containsTable("IDMFAppConfigAccLinkSettings")) {
            Iterator accLinkingItr = accLinkingDO.getRows("IDMFAppConfigAccLinkSettings");

            while (accLinkingItr.hasNext()) {
               Row accLinkingRow = (Row)accLinkingItr.next();
               configIds.add((Long)accLinkingRow.get("APP_CONFIG_ID"));
            }
         }

         return configIds;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception occurred while getting auto linked application ids :: " + var5.getMessage(), (Throwable)var5);
         return null;
      }
   }
}
