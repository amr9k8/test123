package com.manageengine.idmf.fw.iamapps.server.saml;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMBaseAppModuleImpl;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMSAMLSSOAppModuleImpl extends IDMBaseAppModuleImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMSAMLSSOAppModuleImpl.class.getName());
   private static String[] samlConfigParams = new String[]{"CERTIFICATE_FINGERPRINT", "CERTIFICATE", "IS_SAML_ENABLED", "METADATA"};

   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      if (!configParams.optBoolean("IS_CUSTOM_APP")) {
         JSONArray moduleFields = IDMAppHandler.getModuleFields(configParams.optLong("APP_ID"), IDMAppHandler.SAML_SSO_MODULE_FLAG);

         for (int index = 0; index < moduleFields.length(); index++) {
            JSONObject fieldData = moduleFields.getJSONObject(index);
            String fieldName = fieldData.optString("FIELD_NAME");
            if (fieldData.optBoolean("IS_MANDATORY", true) && IDMAppHandler.isMandatoryFieldEmpty(configParams, fieldName, isUpdateConfig)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         }
      } else {
         if (configParams.optBoolean("IS_IDP_INITIATED_FLOW")) {
            if (IDMAppHandler.isMandatoryFieldEmpty(configParams, "ACS_URL", isUpdateConfig)
               || IDMAppHandler.isMandatoryFieldEmpty(configParams, "ENTITY_ID", isUpdateConfig)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         } else if (IDMAppHandler.isMandatoryFieldEmpty(configParams, "SAML_URL", isUpdateConfig)) {
            throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
         }

         if (configParams.has("CN_METHOD")) {
            String cnMethod = configParams.getString("CN_METHOD");
            if (StringUtil.isNullOrEmpty(cnMethod) || !SSOSAMLConstants.SUPPORTED_CN_METHODS.contains(cnMethod)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         }

         if (configParams.has("SHA_METHOD") && StringUtil.isNullOrEmpty(configParams.getString("SHA_METHOD"))) {
            throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
         }
      }

      this.validateAcsFields(configParams);
   }

   @Override
   public void preAdd(JSONObject configParams, boolean isUpdateConfig, boolean isCustomApp) throws Exception {
      if (!IDMAPIFactory.getIdmApplicationsImpl().isHttpsEnabledInAccessUrl()) {
         throw new Exception("idm.configuration.application.sso.https_enabled");
      } else {
         try {
            Long appId = configParams.getLong("APP_ID");
            if (isCustomApp) {
               Criteria critSamlAppProps = new Criteria(Column.getColumn("IDMFSamlProps", "APP_ID"), appId, 0, false);
               DataObject samlAppPropsDo = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlProps", critSamlAppProps);
               Row samlAppPropsRow;
               if (isUpdateConfig && samlAppPropsDo.containsTable("IDMFSamlProps")) {
                  samlAppPropsRow = samlAppPropsDo.getFirstRow("IDMFSamlProps");
               } else {
                  samlAppPropsRow = new Row("IDMFSamlProps");
                  samlAppPropsRow.set("APP_ID", appId);
                  samlAppPropsRow.set("DEFAULT_DIR_ATTRIB_MAPPING", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirSrcAttributesforApp());
               }

               if (configParams.has("SHA_METHOD")) {
                  samlAppPropsRow.set("SHA_METHOD", configParams.get("SHA_METHOD"));
               }

               if (configParams.has("SIGNED_SAML_RESPONSE")) {
                  samlAppPropsRow.set("SIGNED_SAML_RESPONSE", configParams.get("SIGNED_SAML_RESPONSE"));
               }

               if (configParams.has("IS_IDP_INITIATED_FLOW")) {
                  samlAppPropsRow.set("IS_IDP_INITIATED_FLOW", configParams.get("IS_IDP_INITIATED_FLOW"));
               }

               if (isUpdateConfig && samlAppPropsDo.containsTable("IDMFSamlProps")) {
                  samlAppPropsDo.updateRow(samlAppPropsRow);
                  CommonUtil.getPersistence(new boolean[0]).update(samlAppPropsDo);
               } else {
                  samlAppPropsDo.addRow(samlAppPropsRow);
                  CommonUtil.getPersistence(new boolean[0]).add(samlAppPropsDo);
               }
            }

            if (!isCustomApp) {
               SSOSAMLHandler.fillSAMLDefaultProps(appId, configParams);
            }

            if (!isUpdateConfig || configParams.has("CONFIG_IDENTIFIER")) {
               SSOSAMLHandler.getSAMLCertProps(configParams.optString("CONFIG_IDENTIFIER", null), configParams);
            }

            if (configParams.optBoolean("IS_IDP_INITIATED_FLOW", false)) {
               String configIdentifier = isUpdateConfig && SSOSAMLHandler.getSamlConfigProps(configParams.getLong("APP_CONFIG_ID")) != null
                  ? SSOSAMLHandler.getSamlConfigProps(configParams.getLong("APP_CONFIG_ID")).optString("CONFIG_IDENTIFIER", null)
                  : configParams.optString("CONFIG_IDENTIFIER", null);
               JSONObject idpURLDetails = SSOSAMLHandler.getIDPDetailsURL(
                  isCustomApp ? "custom_saml_app" : (String)IDMAppHandler.getAppDetails(appId, "APP_NAME"), configIdentifier
               );
               configParams.put("SAML_URL", idpURLDetails.optString("IDP_LOGIN_URL", null));
            }
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
         }
      }
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         if (!isUpdateConfig) {
            String configIdentifier = configParams.optString("CONFIG_IDENTIFIER", null);
            if (configIdentifier != null) {
               SSOSAMLHandler.getSAMLCertProps(configIdentifier, configParams);
            } else {
               SSOSAMLHandler.fillSAMLCertificateProps(configParams);
            }
         }

         if (isUpdateConfig) {
            JSONArray directoryTypes = IDMAppHandler.getDirectoryTypes();

            for (int i = 0; i < directoryTypes.length(); i++) {
               Long dirTypeID = directoryTypes.getJSONObject(i).getLong("DIRECTORY_TYPE_ID");
               JSONObject accMappingData = new JSONObject();
               accMappingData.put("APP_CONFIG_ID", configId);
               accMappingData.put("DIRECTORY_TYPE_ID", dirTypeID);
               accMappingData.put("IS_AUTO_LINKING_ENABLED", true);
               IDMAttributeHandler.setAccMappingData(accMappingData);
            }
         }

         Criteria configCrit = new Criteria(Column.getColumn("IDMFSamlConfigProps", "APP_CONFIG_ID"), configId, 0, false);
         DataObject configDO = persistence.get("IDMFSamlConfigProps", configCrit);
         boolean updatePropsRow = false;
         Row configRow;
         if (configDO.containsTable("IDMFSamlConfigProps")) {
            configRow = configDO.getFirstRow("IDMFSamlConfigProps");
            updatePropsRow = true;
         } else {
            configDO = persistence.constructDataObject();
            configRow = new Row("IDMFSamlConfigProps");
            configRow.set("APP_CONFIG_ID", configId);
         }

         if (configParams.has("ACS_URL")) {
            SSOSAMLHandler.addAssertionConsumerServiceURL(configId, (JSONArray)configParams.get("ACS_URL"));
            configParams.remove("ACS_URL");
         }

         for (String propName : SSOSAMLConstants.SAML_CONFIG_PROPS) {
            if (configParams.has(propName)) {
               configRow.set(propName, configParams.get(propName));
               configParams.remove(propName);
            }
         }

         if (updatePropsRow) {
            configDO.updateRow(configRow);
            persistence.update(configDO);
         } else {
            configDO.addRow(configRow);
            persistence.add(configDO);
         }

         Boolean status = IDMAPIFactory.getIdmApplicationsImpl().removeAppFromAcsValidationExclusionList(configParams.getLong("APP_CONFIG_ID"));
         if (status != null && status) {
            LOGGER.log(Level.INFO, "Application is added to ACS Validation List :: " + configParams.getLong("APP_CONFIG_ID"));
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred in postAdd :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   @Override
   public void handleAdvConfiguration(long appId, long appConfigId) {
      try {
         DataObject dO = DBUtil.getDataObject("IDMFSAMLResponseAttributeMapping", "APP_CONFIG_ID", appConfigId);
         if (dO.isEmpty()) {
            String responseString = this.getDefaultAttribForModule(appId, "ATTRIB_REQ_SAML_RESPONSE");
            if (responseString != null) {
               JSONObject samlResponseAttributes = new JSONObject(responseString);
               if (samlResponseAttributes.length() > 0) {
                  SSOSAMLHandler.setReqSAMLResponseAttribute(appConfigId, samlResponseAttributes);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
      }
   }

   @Override
   public void getModuleAppConfigProps(Long configId, String appName, JSONObject attributes, Boolean isModuleEnabled, Boolean isClientProps) {
      try {
         JSONObject samlProps = SSOSAMLHandler.getSamlConfigProps(configId);
         if (!JSONUtil.isNullOrEmpty(samlProps)) {
            JSONObject idpDetails = new JSONObject();
            SSOSAMLHandler.fillIDPDetails(idpDetails, appName.contains("custom_saml") ? "custom_saml_app" : appName, samlProps, "SHA1");
            Iterator<String> idpKeys = idpDetails.keys();

            while (idpKeys.hasNext()) {
               String key = idpKeys.next();
               attributes.put(key, idpDetails.get(key));
            }

            String[] reqSAMLProps = SSOSAMLConstants.SAML_EDITABLE_CONFIG_PROPS;

            for (String reqSAMLProp : reqSAMLProps) {
               attributes.put(reqSAMLProp, samlProps.opt(reqSAMLProp));
            }
         }

         attributes.put("IS_SAML_ENABLED", isModuleEnabled);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting SAML module configuration :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   @Override
   public void getIDPConfigDetails(JSONObject request, JSONObject idpDetails) {
      try {
         String appName = request.optString("APP_NAME", null);
         String shaMethod = request.optString("SHA_METHOD", null);
         Boolean isFingerPrintFormatted = true;
         String configIdentifier = null;
         if (shaMethod == null) {
            if (appName.startsWith("custom_saml")) {
               shaMethod = "SHA1";
            } else {
               JSONObject appSAMLProps = SSOSAMLHandler.getSamlProps(IDMAppHandler.getAppId(appName));
               isFingerPrintFormatted = appSAMLProps.optBoolean("IS_FORMATTED_FINGERPRINT", true);
               shaMethod = appSAMLProps.optString("SHA_METHOD", null);
            }
         } else {
            configIdentifier = request.optString("CONFIG_IDENTIFIER", null);
         }

         JSONUtil.mergeJSON(SSOSAMLHandler.getIDPConfigDetails(appName, shaMethod, isFingerPrintFormatted, configIdentifier), idpDetails, false);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
      }
   }

   @Override
   public void getDefaultConfigParams(List<String> defaultConfigParams) {
      try {
         List samlDefRepProps = Arrays.asList(SSOSAMLConstants.SAML_DEFAULT_REPLACEABLE_PROPS);
         defaultConfigParams.addAll(samlDefRepProps);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }
   }

   @Override
   public void constructIdpLoginUrl(Long appConfigId, JSONObject appConfigProps, String mappedUserName) {
      try {
         Long appId = IDMAppHandler.getAppIdFromAppConfigId(appConfigId);
         String appName = (String)IDMAppHandler.getAppDetails(appId, "APP_NAME");
         Boolean isCustomApp = (Boolean)IDMAppHandler.getAppProperty(appId, "IS_CUSTOM_APP");
         JSONObject samlConfigProps = SSOSAMLHandler.getSamlConfigProps(appConfigId);
         String configIdentifier = samlConfigProps.optString("CONFIG_IDENTIFIER");
         String samlUrl = null;
         if (samlConfigProps.optBoolean("IS_IDP_INITIATED_FLOW")) {
            samlUrl = IDMAPIFactory.getIdmApplicationsImpl().getProductAccessURL()
               + "/iamapps/ssologin/"
               + (isCustomApp ? "custom_saml_app" : appName)
               + "/"
               + configIdentifier;
         } else {
            samlUrl = samlConfigProps.optString("SAML_URL");
         }

         if (appName.equals("google")) {
            samlUrl = samlConfigProps.optString("SAML_URL");
            samlUrl = samlUrl + mappedUserName;
         }

         appConfigProps.put("SSO_SAML_URL", samlUrl);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Error occurred while constructing IDP login URL :: " + var10.getMessage(), (Throwable)var10);
      }
   }

   @Override
   public String[] getModuleConfigParams() {
      return samlConfigParams;
   }

   @Override
   public boolean isAppAllowedForUserAccess(Long appConfigId) {
      try {
         return true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return false;
      }
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defaultAttribColumn) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFSamlProps", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFSamlProps", c);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("IDMFSamlProps");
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
      return IDMAppHandler.SAML_SSO_MODULE_SUPPORTED_BIT;
   }

   private void validateAcsFields(JSONObject configParams) throws Exception {
      if (configParams.has("ACS_URL")) {
         JSONObject URIObj = new JSONObject();
         URIObj.put("ACS_URL", configParams.optJSONArray("ACS_URL"));
         Set<String> urlSet = new HashSet<>();
         boolean isDefaultFound = false;
         Iterator<String> URIIterator = URIObj.keys();

         while (URIIterator.hasNext()) {
            String key = URIIterator.next();
            if (key.equals("ACS_URL")) {
               JSONArray acsUrlArray = URIObj.optJSONArray(key);
               if (!JSONUtil.isNullOrEmpty(acsUrlArray)) {
                  for (int i = 0; i < acsUrlArray.length(); i++) {
                     JSONObject acsUrlObj = acsUrlArray.optJSONObject(i);
                     if (acsUrlObj != null && acsUrlObj.has("URL")) {
                        String url = acsUrlObj.optString("URL", "").trim();
                        if (url.isEmpty() && configParams.optBoolean("IS_IDP_INITIATED_FLOW")) {
                           throw new Exception("idmf.iamapps.sso.saml.error.fill_required_data");
                        }

                        if (!url.isEmpty()) {
                           if (!urlSet.add(url)) {
                              throw new Exception("idmf.iamapps.sso.saml.error.duplicate_url_field");
                           }

                           SSOSAMLUtil.validateURL(url);
                        }

                        if (acsUrlObj.optBoolean("IS_DEFAULT", false)) {
                           if (isDefaultFound) {
                              throw new Exception("idmf.iamapps.sso.saml.error.multiple_default_acs");
                           }

                           isDefaultFound = true;
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
