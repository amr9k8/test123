package com.manageengine.idmf.fw.iamapps.server.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.EnumUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAppConfigurationHandler {
   private static final Logger LOGGER = Logger.getLogger(IDMAppConfigurationHandler.class.getName());
   static String SAP_DESTINATION_NAME = "ABAP_AS_WITHOUT_POOL";
   static String GOOGLE_P12_FILE_FOLDER_NAME = "GoogleApps";
   static final String TYPE = IDMResources.ResourceType.IDM_APP_CONFIGURATION.getResType();

   public static void getAllAppConfigDetails(JSONArray data, JSONObject meta, int pageSize, int pageNumber, JSONObject searchCrit, JSONObject sortDetails) {
      try {
         SelectQuery appConfigQuery = new SelectQueryImpl(Table.getTable("IDMFAppConfig"));
         appConfigQuery.addSelectColumn(Column.getColumn("IDMFAppConfig", "*"));
         if (sortDetails != null && sortDetails.length() != 0) {
            String tableName = "IDMFAppConfig";
            String columnName = sortDetails.optString("COLUMN_NAME", "APPLICATION_NAME");
            if (columnName.equalsIgnoreCase("DISPLAY_NAME")) {
               tableName = "IDMFApplications";
            }

            appConfigQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, columnName), sortDetails.optBoolean("IS_ASCENDING", true)));
         } else {
            appConfigQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFAppConfig", "APPLICATION_NAME"), true));
         }

         Join confAppJoin = new Join("IDMFAppConfig", "IDMFApplications", new String[]{"APP_ID"}, new String[]{"APP_ID"}, 2);
         appConfigQuery.addJoin(confAppJoin);
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         Criteria appConfigCriteria = idmApplicationsImpl.getAppConfigListCritForEntityMapping();
         if (searchCrit != null && searchCrit.length() != 0) {
            Criteria criteria = null;
            String[] searchColumns = new String[]{"APPLICATION_NAME", "DISPLAY_NAME", "MODULE"};

            for (String column : searchColumns) {
               String searchData = searchCrit.optString(column, "");
               if (searchCrit.has(column) && !searchData.equalsIgnoreCase("")) {
                  Criteria searchCriteria = null;
                  String tableName = "IDMFAppConfig";
                  if (column.equalsIgnoreCase("DISPLAY_NAME")) {
                     tableName = "IDMFApplications";
                  }

                  if (column.equalsIgnoreCase("MODULE")) {
                     column = "MODULES";
                     Long selectedModule = Long.parseLong(searchCrit.optString("MODULE", null));
                     if (selectedModule == 0L) {
                        continue;
                     }

                     JSONObject modules = IDMAppHandler.getModulesBit();
                     Iterator<String> moduleKeys = modules.keys();

                     while (moduleKeys.hasNext()) {
                        String key = moduleKeys.next();
                        if ((modules.getLong(key) & selectedModule) == selectedModule) {
                           IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                           Long[] moduleSupportedBit = idmAppModuleInterface.getModuleSupportedBit();
                           searchCriteria = new Criteria(Column.getColumn(tableName, column), moduleSupportedBit, 8);
                        }
                     }
                  } else {
                     searchCriteria = new Criteria(
                        Column.getColumn(tableName, column),
                        searchData.replaceAll("\\\\", "\\\\\\\\").replaceAll("\\*", "\\\\*").replaceAll("\\?", "\\\\?"),
                        12,
                        false
                     );
                  }

                  criteria = criteria == null ? searchCriteria : criteria.and(searchCriteria);
               }
            }

            meta.put("IS_SEARCH_ENABLED", criteria != null);
            appConfigCriteria = appConfigCriteria == null ? criteria : appConfigCriteria.and(criteria);
         }

         if (appConfigCriteria != null) {
            appConfigQuery.setCriteria(appConfigCriteria);
         }

         if (pageSize > 0) {
            Integer totalCount = (int)DBUtilHandler.getTotalCount(appConfigQuery);
            JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
            Range range = DBUtil.constructRange(pageNumber, pageSize);
            appConfigQuery.setRange(range);
         }

         DataObject appConfigDO = CommonUtil.getPersistenceLite().get(appConfigQuery);
         JSONArray assignmentModuleList = idmApplicationsImpl.getAvailableAssignmentModules();
         if (appConfigDO.containsTable("IDMFAppConfig")) {
            Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            JSONArray moduleList = IDMAppHandler.getModulesList();
            Iterator appConfigItr = appConfigDO.getRows("IDMFAppConfig");

            while (appConfigItr.hasNext()) {
               Row appConfigRow = (Row)appConfigItr.next();
               Long configId = Long.parseLong(appConfigRow.get("APP_CONFIG_ID").toString());
               JSONObject idmAppConfigModelData = new JSONObject();
               idmAppConfigModelData.put("type", TYPE);
               idmAppConfigModelData.put("id", configId);
               JSONObject attributes = new JSONObject();
               attributes.put("APP_CONFIG_ID", configId);
               Long appId = Long.parseLong(appConfigRow.get("APP_ID").toString());
               attributes.put("APP_ID", appId);
               Criteria crit = new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appId, 0);
               Row row = persistence.get("IDMFApplications", crit).getFirstRow("IDMFApplications");
               String appName = row.get("APP_NAME").toString();
               attributes.put("APP_NAME", row.get("APP_NAME").toString());
               attributes.put("SERVICE_NAME", row.get("DISPLAY_NAME").toString());
               attributes.put("APPLICATION_NAME", appConfigRow.get("APPLICATION_NAME"));
               attributes.put("DESCRIPTION", appConfigRow.get("DESCRIPTION"));
               attributes.put("IS_ENABLED", (Boolean)appConfigRow.get("IS_ENABLED"));
               String formFields = (String)IDMAppHandler.getAppProperty(appId, "FORM_FIELDS");
               ArrayList securedFieldNames = formFields != null ? IDMAppHandler.getSecuredFieldNames(new JSONObject(formFields)) : new ArrayList();
               Criteria appConfigParamsCriteria = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), configId, 0);
               appConfigParamsCriteria = appConfigParamsCriteria.and(
                  new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), IDMConstants.APP_CONFIG_BLACK_LISTED_CLIENT_PARAMS, 9, false)
               );
               DataObject appConfigParamsDO = persistence.get("IDMFAppConfigParams", appConfigParamsCriteria);
               Iterator appConfigParamsItr = appConfigParamsDO.getRows("IDMFAppConfigParams");

               while (appConfigParamsItr.hasNext()) {
                  appConfigRow = (Row)appConfigParamsItr.next();
                  String paramName = (String)appConfigRow.get("PARAM_NAME");
                  attributes.put(paramName, securedFieldNames.contains(paramName) ? "" : appConfigRow.get("PARAM_VALUE"));
               }

               StringBuilder selectedModules = new StringBuilder();
               StringBuilder selectedModulesDisplayName = new StringBuilder();
               JSONArray selectedModulesArray = new JSONArray();

               for (int i = 0; i < moduleList.length(); i++) {
                  JSONObject moduleProps = moduleList.getJSONObject(i);
                  if ((attributes.getLong("MODULES") & moduleProps.getLong("MODULE_BIT")) == moduleProps.getLong("MODULE_BIT")) {
                     if (selectedModules.length() > 0) {
                        selectedModules.append(",");
                        selectedModulesDisplayName.append(",");
                     }

                     selectedModules.append(moduleProps.optString("MODULE_DISPLAY_NAME", null));
                     selectedModulesDisplayName.append(rb.getString(moduleProps.optString("MODULE_DISPLAY_NAME", null)));
                     selectedModulesArray.put(moduleProps.getInt("MODULE_BIT"));
                  }
               }

               attributes.put("SELECTED_MODULES", selectedModulesArray);
               attributes.put("SELECTED_MODULES_NAME", selectedModules.toString());
               attributes.put("SELECTED_MODULES_DISPLAY_NAME", selectedModulesDisplayName.toString());

               for (int ix = 0; ix < assignmentModuleList.length(); ix++) {
                  String entityName = assignmentModuleList.getString(ix);
                  attributes.put(
                     "MAPPED_FOR_" + entityName.toUpperCase() + "_COUNT", idmApplicationsImpl.getInstanceForEntity(entityName).getAssignedEntityCount(configId)
                  );
               }

               Long enabledModules = attributes.getLong("MODULES");
               JSONObject modules = IDMAppHandler.getModulesBit();
               Iterator<String> moduleKeys = modules.keys();

               while (moduleKeys.hasNext()) {
                  String key = moduleKeys.next();
                  Boolean isModuleEnabled = (modules.getLong(key) & enabledModules) == modules.getLong(key);
                  IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                  idmAppModuleInterface.getModuleAppConfigProps(configId, appName, attributes, isModuleEnabled, true);
               }

               idmAppConfigModelData.put("attributes", attributes);
               data.put(idmAppConfigModelData);
            }
         }
      } catch (Exception var38) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting all application configurations :: " + var38.getMessage(), (Throwable)var38);
      }
   }

   public static JSONObject getconfigDataAsJSONObj(Long configId) {
      JSONObject configData = new JSONObject();
      ArrayList<String> tableList = new ArrayList<>();
      tableList.add("IDMFAppConfig");
      tableList.add("IDMFAppConfigParams");
      tableList.add("IDMFApplications");
      boolean[] isLeftJoins = new boolean[tableList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria configCrit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configId, 0);
         SelectQuery query = QueryConstructor.get(tableList, isLeftJoins, configCrit);
         DataObject configDO = persistence.get(query);
         if (configDO.containsTable("IDMFAppConfig")) {
            configData.put("type", TYPE);
            configData.put("id", configId);
            Row configRow = configDO.getFirstRow("IDMFAppConfig");
            JSONObject attributes = new JSONObject();
            attributes.put("APP_CONFIG_ID", configId);
            Long appId = Long.parseLong(configRow.get("APP_ID").toString());
            attributes.put("APP_ID", appId);
            Criteria appCrit = new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appId, 0);
            Row appRow = persistence.get("IDMFApplications", appCrit).getFirstRow("IDMFApplications");
            String appName = appRow.get("APP_NAME").toString();
            attributes.put("APP_NAME", appRow.get("APP_NAME").toString());
            attributes.put("SERVICE_NAME", appRow.get("DISPLAY_NAME").toString());
            attributes.put("APPLICATION_NAME", configRow.get("APPLICATION_NAME"));
            attributes.put("DESCRIPTION", configRow.get("DESCRIPTION"));
            attributes.put("IS_ENABLED", (Boolean)configRow.get("IS_ENABLED"));
            String formFields = (String)IDMAppHandler.getAppProperty(appId, "FORM_FIELDS");
            ArrayList securedFieldNames = formFields != null ? IDMAppHandler.getSecuredFieldNames(new JSONObject(formFields)) : new ArrayList();
            Criteria configParamsCrit = new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), configId, 0);
            configParamsCrit = configParamsCrit.and(
               new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), IDMConstants.APP_CONFIG_BLACK_LISTED_CLIENT_PARAMS, 9, false)
            );
            DataObject configParamsDO = persistence.get("IDMFAppConfigParams", configParamsCrit);
            if (configParamsDO.containsTable("IDMFAppConfigParams")) {
               Iterator config = configParamsDO.getRows("IDMFAppConfigParams");

               while (config.hasNext()) {
                  Row configParamsRow = (Row)config.next();
                  String paramName = (String)configParamsRow.get("PARAM_NAME");
                  attributes.put(paramName, securedFieldNames.contains(paramName) ? "" : configParamsRow.get("PARAM_VALUE"));
               }
            }

            ADSResourceBundle rb = I18N.getInstance().getBundle();
            JSONArray moduleList = IDMAppHandler.getModulesList();
            StringBuilder selectedModules = new StringBuilder();
            StringBuilder selectedModulesDisplayName = new StringBuilder();
            JSONArray selectedModulesArray = new JSONArray();

            for (int i = 0; i < moduleList.length(); i++) {
               JSONObject moduleProps = moduleList.getJSONObject(i);
               if ((attributes.getLong("MODULES") & moduleProps.getLong("MODULE_BIT")) == moduleProps.getLong("MODULE_BIT")) {
                  if (selectedModules.length() > 0) {
                     selectedModules.append(",");
                     selectedModulesDisplayName.append(",");
                  }

                  selectedModules.append(moduleProps.optString("MODULE_DISPLAY_NAME", null));
                  selectedModulesDisplayName.append(rb.getString(moduleProps.optString("MODULE_DISPLAY_NAME", null)));
                  selectedModulesArray.put(moduleProps.getInt("MODULE_BIT"));
               }
            }

            attributes.put("SELECTED_MODULES", selectedModulesArray);
            attributes.put("SELECTED_MODULES_NAME", selectedModules.toString());
            attributes.put("SELECTED_MODULES_DISPLAY_NAME", selectedModulesDisplayName.toString());
            IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
            JSONArray assignmentModuleList = idmApplicationsImpl.getAvailableAssignmentModules();

            for (int ix = 0; ix < assignmentModuleList.length(); ix++) {
               String entityName = assignmentModuleList.getString(ix);
               attributes.put(
                  "MAPPED_FOR_" + entityName.toUpperCase() + "_COUNT", idmApplicationsImpl.getInstanceForEntity(entityName).getAssignedEntityCount(configId)
               );
            }

            Long enabledModules = attributes.getLong("MODULES");
            JSONObject modules = IDMAppHandler.getModulesBit();
            Iterator<String> moduleKeys = modules.keys();

            while (moduleKeys.hasNext()) {
               String key = moduleKeys.next();
               if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
                  Boolean isModuleEnabled = (modules.getLong(key) & enabledModules) == modules.getLong(key);
                  IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                  idmAppModuleInterface.getModuleAppConfigProps(configId, appName, attributes, isModuleEnabled, true);
               }
            }

            IDMAppHandler.resetConfiguredAppsAttr(appId, attributes.getLong("MODULES"), attributes);
            configData.put("attributes", attributes);
         }
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting application configurations :: " + var31.getMessage(), (Throwable)var31);
      }

      return configData;
   }

   public static boolean setConfigStatus(Long cId, boolean status) {
      boolean returnStatus = true;

      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria appConfigCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), cId, 0, false);
         DataObject appConfigDO = persistence.get("IDMFAppConfig", appConfigCriteria);
         Iterator appConfigItr = appConfigDO.getRows("IDMFAppConfig");

         while (appConfigItr.hasNext()) {
            Row appConfigRow = (Row)appConfigItr.next();
            appConfigRow.set("IS_ENABLED", status);
            appConfigDO.updateRow(appConfigRow);
         }

         persistence.update(appConfigDO);
      } catch (Exception var8) {
         returnStatus = false;
         LOGGER.log(Level.SEVERE, "Error occurred while setting configuration status :: " + var8.getMessage(), (Throwable)var8);
      }

      return returnStatus;
   }

   public static void deleteAppConfigData(Long appConfigId) {
      try {
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         JSONArray availableModules = idmApplicationsImpl.getAvailableAssignmentModules();
         boolean deleteEntityStatus = true;

         for (int i = 0; i < availableModules.length(); i++) {
            String entityName = availableModules.getString(i);
            if (EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entityName)) {
               boolean deleteStatus = idmApplicationsImpl.getInstanceForEntity(entityName).deleteEntityDetail(appConfigId);
               if (!deleteStatus) {
                  deleteEntityStatus = false;
               }
            }
         }

         if (deleteEntityStatus) {
            Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
            Long appId = (Long)IDMAppHandler.getAppConfigProperty(appConfigId, "APP_ID");
            if ((Boolean)IDMAppHandler.getAppProperty(appId, "IS_CUSTOM_APP")) {
               Criteria delCrit = new Criteria(Column.getColumn("UVHValues", "PATTERN"), "IDMApplications:APP_ID:" + appId, 0);
               persistence.delete(delCrit);
               delCrit = new Criteria(Column.getColumn("IDMFApplications", "APP_ID"), appId, 0, false);
               persistence.delete(delCrit);
            }

            Criteria delCrit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), appConfigId, 0, false);
            persistence.delete(delCrit);
            File gAppsConfigFile = new File(
               System.getProperty("user.dir") + File.separator + GOOGLE_P12_FILE_FOLDER_NAME + File.separator + appConfigId + ".p12"
            );
            File sapConfigFile = new File(System.getProperty("user.dir") + File.separator + SAP_DESTINATION_NAME + appConfigId + ".jcoDestination");
            if (gAppsConfigFile.exists()) {
               gAppsConfigFile.delete();
            } else if (sapConfigFile.exists()) {
               sapConfigFile.delete();
            }
         } else {
            LOGGER.log(Level.SEVERE, "Unable to delete app as some entities mapped to the app were not able to be deleted");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while deleting application configuration data :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static JSONObject getAppConfigDetails(Long appConfigId) {
      JSONObject configDetails = new JSONObject();

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFAppConfig");
         tablesList.add("IDMFAppConfigParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), appConfigId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, crit);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("IDMFAppConfig");
            configDetails.put("APPLICATION_NAME", row.get("APPLICATION_NAME"));
            if (dO.containsTable("IDMFAppConfigParams")) {
               Iterator params = dO.getRows("IDMFAppConfigParams", new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0));

               while (params.hasNext()) {
                  row = (Row)params.next();
                  configDetails.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
               }
            }
         }

         return configDetails;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting application configuration details :: " + var9.getMessage(), (Throwable)var9);
         return null;
      }
   }

   public static JSONObject getConfiguredAppDetails(Long appId) {
      JSONObject configuredAppDetails = new JSONObject();

      try {
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("IDMFAppConfig");
         tablesList.add("IDMFAppConfigParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria crit = new Criteria(Column.getColumn("IDMFAppConfig", "APP_ID"), appId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, crit);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!dO.isEmpty()) {
            Iterator config = dO.getRows("IDMFAppConfig");

            while (config.hasNext()) {
               Row row = (Row)config.next();
               JSONObject configDetails = new JSONObject();
               Long appConfigId = (Long)row.get("APP_CONFIG_ID");
               configDetails.put("APP_CONFIG_ID", appConfigId);
               configDetails.put("APPLICATION_NAME", row.get("APPLICATION_NAME"));
               configDetails.put("IS_ENABLED", row.get("IS_ENABLED"));
               if (dO.containsTable("IDMFAppConfigParams")) {
                  Iterator params = dO.getRows("IDMFAppConfigParams", new Criteria(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0));

                  while (params.hasNext()) {
                     row = (Row)params.next();
                     configDetails.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
                  }
               }

               configuredAppDetails.put(appConfigId.toString(), configDetails);
            }
         }

         return configuredAppDetails;
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting configured application details :: " + var12.getMessage(), (Throwable)var12);
         return null;
      }
   }

   public static boolean isAutoLinkingEnforced(Long configId) {
      JSONArray selectedModulesList = IDMAppHandler.getSuppportedModData(
         Long.parseLong(IDMAppHandler.getAppConfigParams(configId, "MODULES")), IDMAppHandler.getModulesList()
      );
      boolean isAutoLinkingEnabled = false;

      for (int index = 0; index < selectedModulesList.length(); index++) {
         if (selectedModulesList.getJSONObject(index).optBoolean("ENFORCE_AUTO_LINKING")) {
            return true;
         }
      }

      return isAutoLinkingEnabled;
   }

   public static boolean isAdvSettingsDisabled(Long appConfigId) {
      Boolean isAdvSettingsDisabled = false;
      if (appConfigId != -1L) {
         Long moduleBit = Long.valueOf(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
         if (moduleBit.equals(IDMAppHandler.getModuleBitValue("BOOKMARK"))) {
            isAdvSettingsDisabled = true;
         }
      }

      return isAdvSettingsDisabled;
   }

   public static boolean isModuleEnabled(Long appConfigId, String moduleName) {
      Boolean isModuleEnabled = false;
      Long enabledModules = Long.valueOf(IDMAppHandler.getAppConfigParams(appConfigId, "MODULES"));
      Long moduleBitValue = IDMAppHandler.getModuleBitValue(moduleName);
      if ((enabledModules & moduleBitValue) == moduleBitValue) {
         isModuleEnabled = true;
      }

      return isModuleEnabled;
   }
}
