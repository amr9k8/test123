package com.manageengine.idmf.fw.iamapps.server.scim;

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
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMBaseAppModuleImpl;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppEntityInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.EnumUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMSCIMAppModuleImpl extends IDMBaseAppModuleImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMSCIMAppModuleImpl.class.getName());
   protected static boolean isSAMLRequiredForSCIMConfig = IDMAPIFactory.getIdmSCIMImpl().isSAMLRequiredForSCIMConfig();
   protected static boolean hasMaxLicenseCountField = IDMAPIFactory.getIdmSCIMImpl().hasMaxLicenseCountField();

   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      try {
         JSONArray moduleFields = IDMAppHandler.getModuleFields(configParams.optLong("APP_ID"), IDMAppHandler.SCIM_MODULE_FLAG);

         for (int index = 0; index < moduleFields.length(); index++) {
            JSONObject fieldData = moduleFields.getJSONObject(index);
            String fieldName = fieldData.optString("FIELD_NAME");
            if (fieldData.optBoolean("IS_MANDATORY", true) && IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         }

         IDMSCIMInterface idmscimInterface = IDMAPIFactory.getIdmSCIMImpl();
         if (isSAMLRequiredForSCIMConfig) {
            JSONObject modules = IDMAppHandler.getModulesBit();
            Long enabledModules = configParams.getLong("MODULES");
            if ((modules.getLong("SAML_SSO") & enabledModules) != modules.getLong("SAML_SSO")) {
               throw new Exception("idm.iamapps.app_config.saml_must_enable_alert");
            }
         }

         if (hasMaxLicenseCountField
            && configParams.has("APP_CONFIG_ID")
            && configParams.optLong("MAX_LICENSE_COUNT", -1L) != -1L
            && configParams.optLong("MAX_LICENSE_COUNT") <= idmscimInterface.getConsumedLicenseCount(configParams.optLong("APP_CONFIG_ID"))) {
            throw new Exception("idmf.app_config.scim.license_count_consumed.alert");
         } else {
            IDMSCIMHandler.fillSCIMDefaultProps(configParams.getLong("APP_ID"), configParams);
            boolean isValidScim = idmscimInterface.verifySCIMApiDetails(configParams);
            if (isValidScim) {
               configParams.put("IS_SCIM_ENABLED", isValidScim);
               configParams.put("IS_SCIM_VERIFIED", isValidScim);
            }
         }
      } catch (Exception var7) {
         throw new Exception(!var7.getMessage().equalsIgnoreCase("idmf.iamapps.scim.error.text") ? var7.getMessage() : "idmf.iamapps.scim.error.text");
      }
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
      try {
         boolean newEntry = true;
         List scimConfigPropsList = Arrays.asList(IDMSCIMConstants.SCIM_CONFIG_PROPS);
         Row configRow;
         DataObject configDO;
         if (isUpdateConfig) {
            Criteria configCrit = new Criteria(Column.getColumn("IDMFSCIMConfig", "APP_CONFIG_ID"), configId, 0, false);
            configDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSCIMConfig", configCrit);
            if (configDO.containsTable("IDMFSCIMConfig")) {
               configRow = configDO.getFirstRow("IDMFSCIMConfig");
               newEntry = false;
            } else {
               configRow = new Row("IDMFSCIMConfig");
               configRow.set("APP_CONFIG_ID", configId);
            }
         } else {
            configDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            configRow = new Row("IDMFSCIMConfig");
            configRow.set("APP_CONFIG_ID", configId);
         }

         for (int i = 0; i < scimConfigPropsList.size(); i++) {
            String propName = scimConfigPropsList.get(i).toString();
            if (configParams.has(propName)) {
               configRow.set(propName, configParams.get(propName));
            }
         }

         if (!newEntry) {
            configDO.updateRow(configRow);
            CommonUtil.getPersistence(new boolean[0]).update(configDO);
         } else {
            configDO.addRow(configRow);
            CommonUtil.getPersistence(new boolean[0]).add(configDO);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var11);
      }
   }

   @Override
   public void disable(JSONObject configParams) {
      try {
         Long appConfigID = configParams.getLong("APP_CONFIG_ID");
         DataObject scimConfigDObj = DBUtil.getDataObject("IDMFSCIMConfig", "APP_CONFIG_ID", appConfigID);
         if (scimConfigDObj.containsTable("IDMFSCIMConfig")) {
            Row scimConfigRow = scimConfigDObj.getFirstRow("IDMFSCIMConfig");
            if (scimConfigRow != null) {
               scimConfigRow.set("IS_SCIM_ENABLED", false);
               scimConfigDObj.updateRow(scimConfigRow);
               CommonUtil.getPersistence(new boolean[0]).update(scimConfigDObj);
            }

            Criteria scimApiKeyCrit = new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "SCIM_API_KEY", 0);
            scimApiKeyCrit = scimApiKeyCrit.and(Column.getColumn("IDMFAppConfigParams", "APP_CONFIG_ID"), appConfigID, 0);
            CommonUtil.getPersistence(new boolean[0]).delete(scimApiKeyCrit);
            configParams.put("SCIM_API_KEY", "");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while disabling scim :: ", (Throwable)var6);
      }
   }

   @Override
   public void handleAdvConfiguration(long appId, long appConfigId) {
      try {
         DataObject dO = DBUtil.getDataObject("IDMFUserProvisioningMapping", "APP_CONFIG_ID", appConfigId);
         if (dO.isEmpty()) {
            Long scimBit = IDMSCIMHandler.getSCIMProps(appId).getLong("SUPPORTED_SCIM_OPERATIONS_BIT");
            JSONArray directoryTypes = IDMAppHandler.getDirectoryTypes();
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

            for (int i = 0; i < directoryTypes.length(); i++) {
               JSONObject directory = directoryTypes.getJSONObject(i);
               Row r = new Row("IDMFUserProvisioningMapping");
               r.set("APP_CONFIG_ID", appConfigId);
               r.set("DIRECTORY_TYPE_ID", directory.getLong("DIRECTORY_TYPE_ID"));
               if ((scimBit & IDMSCIMConstants.CREATE_USER_BIT) == IDMSCIMConstants.CREATE_USER_BIT) {
                  r.set("IS_CREATE_ENABLED", true);
               }

               if ((scimBit & IDMSCIMConstants.DELETE_USER_BIT) == IDMSCIMConstants.DELETE_USER_BIT) {
                  r.set("IS_DELETE_ENABLED", true);
               }

               if ((scimBit & IDMSCIMConstants.UPDATE_USER_BIT) == IDMSCIMConstants.UPDATE_USER_BIT) {
                  r.set("IS_UPDATE_ENABLED", true);
               }

               dataObject.addRow(r);
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var12);
      }
   }

   @Override
   public void handleEntityAssignment(long appConfigID, String entitySelected, JSONObject requestData, JSONArray errorsArray) {
      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         if (!EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entitySelected)) {
            LOGGER.log(Level.INFO, "Unknown entity type :: {0}", entitySelected);
            throw new Exception("Unknown entity type");
         }

         new JSONArray();
         JSONArray selectedEntityIDS;
         if (requestData.has("SELECTED_ENTITIES")) {
            selectedEntityIDS = requestData.getJSONObject("SELECTED_ENTITIES").getJSONArray(entitySelected);
         } else {
            selectedEntityIDS = requestData.getJSONArray("SELECTED_ENTITY_IDS");
         }

         IDMAppEntityInterface applicationEntityInst = idmApplicationsImpl.getInstanceForEntity(entitySelected);
         applicationEntityInst.handleUserProvisioning(appConfigID, selectedEntityIDS, IDMSCIMHandler.SCIM_OPERATION.CREATE_USER, errorsArray);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var9);
      }
   }

   @Override
   public void handleEntityUnAssignment(long appConfigID, String entitySelected, JSONObject requestData, JSONArray errorsArray) {
      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         if (!EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entitySelected)) {
            LOGGER.log(Level.INFO, "Unknown entity type :: {0}", entitySelected);
            throw new Exception("Unknown entity type");
         }

         new JSONArray();
         JSONArray selectedEntityIDS;
         if (requestData.has("SELECTED_ENTITIES")) {
            selectedEntityIDS = requestData.getJSONObject("SELECTED_ENTITIES").getJSONArray(entitySelected);
         } else {
            selectedEntityIDS = requestData.getJSONArray("SELECTED_ENTITY_IDS");
         }

         IDMAppEntityInterface applicationEntityInst = idmApplicationsImpl.getInstanceForEntity(entitySelected);
         applicationEntityInst.handleUserProvisioning(appConfigID, selectedEntityIDS, IDMSCIMHandler.SCIM_OPERATION.DELETE_USER, errorsArray);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var9);
      }
   }

   @Override
   public void getModuleAppConfigProps(Long configId, String appName, JSONObject attributes, Boolean isModuleEnabled, Boolean isClientProps) {
      try {
         SelectQuery scimPropsQuery = new SelectQueryImpl(Table.getTable("IDMFSCIMConfig"));
         ArrayList<Column> scimPropsColumns = new ArrayList<>();
         String[] scimProps = !isClientProps ? IDMSCIMConstants.SCIM_EDITABLE_CONFIG_PROPS : IDMSCIMConstants.SCIM_CLIENT_CONFIG_PROPS;

         for (String scimColumn : scimProps) {
            scimPropsColumns.add(Column.getColumn("IDMFSCIMConfig", scimColumn));
         }

         scimPropsQuery.addSelectColumns(scimPropsColumns);
         scimPropsQuery.addSelectColumn(Column.getColumn("IDMFSCIMConfig", "APP_CONFIG_ID"));
         scimPropsQuery.setCriteria(new Criteria(Column.getColumn("IDMFSCIMConfig", "APP_CONFIG_ID"), configId, 0));
         DataObject scimPropsDO = CommonUtil.getPersistence(new boolean[0]).get(scimPropsQuery);
         if (scimPropsDO.containsTable("IDMFSCIMConfig")) {
            JSONUtil.getTableFirstRowInJSON(scimPropsDO, "IDMFSCIMConfig", attributes);
         }

         if (hasMaxLicenseCountField) {
            attributes.put("CONSUMED_LICENSE_COUNT", IDMAPIFactory.getIdmSCIMImpl().getConsumedLicenseCount(configId));
            if (attributes.optLong("MAX_LICENSE_COUNT", -1L) != -1L) {
               attributes.put("REMAINING_LICENSE_COUNT", attributes.optLong("MAX_LICENSE_COUNT") - attributes.optLong("CONSUMED_LICENSE_COUNT"));
               attributes.put("LICENSE_LIMIT_CONFIGURED", true);
            } else {
               attributes.remove("MAX_LICENSE_COUNT");
               attributes.put("LICENSE_LIMIT_CONFIGURED", false);
            }
         }

         attributes.put("IS_SCIM_ENABLED", isModuleEnabled);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting OAuth module configuration :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   @Override
   public void getDefaultConfigParams(List<String> moduleReplacableParams) {
      try {
         List scimDefRepProps = Arrays.asList(IDMSCIMConstants.SCIM_DEFAULT_REPLACEABLE_PROPS);
         moduleReplacableParams.addAll(scimDefRepProps);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defaultAttribColumn) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFSCIMProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSCIMProps", c);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("IDMFSCIMProps");
            if (r.get(defaultAttribColumn) != null) {
               return (String)r.get(defaultAttribColumn);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var7);
      }

      return null;
   }

   @Override
   public Long[] getModuleSupportedBit() {
      return IDMAppHandler.SCIM_MODULE_SUPPORTED_BIT;
   }
}
