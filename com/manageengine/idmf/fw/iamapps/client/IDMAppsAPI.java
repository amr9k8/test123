package com.manageengine.idmf.fw.iamapps.client;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppModuleInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLMetaDataUtil;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMHandler;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.EnumUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMAppsAPI extends IDMConstants {
   private static final Logger LOGGER = Logger.getLogger(IDMAppsAPI.class.getName());
   private static IDMAppsAPI instance = null;

   public static synchronized IDMAppsAPI getInstance() {
      if (instance == null) {
         instance = new IDMAppsAPI();
      }

      return instance;
   }

   public static JSONObject getIDMAppConfigDetails(JSONObject request) throws Exception {
      try {
         JSONArray data = new JSONArray();
         JSONObject meta = new JSONObject();
         IDMAppConfigurationHandler.getAllAppConfigDetails(
            data,
            meta,
            request.optInt("PAGE_SIZE", 25),
            request.optInt("PAGE_NUMBER", 1),
            request.optJSONObject("SEARCH"),
            request.optJSONObject("SORT_DETAILS")
         );
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         meta.put("IS_HTTPS_ENABLED", idmApplicationsImpl.isHttpsEnabledInAccessUrl());
         return JSONAPIUtil.getResourceObject(data, meta);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting application configuration details :: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static JSONObject getIDMAppConfiguration(JSONObject request) throws Exception {
      try {
         JSONObject data = request.getJSONObject("data");
         Long configId = data.getLong("id");
         return IDMAppHandler.isAppDisabled(configId)
            ? getErrorObject("idmf.common.user.unauthorized")
            : JSONAPIUtil.getResourceObject(IDMAppConfigurationHandler.getconfigDataAsJSONObj(configId));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return null;
      }
   }

   public static JSONObject getIDMApplicationDetails(JSONObject request) throws Exception {
      try {
         String appType = request.optString("APP_TYPE", "all");
         return JSONAPIUtil.getResourceObject(IDMAppHandler.getApplications(appType));
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getIDMApplicationModules(JSONObject request) {
      try {
         return JSONAPIUtil.getResourceObject(IDMAppHandler.getApplicationModules());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting IDM Application modules :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getIDMAppCategories(JSONObject request) throws Exception {
      try {
         return JSONAPIUtil.getResourceObject(IDMAppHandler.getIDMAppCategories());
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getAvailableAssignmentModules(JSONObject request) {
      JSONObject resp = new JSONObject();

      try {
         JSONObject attributes = new JSONObject();
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         JSONArray moduleList = idmApplicationsImpl.getAvailableAssignmentModules();

         for (int i = 0; i < moduleList.length(); i++) {
            String entityName = moduleList.getString(i);
            if (EnumUtils.isValidEnum(IDMAppHandler.EntityMapping.class, entityName)) {
               IDMAppHandler.EntityMapping enumVal = IDMAppHandler.EntityMapping.valueOf(entityName);
               attributes.put(enumVal.getDefaultBooleanAttribute(), true);
            }
         }

         attributes.put("ASSIGN_POLICY_WHILE_APP_ADDITION", IDMAPIFactory.getIdmApplicationsImpl().assignPolicyWhileAppAddition());
         attributes.put("IS_BULK_ASSIGNMENT_SUPPORTED", IDMAPIFactory.getIdmApplicationsImpl().isBulkAssignmentSupported());
         attributes.put("DOMAINS_LIST", IDMAPIFactory.getIdmApplicationsImpl().getMultiADDomainList(true));
         resp = JSONAPIUtil.getResourceObject(
            JSONAPIUtil.getResourceObject(IDMResources.ResourceType.IDM_APP_ASSIGMENT_MODULE.getResType(), "current", attributes, null)
         );
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while fetching assignment modules :: " + var8.getMessage(), (Throwable)var8);
      }

      return resp;
   }

   public static JSONObject updateIDMAppConfigDetails(JSONObject request) throws Exception {
      JSONArray errorsArray = new JSONArray();

      try {
         JSONObject data = request.getJSONObject("data");
         Long configId = null;
         if (data.has("id")) {
            configId = data.getLong("id");
            if (!IDMAppHandler.isTechnicianAuthorizedForApp(configId, request) || IDMAppHandler.isAppDisabled(configId)) {
               return getErrorObject("idmf.common.user.unauthorized");
            }
         }

         JSONObject attributes = data.getJSONObject("attributes");
         JSONObject appProps = data.has("relationships") ? data.getJSONObject("relationships").optJSONObject("app") : null;
         boolean isUpdateConfig = data.has("id");
         JSONObject appData = new JSONObject();
         JSONObject configParams = new JSONObject(attributes.toString());
         JSONObject modules = IDMAppHandler.getModulesBit();
         boolean hasModuleEdited = false;
         if (isUpdateConfig) {
            appData.put("APP_CONFIG_ID", data.getLong("id"));
            configParams.put("APP_CONFIG_ID", data.getLong("id"));
            hasModuleEdited = configParams.has("MODULES");
            JSONObject oldConfigProps = IDMAppHandler.getConfigProps(data.getLong("id"));
            Long enabledModules = configParams.has("MODULES") ? configParams.getLong("MODULES") : oldConfigProps.getLong("MODULES");
            List<String> moduleReplacableParams = new ArrayList<>();
            Iterator<String> moduleKeys = modules.keys();

            while (moduleKeys.hasNext()) {
               String key = moduleKeys.next();
               if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
                  IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                  idmAppModuleInterface.getDefaultConfigParams(moduleReplacableParams);
               }
            }

            Iterator it = oldConfigProps.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               if (!configParams.has(key) && !moduleReplacableParams.contains(key)) {
                  configParams.put(key, oldConfigProps.get(key));
               }
            }
         }

         if (attributes.has("APPLICATION_NAME")
            && IDMAppHandler.isApplicationNameExists(configParams.optString("APPLICATION_NAME", null), appData.optLong("APP_CONFIG_ID"))) {
            throw new Exception("idm.iamapps.edit_view.app_name_alredy_exsits");
         } else {
            IDMAPIFactory.getInstance();
            if (IDMAPIFactory.getIdmApplicationsImpl().checkDomainNameValidation()
               && attributes.has("DOMAIN_NAME")
               && !CommonUtil.isValidDomainName(attributes.optString("DOMAIN_NAME", null))) {
               throw new Exception("idm.iamapps.edit_view.enter_valid_domain");
            } else {
               boolean isCustomApp = configParams.getBoolean("IS_CUSTOM_APP");
               Long appId = -1L;
               if (appProps != null) {
                  appId = appProps.getJSONObject("data").getLong("id");
               } else if (isCustomApp && isUpdateConfig) {
                  appId = (Long)IDMAppHandler.getAppConfigProperty(data.getLong("id"), "APP_ID");
               }

               appData.putOpt("APP_ID", appId);
               appData.putOpt("APPLICATION_NAME", attributes.optString("APPLICATION_NAME", null));
               appData.putOpt("DESCRIPTION", attributes.optString("DESCRIPTION", null));
               appData.putOpt("SP_SMALL_ICON", attributes.optString("SP_SMALL_ICON"));
               appData.putOpt("SP_BIG_ICON", attributes.optString("SP_BIG_ICON"));
               configParams.putOpt("APP_ID", appData.getLong("APP_ID"));
               IDMAppHandler.validateCommonFormFields(configParams, isUpdateConfig);
               Long enabledModules = configParams.getLong("MODULES");
               Iterator<String> keys = modules.keys();

               while (keys.hasNext()) {
                  String key = keys.next();
                  if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
                     IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                     idmAppModuleInterface.validateFormDetails(configParams, isUpdateConfig);
                  }
               }

               if (isCustomApp) {
                  Long moduleBitValue = configParams.optBoolean("IS_SAML_ENABLED", false) ? IDMAppHandler.getModuleBitValue("SAML_SSO") : 0L;
                  moduleBitValue = configParams.optBoolean("IS_OAUTH_ENABLED", false)
                     ? moduleBitValue + IDMAppHandler.getModuleBitValue("OAUTH_SSO")
                     : moduleBitValue;
                  moduleBitValue = configParams.optBoolean("IS_BOOKMARK_ENABLED", false)
                     ? moduleBitValue + IDMAppHandler.getModuleBitValue("BOOKMARK")
                     : moduleBitValue;
                  configParams.put("MODULES", moduleBitValue);
                  IDMAppHandler.addOrUpdateCustomAppData(configParams, isUpdateConfig);
                  appId = configParams.optLong("APP_ID");
                  appData.put("APP_ID", appId);
               }

               if (((String)IDMAppHandler.getAppDetails(appId, "APP_NAME")).equalsIgnoreCase("ad")) {
                  configParams.put("MODULES", IDMAppHandler.PWD_SYNC_MODULE_FLAG);
               }

               Iterator<String> moduleKeys = modules.keys();

               while (moduleKeys.hasNext()) {
                  String key = moduleKeys.next();
                  IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
                  if ((modules.getLong(key) & enabledModules) == modules.getLong(key)) {
                     idmAppModuleInterface.preAdd(configParams, isUpdateConfig, isCustomApp);
                  } else if (hasModuleEdited) {
                     idmAppModuleInterface.disable(configParams);
                  }
               }

               configId = IDMAppHandler.addOrUpdateConfigDetails(appData, configParams, isUpdateConfig);
               return configId != -1L ? JSONAPIUtil.getResourceObject(IDMAppConfigurationHandler.getconfigDataAsJSONObj(configId)) : null;
            }
         }
      } catch (Exception var18) {
         String eMsg = var18.getCause() != null ? var18.getCause().getLocalizedMessage() : var18.getMessage();
         LOGGER.log(Level.SEVERE, "Exception occurred while updating application configuration details :: " + var18.getMessage(), (Throwable)var18);
         errorsArray.put(JSONAPIUtil.getErrorObject(var18.getMessage()));
         if (isJSONValid(eMsg)) {
            JSONObject errorMsgObj = new JSONObject(eMsg);
            String customErrMsg = setIDMErrorMessage(errorMsgObj.optString("ERROR_CODE", null));
            errorsArray.put(JSONAPIUtil.getErrorObject(customErrMsg));
         } else {
            errorsArray.put(JSONAPIUtil.getErrorObject(eMsg));
         }

         return JSONAPIUtil.getErrorObject(errorsArray);
      }
   }

   public static JSONObject setIDMAppConfigStatus(JSONObject request) throws Exception {
      JSONObject resp = new JSONObject();

      try {
         Long configID = request.getJSONObject("data").getLong("id");
         if (!IDMAppHandler.isTechnicianAuthorizedForApp(configID, request)) {
            return getErrorObject("idmf.common.user.unauthorized");
         } else {
            if (request.optBoolean("IS_ENABLED", true)
               && (SSOSAMLHandler.isSSOConfiguredForApp(configID, false) || IDMOAuthHandler.isOAuthSSOConfiguredForApp(configID, false))) {
               IDMAPIFactory.getInstance();
               if (!IDMAPIFactory.getIdmApplicationsImpl().isHttpsEnabledInAccessUrl()) {
                  return getErrorObject("idm.configuration.application.sso.https_enabled");
               }
            }

            boolean isUpdated = IDMAppConfigurationHandler.setConfigStatus(configID, request.optBoolean("IS_ENABLED", true));
            return isUpdated
               ? JSONAPIUtil.getResourceObject(IDMAppConfigurationHandler.getconfigDataAsJSONObj(configID))
               : getErrorObject("idm.iamapps.update_status.failure.text");
         }
      } catch (JSONException var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting application configuration status :: " + var4.getMessage(), (Throwable)var4);
         return resp;
      }
   }

   public static JSONObject updateBulkAppConfigStatus(JSONObject request) throws Exception {
      JSONObject resp = new JSONObject();
      JSONArray errors = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle();

      try {
         JSONArray selectedConfigIds = request.getJSONArray("SELECTED_CONFIG_IDS");

         for (int index = 0; index < selectedConfigIds.length(); index++) {
            Long configID = selectedConfigIds.optLong(index);
            String appConfigName = (String)IDMAppHandler.getAppConfigProperty(configID, "APPLICATION_NAME");
            if (!IDMAppHandler.isTechnicianAuthorizedForApp(configID, request)) {
               errors.put(JSONAPIUtil.getErrorObject(appConfigName, rb.getString("idmf.common.user.unauthorized")));
            } else {
               if (request.optBoolean("IS_ENABLED", true)
                  && (SSOSAMLHandler.isSSOConfiguredForApp(configID, false) || IDMOAuthHandler.isOAuthSSOConfiguredForApp(configID, false))) {
                  IDMAPIFactory.getInstance();
                  if (!IDMAPIFactory.getIdmApplicationsImpl().isHttpsEnabledInAccessUrl()) {
                     errors.put(JSONAPIUtil.getErrorObject(appConfigName, rb.getString("idm.configuration.application.sso.https_enabled")));
                     continue;
                  }
               }

               boolean isUpdated = IDMAppConfigurationHandler.setConfigStatus(configID, request.optBoolean("IS_ENABLED", true));
               if (!isUpdated) {
                  errors.put(JSONAPIUtil.getErrorObject(appConfigName, rb.getString("idm.iamapps.update_status.failure.text")));
               }
            }
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idm.iamapps.update_status.failure.text"));
         }
      } catch (JSONException var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting application configuration status :: " + var9.getMessage(), (Throwable)var9);
      }

      resp.put("errors", errors);
      return resp;
   }

   public static JSONObject deleteIDMAppConfigDetails(JSONObject request) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Long configID = request.getJSONObject("data").getLong("id");
         if (!IDMAppHandler.isTechnicianAuthorizedForApp(configID, request) || IDMAppHandler.isAppDisabled(configID)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         IDMAppConfigurationHandler.deleteAppConfigData(configID);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return responseObj;
   }

   public static JSONObject deleteBulkAppConfigDetails(JSONObject request) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONArray errors = new JSONArray();
      ADSResourceBundle rb = I18N.getInstance().getBundle();

      try {
         JSONArray selectedConfigIds = request.getJSONArray("SELECTED_CONFIG_IDS");

         for (int i = 0; i < selectedConfigIds.length(); i++) {
            Long configID = selectedConfigIds.optLong(i);
            String appConfigName = (String)IDMAppHandler.getAppConfigProperty(configID, "APPLICATION_NAME");
            if (!IDMAppHandler.isTechnicianAuthorizedForApp(configID, request)) {
               errors.put(JSONAPIUtil.getErrorObject(appConfigName, rb.getString("idmf.common.user.unauthorized")));
            } else if (IDMAppHandler.isAppDisabled(configID)) {
               errors.put(JSONAPIUtil.getErrorObject(appConfigName, rb.getString("idmf.iamapps.delete_app.error.disable_app")));
            } else {
               IDMAppConfigurationHandler.deleteAppConfigData(configID);
            }
         }

         if (errors.length() > 0) {
            errors.put(JSONAPIUtil.getBaseErrorObject("idmf.iamapps.delete_app.error.unable_to_delete"));
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
      }

      responseObj.put("errors", errors);
      return responseObj;
   }

   public static JSONObject renewCertDetails(JSONObject request) {
      JSONObject renewCertificateResponse = new JSONObject();

      try {
         String appName = request.optString("APP_NAME", null);
         String appConfigId = String.valueOf(request.getLong("APP_CONFIG_ID"));
         if (!IDMAppConfigurationHandler.isModuleEnabled(Long.valueOf(appConfigId), "SAML_SSO")
            || !IDMAppHandler.isTechnicianAuthorizedForApp(request.getLong("APP_CONFIG_ID"), request)
            || IDMAppHandler.isAppDisabled(Long.parseLong(appConfigId))) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         renewCertificateResponse = SSOSAMLHandler.renewCertificate(appName, appConfigId);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while renewing certificate details :: " + var4.getMessage(), (Throwable)var4);
      }

      return renewCertificateResponse;
   }

   public static JSONObject getIDPConfigDetails(JSONObject request) {
      JSONObject idpDetails = new JSONObject();

      try {
         String appName = request.optString("APP_NAME", null);
         Long availableModules = 0L;
         if (appName.startsWith("custom_saml")) {
            availableModules = 9L;
         } else {
            availableModules = (Long)IDMAppHandler.getAppProperty(IDMAppHandler.getAppId(appName), "SUPPORTED_MODULES_BIT");
         }

         JSONObject modules = IDMAppHandler.getModulesBit();
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            if ((modules.getLong(key) & availableModules) == modules.getLong(key)) {
               IDMAppModuleInterface idmAppModuleInterface = IDMAppHandler.getIDMAppModueImpl(key);
               idmAppModuleInterface.getIDPConfigDetails(request, idpDetails);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting IDP configuration details :: " + var8.getMessage(), (Throwable)var8);
      }

      return idpDetails;
   }

   public static JSONObject getIDMAppFormDetails(JSONObject request) {
      JSONObject appDetails = null;

      try {
         Long appID = request.getJSONObject("data").getLong("id");
         appDetails = IDMAppHandler.getFormDetails(appID);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred while fetching app form section :: ", (Throwable)var3);
      }

      return appDetails;
   }

   public static JSONObject parseSPMetadata(JSONObject request) {
      JSONObject resp = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         String sp_metadata = request.optString("SP_METADATA", null);
         JSONObject parsedSPmetadata = SSOSAMLMetaDataUtil.parseSPMetadataFile(sp_metadata);
         if (parsedSPmetadata != null && parsedSPmetadata.length() != 0) {
            resp = parsedSPmetadata;
         } else {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idm.iamapps.app_config.status_msg.invalid_metafile"));
            resp.put("errors", errorsArray);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return resp;
   }

   public static JSONObject getEntityConfigDetails(JSONObject request) throws Exception {
      JSONObject responseData = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         String dataFor = request.optString("DATA_FOR", null);
         String entitySelected = request.optString("SELECTED_ENTITY", null);
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         if (request.has("APP_CONFIG_ID")) {
            Long configID = request.getLong("APP_CONFIG_ID");
            if (IDMAppHandler.isAppDisabled(configID)) {
               return getErrorObject("idmf.common.user.unauthorized");
            }

            if (dataFor.equalsIgnoreCase("ASSIGNED_ENTITY")) {
               responseData = idmApplicationsImpl.getInstanceForEntity(entitySelected).getAssignedEntityDetails(configID, request);
            } else if (dataFor.equalsIgnoreCase("UNASSIGNED_ENTITY")) {
               responseData = idmApplicationsImpl.getInstanceForEntity(entitySelected).getUnassignedEntityDetails(configID, request);
            }
         } else if (dataFor != null && dataFor.equalsIgnoreCase("SUMMARY_VIEW")) {
            responseData = idmApplicationsImpl.getInstanceForEntity(entitySelected).getSummaryViewData(request);
         } else {
            responseData = idmApplicationsImpl.getInstanceForEntity(entitySelected).getAllEntityDetails(request);
         }
      } catch (Exception var7) {
         if (var7.getMessage().equalsIgnoreCase("TECHNICIAN_NOT_AUTHORIZED_TO_PERFORM")) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idmf.common.user.unauthorized"));
         }

         LOGGER.log(Level.SEVERE, "Exception occurred while getting entity configuration details :: " + var7.getMessage(), (Throwable)var7);
      }

      if (errorsArray.length() > 0) {
         errorsArray.put(JSONAPIUtil.getBaseErrorObject("Error occured in getEntityConfigDetails"));
         return JSONAPIUtil.getErrorObject(errorsArray);
      } else {
         return responseData;
      }
   }

   public static JSONObject assignEntitiesToApp(JSONObject request) throws Exception {
      try {
         JSONArray errorsArray = new JSONArray();
         Long configID = request.getJSONObject("data").getLong("id");
         IDMAppHandler.assignEntitiesToApp(configID, request.optString("SELECTED_ENTITY", null), request, errorsArray);
         if (errorsArray != null && errorsArray.length() > 0) {
            if (!IDMCommonUtil.isBaseErrorObjectSet(errorsArray)) {
               errorsArray.put(JSONAPIUtil.getBaseErrorObject("Error occurred while assigning user(s) to application."));
            }

            return JSONAPIUtil.getErrorObject(errorsArray);
         } else {
            return JSONAPIUtil.getResourceObject(IDMAppConfigurationHandler.getconfigDataAsJSONObj(configID));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while assigning :: " + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public static JSONObject unassignEntitiesToApp(JSONObject request) throws Exception {
      try {
         JSONArray errorsArray = new JSONArray();
         Long configID = request.getJSONObject("data").getLong("id");
         String selectedEntity = request.optString("SELECTED_ENTITY", null);
         IDMAppHandler.unassignEntitiesToApp(configID, selectedEntity, request, errorsArray);
         if (errorsArray != null && errorsArray.length() > 0) {
            if (!IDMCommonUtil.isBaseErrorObjectSet(errorsArray)) {
               errorsArray.put(JSONAPIUtil.getBaseErrorObject("Error occured while unassigning user(s) to application."));
            }

            return JSONAPIUtil.getErrorObject(errorsArray);
         } else {
            return JSONAPIUtil.getResourceObject(IDMAppConfigurationHandler.getconfigDataAsJSONObj(configID));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while unassigning :: ", (Throwable)var4);
         return null;
      }
   }

   public static JSONObject assignAppsToEntities(JSONObject request) {
      JSONArray appDetailsArr = new JSONArray();

      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         JSONArray errorsArray = new JSONArray();
         JSONObject entityMapping = request.getJSONObject("SELECTED_ENTITIES");
         JSONArray applications = request.getJSONArray("SELECTED_APPS");
         long totalAssignedCount = 0L;

         for (int i = 0; i < applications.length(); i++) {
            JSONArray errors = new JSONArray();
            long appConfigID = applications.getLong(i);
            Iterator<String> itr = entityMapping.keys();

            while (itr.hasNext()) {
               String entityName = itr.next();
               IDMAppHandler.assignEntitiesToApp(appConfigID, entityName, request, errors);
               if (errors != null && errors.length() > 0) {
                  Row appRow = (Row)DBUtil.getRowFromTable("IDMFAppConfig", "APP_CONFIG_ID", appConfigID);
                  errorsArray.put(JSONAPIUtil.getErrorObject((String)appRow.get("APPLICATION_NAME"), "Error occurred while assigning user(s) to application."));
               }

               totalAssignedCount += idmApplicationsImpl.getInstanceForEntity(entityName).getAssignedEntityCount(appConfigID);
            }

            appDetailsArr.put(IDMAppConfigurationHandler.getconfigDataAsJSONObj(appConfigID));
         }

         if (errorsArray.length() > 0) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("Assignment operation failed for Application(s)."));
            return JSONAPIUtil.getErrorObject(errorsArray);
         } else {
            return JSONAPIUtil.getResourceObject(appDetailsArr);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred while assigning apps to users :: " + var15.getMessage(), (Throwable)var15);
         return null;
      }
   }

   public static JSONObject unassignAppsToEntities(JSONObject request) {
      JSONArray appDetailsArr = new JSONArray();

      try {
         IDMAPIFactory.getInstance();
         IDMApplicationsInterface idmApplicationsImpl = IDMAPIFactory.getIdmApplicationsImpl();
         JSONArray errorsArray = new JSONArray();
         JSONObject entityMapping = request.getJSONObject("SELECTED_ENTITIES");
         JSONArray applications = request.getJSONArray("SELECTED_APPS");
         long totalAssignedCount = 0L;

         for (int i = 0; i < applications.length(); i++) {
            JSONArray errors = new JSONArray();
            long appConfigID = applications.getLong(i);
            Iterator<String> itr = entityMapping.keys();

            while (itr.hasNext()) {
               String entityName = itr.next();
               JSONArray entityIds = entityMapping.getJSONArray(entityName);
               IDMAppHandler.unassignEntitiesToApp(appConfigID, entityName, request, errors);
               if (errors != null && errors.length() > 0) {
                  Row appRow = (Row)DBUtil.getRowFromTable("IDMFAppConfig", "APP_CONFIG_ID", appConfigID);
                  errorsArray.put(
                     JSONAPIUtil.getErrorObject((String)appRow.get("APPLICATION_NAME"), "Error occurred while unassigning user(s) to application.")
                  );
               }

               totalAssignedCount += idmApplicationsImpl.getInstanceForEntity(entityName).getAssignedEntityCount(appConfigID);
            }

            appDetailsArr.put(IDMAppConfigurationHandler.getconfigDataAsJSONObj(appConfigID));
         }

         if (errorsArray.length() > 0) {
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("Unassignment operation failed for Application(s)."));
            return JSONAPIUtil.getErrorObject(errorsArray);
         } else {
            return JSONAPIUtil.getResourceObject(appDetailsArr);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occurred while assigning apps to users :: " + var16.getMessage(), (Throwable)var16);
         return null;
      }
   }

   public static JSONObject getAdvConfigDetails(JSONObject request) throws Exception {
      JSONObject data = new JSONObject();
      JSONObject attributes = new JSONObject();
      Long dirTypeId = request.optLong("DIRECTORY_TYPE_ID", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId());

      try {
         Long appId = request.optLong("APP_ID", -1L);
         Long configId = request.optLong("CONFIG_ID", -1L);
         if (IDMAppHandler.isAppDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         attributes.put("DIR_TYPE_LIST", IDMAppHandler.getDirectoryTypes());
         attributes.put("SELECTED_DIR_TYPE", dirTypeId);
         attributes.put("APP_ATTRIBUTES_LIST", IDMAttributeHandler.getAttributeListForApplication(appId));
         JSONObject modules = IDMAppHandler.getModulesBit();
         Long enabledModules = configId != -1L ? Long.parseLong(IDMAppHandler.getAppConfigParams(configId, "MODULES")) : 0L;
         Iterator<String> moduleKeys = modules.keys();

         while (moduleKeys.hasNext()) {
            String key = moduleKeys.next();
            attributes.put("SHOW_" + key + "_CONFIGURATION", configId != -1L && (modules.getLong(key) & enabledModules) == modules.getLong(key));
         }

         attributes.put("HAS_SCIM_ADVANCED_CONFIGURATION", IDMAPIFactory.getIdmApplicationsImpl().isScimAdvConfigSupported(appId));
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting advanced configuration details :: " + var10.getMessage(), (Throwable)var10);
      }

      data.put("type", IDMResources.ResourceType.IDM_APP_ADV_CONFIGURATION.getResType());
      data.put("id", dirTypeId);
      data.put("attributes", attributes);
      return JSONAPIUtil.getResourceObject(data);
   }

   public static JSONObject getAccountMappingDetails(JSONObject request) throws Exception {
      String resourceType = IDMResources.ResourceType.IDM_APP_ACC_LINKING.getResType();
      Long configId = request.optLong("CONFIG_ID", -1L);
      Long appId = request.optLong("APP_ID", -1L);
      if (IDMAppHandler.isAppDisabled(configId)) {
         return getErrorObject("idmf.common.user.unauthorized");
      } else {
         JSONArray data = new JSONArray();
         JSONArray directoryObjectList = IDMAppHandler.getDirectoryTypes();

         for (int i = 0; i < directoryObjectList.length(); i++) {
            Long dirTypeId = ((JSONObject)directoryObjectList.get(i)).getLong("DIRECTORY_TYPE_ID");
            JSONObject accMappingModelData = new JSONObject();
            accMappingModelData.put("type", resourceType);
            accMappingModelData.put("id", dirTypeId);
            JSONObject configParams = new JSONObject();
            configParams.put("IS_CUSTOM_APP", request.optBoolean("IS_CUSTOM_APP", false));
            configParams.put("IS_SSO_ENABLED", request.optBoolean("IS_SSO_ENABLED", false));
            Long supportedForModId = IDMAppHandler.getSupportedForModId(appId, configId, configParams);
            JSONObject accMappingData = IDMAttributeHandler.getAccountMappingData(configId, dirTypeId, appId, supportedForModId);
            JSONObject eachDirAccMappingAttr = new JSONObject();
            eachDirAccMappingAttr.put("SELECTED_DIR_ATTRIBUTES", IDMAttributeHandler.getMappedAttributeForDir(configId, dirTypeId, supportedForModId, appId));
            eachDirAccMappingAttr.put("DIR_ATTRIBUTES_LIST", IDMAttributeHandler.getAttributeListForDirectory(dirTypeId, "IS_MULTI_VALUED", "false"));
            eachDirAccMappingAttr.put("DIRECTORY_TYPE_ID", dirTypeId);
            eachDirAccMappingAttr.put("DIR_DEFAULT_SOURCE_ATTRIBUTE", IDMAttributeHandler.getDirDefaultSourceAttribute(dirTypeId));
            eachDirAccMappingAttr.put("SELECTED_APP_ATTRIBUTE", accMappingData.get("TARGET_ATTRIBUTE_NAME"));
            eachDirAccMappingAttr.put("IS_AUTO_LINK_ENABLED", accMappingData.get("IS_AUTO_LINKING_ENABLED"));
            eachDirAccMappingAttr.put("INCLUDE_DOMAIN_NAME", accMappingData.get("INCLUDE_DOMAIN_NAME"));
            accMappingModelData.put("attributes", eachDirAccMappingAttr);
            data.put(accMappingModelData);
         }

         return JSONAPIUtil.getResourceObject(data);
      }
   }

   public static JSONObject getSSOConfigurationDetails(JSONObject request) throws Exception {
      String resourceType = IDMResources.ResourceType.IDM_APP_SSO_CONFIGURATION.getResType();
      Long configId = request.optLong("CONFIG_ID", -1L);
      Long appId = request.optLong("APP_ID", -1L);
      if (IDMAppHandler.isAppDisabled(configId)) {
         return getErrorObject("idmf.common.user.unauthorized");
      } else {
         JSONArray data = new JSONArray();
         JSONArray directoryObjectList = IDMAppHandler.getDirectoryTypes();

         for (int i = 0; i < directoryObjectList.length(); i++) {
            Long dirTypeId = ((JSONObject)directoryObjectList.get(i)).getLong("DIRECTORY_TYPE_ID");
            JSONObject ssoModelData = new JSONObject();
            ssoModelData.put("type", resourceType);
            ssoModelData.put("id", dirTypeId);
            JSONObject eachDirSSOConf = new JSONObject();
            eachDirSSOConf.put("SELECTED_RESPONSE_ATTRIBUTES", SSOSAMLHandler.getSAMLResponseAttributeForDir(configId, dirTypeId, appId));
            eachDirSSOConf.put("DIRECTORY_SAML_RESPONSE_ATTRIBUTES_LIST", IDMAttributeHandler.getDirAttributeListForSAMLResp(dirTypeId));
            eachDirSSOConf.put("DIRECTORY_TYPE_ID", dirTypeId);
            ssoModelData.put("attributes", eachDirSSOConf);
            data.put(ssoModelData);
         }

         return JSONAPIUtil.getResourceObject(data);
      }
   }

   public static JSONObject getOAuthAdvSettings(JSONObject request) throws Exception {
      String resourceType = IDMResources.ResourceType.IDM_APP_OAUTH_CONFIGURATION.getResType();
      Long configId = request.optLong("CONFIG_ID", -1L);
      if (IDMAppHandler.isAppDisabled(configId)) {
         return getErrorObject("idmf.common.user.unauthorized");
      } else {
         JSONArray data = new JSONArray();
         JSONArray directoryObjectList = IDMAppHandler.getDirectoryTypes();

         for (int i = 0; i < directoryObjectList.length(); i++) {
            Long dirTypeId = ((JSONObject)directoryObjectList.get(i)).getLong("DIRECTORY_TYPE_ID");
            JSONObject oauthModelData = new JSONObject();
            oauthModelData.put("type", resourceType);
            oauthModelData.put("id", dirTypeId);
            JSONObject eachDirOAuthConf = new JSONObject();
            eachDirOAuthConf.put("CLAIM_ATTRIBUTES", IDMAttributeHandler.getOAuthClaimAttributeForDir(configId, dirTypeId));
            eachDirOAuthConf.put("DIRECTORY_ATTRIBUTES_LIST", IDMAttributeHandler.getDirectoryAttributeList(dirTypeId, true));
            eachDirOAuthConf.put("DIRECTORY_TYPE_ID", dirTypeId);
            oauthModelData.put("attributes", eachDirOAuthConf);
            data.put(oauthModelData);
         }

         return JSONAPIUtil.getResourceObject(data);
      }
   }

   public static JSONObject getUserProvisioningDetails(JSONObject request) throws Exception {
      String resourceType = IDMResources.ResourceType.IDM_APP_USER_PROVISIONING.getResType();
      Long configId = request.optLong("CONFIG_ID", -1L);
      if (IDMAppHandler.isAppDisabled(configId)) {
         return getErrorObject("idmf.common.user.unauthorized");
      } else {
         Long appId = request.optLong("APP_ID", configId != -1L ? IDMAppHandler.getAppIdFromAppConfigId(configId) : -1L);
         JSONArray data = new JSONArray();
         JSONArray directoryObjectList = IDMAppHandler.getDirectoryTypes();

         for (int i = 0; i < directoryObjectList.length(); i++) {
            Long dirTypeId = ((JSONObject)directoryObjectList.get(i)).getLong("DIRECTORY_TYPE_ID");
            JSONObject ssoModelData = new JSONObject();
            ssoModelData.put("type", resourceType);
            ssoModelData.put("id", dirTypeId);
            JSONObject eachDirSCIMConf = new JSONObject();
            eachDirSCIMConf.put("SUPPORTED_OPERATIONS_BIT", IDMSCIMHandler.getSCIMProps(appId).getLong("SUPPORTED_SCIM_OPERATIONS_BIT"));
            JSONObject scimMappingDetails = IDMSCIMHandler.getUserProvisioningMappingDetails(appId, configId, dirTypeId);
            if (scimMappingDetails != null) {
               eachDirSCIMConf.put("IS_CREATE_ENABLED", scimMappingDetails.getBoolean("IS_CREATE_ENABLED"));
               eachDirSCIMConf.put("IS_UPDATE_ENABLED", scimMappingDetails.getBoolean("IS_UPDATE_ENABLED"));
               eachDirSCIMConf.put("IS_DELETE_ENABLED", scimMappingDetails.getBoolean("IS_DELETE_ENABLED"));
            }

            eachDirSCIMConf.put("DIRECTORY_TYPE_ID", dirTypeId);
            ssoModelData.put("attributes", eachDirSCIMConf);
            data.put(ssoModelData);
         }

         return JSONAPIUtil.getResourceObject(data);
      }
   }

   public static JSONObject updateAccountMappingDetails(JSONObject request) throws Exception {
      try {
         JSONObject data = request.getJSONObject("data");
         JSONObject attributes = data.getJSONObject("attributes");
         Long configId = attributes.getLong("CONFIG_ID");
         if (!IDMAppHandler.isTechnicianAuthorizedForApp(configId, request)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         if (IDMAppHandler.isAppDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         if (IDMAppConfigurationHandler.isAdvSettingsDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         if (attributes.has("IS_AUTO_LINK_ENABLED")
            && IDMAppConfigurationHandler.isAutoLinkingEnforced(configId)
            && !attributes.optBoolean("IS_AUTO_LINK_ENABLED")) {
            return getErrorObject("idm.iamapps.app_config.adv_config.enable_auto_link_depend_alert");
         }

         Long dirTypeId = data.getLong("id");
         Long selModId = IDMAppHandler.getSelModIdByPriority(Long.valueOf(IDMAppHandler.getAppConfigParams(configId, "MODULES")));
         if (attributes.has("SELECTED_DIR_ATTRIBUTES")) {
            IDMAttributeHandler.flushMappedDirAttribDetails(configId, dirTypeId);
            JSONArray selAttributeList = attributes.getJSONArray("SELECTED_DIR_ATTRIBUTES");
            IDMAttributeHandler.setDirMappingAttribute(configId, dirTypeId, selAttributeList, selModId);
         }

         JSONObject accMappingData = new JSONObject();
         accMappingData.put("APP_CONFIG_ID", configId);
         accMappingData.put("DIRECTORY_TYPE_ID", dirTypeId);
         accMappingData.put("MODULE_ID", selModId);
         accMappingData.put("TARGET_ATTRIBUTE_NAME", attributes.optString("SELECTED_APP_ATTRIBUTE", null));
         if (attributes.has("IS_AUTO_LINK_ENABLED")) {
            accMappingData.put("IS_AUTO_LINKING_ENABLED", attributes.getBoolean("IS_AUTO_LINK_ENABLED"));
         }

         if (attributes.has("INCLUDE_DOMAIN_NAME")) {
            accMappingData.put("INCLUDE_DOMAIN_NAME", attributes.getBoolean("INCLUDE_DOMAIN_NAME"));
         }

         IDMAttributeHandler.setAccMappingData(accMappingData);
      } catch (JSONException var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating account mapping details :: " + var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   public static JSONObject updateSSOConfigurationDetails(JSONObject request) throws Exception {
      try {
         JSONObject data = request.getJSONObject("data");
         JSONObject attributes = data.getJSONObject("attributes");
         Long dirId = data.getLong("id");
         Long configId = attributes.getLong("CONFIG_ID");
         if (IDMAppHandler.isAppDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         if (attributes.has("SELECTED_RESPONSE_ATTRIBUTES")) {
            SSOSAMLHandler.flushMappedSamlResponseAttribDetails(configId, dirId);
            JSONArray selAttributeList = attributes.getJSONArray("SELECTED_RESPONSE_ATTRIBUTES");
            SSOSAMLHandler.setSAMLResponseAttribute(configId, dirId, selAttributeList);
         }
      } catch (JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return null;
   }

   public static JSONObject updateOAuthAdvSettings(JSONObject request) throws Exception {
      try {
         JSONObject data = request.getJSONObject("data");
         JSONObject attributes = data.getJSONObject("attributes");
         Long dirId = data.getLong("id");
         Long configId = attributes.getLong("CONFIG_ID");
         if (IDMAppHandler.isAppDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         if (attributes.has("CLAIM_ATTRIBUTES") && IDMOAuthHandler.validRequestAttrs(dirId, attributes.getJSONArray("CLAIM_ATTRIBUTES"))) {
            JSONArray selAttributeList = attributes.getJSONArray("CLAIM_ATTRIBUTES");
            IDMAttributeHandler.flushMappedClaimAttribDetails(dirId, selAttributeList, configId);
            IDMAttributeHandler.setOAuthClaimAttribute(configId, dirId, selAttributeList);
         }
      } catch (JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return null;
   }

   public static JSONObject updateUserProvisioningDetails(JSONObject request) throws Exception {
      try {
         JSONObject data = request.getJSONObject("data");
         JSONObject attributes = data.getJSONObject("attributes");
         Long dirId = data.getLong("id");
         Long configId = attributes.getLong("CONFIG_ID");
         if (IDMAppHandler.isAppDisabled(configId)) {
            return getErrorObject("idmf.common.user.unauthorized");
         }

         JSONObject userProvisionDetails = new JSONObject().put("APP_CONFIG_ID", configId).put("DIRECTORY_TYPE_ID", dirId);
         if (attributes.has("IS_CREATE_ENABLED")) {
            userProvisionDetails.put("IS_CREATE_ENABLED", attributes.getBoolean("IS_CREATE_ENABLED"));
         }

         if (attributes.has("IS_UPDATE_ENABLED")) {
            userProvisionDetails.put("IS_UPDATE_ENABLED", attributes.getBoolean("IS_UPDATE_ENABLED"));
         }

         if (attributes.has("IS_DELETE_ENABLED")) {
            userProvisionDetails.put("IS_DELETE_ENABLED", attributes.getBoolean("IS_DELETE_ENABLED"));
         }

         IDMSCIMHandler.setUserProvisioningMappingDetails(userProvisionDetails);
      } catch (JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating user provisioning details :: " + var6.getMessage(), (Throwable)var6);
      }

      return null;
   }

   public static boolean isJSONValid(String test) {
      try {
         new JSONObject(test);
      } catch (JSONException var4) {
         try {
            new JSONArray(test);
         } catch (JSONException var3) {
            return false;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
         return false;
      }

      return true;
   }

   public static String setIDMErrorMessage(String errorCode) {
      String idmKey = "";
      Long errCode = Long.parseLong(errorCode);
      if (errCode == Long.parseLong("00001")) {
         idmKey = "idm.iamapps.pwdsync.error.power_shell_error";
      } else if (errCode == Long.parseLong("00002")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_credential";
      } else if (errCode == Long.parseLong("00003")) {
         idmKey = "idm.iamapps.pwdsync.error.enable_api";
      } else if (errCode == Long.parseLong("00004")) {
         idmKey = "idm.iamapps.pwdsync.error.proxy_error_details";
      } else if (errCode == Long.parseLong("00005")) {
         idmKey = "idm.iamapps.pwdsync.error.proxy_error_message";
      } else if (errCode == Long.parseLong("00006")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_domain_name";
      } else if (errCode == Long.parseLong("00007")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_credential";
      } else if (errCode == Long.parseLong("00008")) {
         idmKey = "idm.iamapps.pwdsync.error.access_denied";
      } else if (errCode == Long.parseLong("00009")) {
         idmKey = "idm.iamapps.pwdsync.error.internal_error";
      } else if (errCode == Long.parseLong("00010")) {
         idmKey = "idm.iamapps.pwdsync.error.no_certificate_installed";
      } else if (errCode == Long.parseLong("00011")) {
         idmKey = "idm.iamapps.pwdsync.error.certificate_installed_needed_restart";
      } else if (errCode == Long.parseLong("00012")) {
         idmKey = "idm.iamapps.pwdsync.error.system_unreachable";
      } else if (errCode == Long.parseLong("00013")) {
         idmKey = "idm.iamapps.pwdsync.error.user_not_found";
      } else if (errCode == Long.parseLong("00014")) {
         idmKey = "idm.iamapps.pwdsync.error.email_not_valid";
      } else if (errCode == Long.parseLong("00015")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_password";
      } else if (errCode == Long.parseLong("00016")) {
         idmKey = "idm.iamapps.pwdsync.error.user_id_disabled";
      } else if (errCode == Long.parseLong("00017")) {
         idmKey = "idm.iamapps.pwdsync.error.port_out_of_range";
      } else if (errCode == Long.parseLong("00018")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_port";
      } else if (errCode == Long.parseLong("00019")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_schema";
      } else if (errCode == Long.parseLong("00020")) {
         idmKey = "idm.iamapps.pwdsync.error.domain_not_verified";
      } else if (errCode == Long.parseLong("00021")) {
         idmKey = "idm.iamapps.pwdsync.error.unsupported_api";
      } else if (errCode == Long.parseLong("00022")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_apikey";
      } else if (errCode == Long.parseLong("00023")) {
         idmKey = "idm.iamapps.pwdsync.error.ip_not_allowed_for_api";
      } else if (errCode == Long.parseLong("00024")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_auth_header";
      } else if (errCode == Long.parseLong("00025")) {
         idmKey = "idm.iamapps.pwdsync.error.unauthorized";
      } else if (errCode == Long.parseLong("00026")) {
         idmKey = "idm.iamapps.pwdsync.error.class_not_found";
      } else if (errCode == Long.parseLong("00027")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_apikey";
      } else if (errCode == Long.parseLong("00028")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_credential";
      } else if (errCode == Long.parseLong("00029")) {
         idmKey = "idm.iamapps.pwdsync.error.invalid_security_token";
      } else if (errCode == Long.parseLong("00030")) {
         idmKey = "idm.iamapps.pwdsync.error.google.enable_api";
      } else if (errCode == Long.parseLong("00031")) {
         idmKey = "ads.common.error.invalid_client_id_secret";
      } else if (errCode == Long.parseLong("00032")) {
         idmKey = "idm.iamapps.pwdsync.error.office365.power_shell_error";
      } else if (errCode == Long.parseLong("00033")) {
         idmKey = "idm.nonad.pwdsync.oracle_db.invalid_host_port";
      } else if (errCode == Long.parseLong("00000200")) {
         idmKey = "idm.iamapps.pwdsync.error.system_unreachable";
      }

      return idmKey;
   }

   public static JSONObject getErrorObject(String message) {
      JSONArray errors = new JSONArray();
      errors.put(JSONAPIUtil.getBaseErrorObject(message));
      JSONObject errorObject = new JSONObject();
      errorObject.put("errors", errors);
      return errorObject;
   }
}
