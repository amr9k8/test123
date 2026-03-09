package com.manageengine.idmf.fw.iamapps.server.oauth;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.HttpUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.client.IDMAppsAPI;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMBaseAppModuleImpl;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.http.HttpEntity;
import org.apache.http.entity.ContentType;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMOAuthModuleImpl extends IDMBaseAppModuleImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMOAuthModuleImpl.class.getName());

   @Override
   public void preAdd(JSONObject configParams, boolean isUpdateConfig, boolean isCustomApp) throws Exception {
      if (!IDMAPIFactory.getIdmApplicationsImpl().isHttpsEnabledInAccessUrl()) {
         throw new Exception("idm.configuration.application.sso.https_enabled");
      } else {
         try {
            Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
            Long appId = configParams.getLong("APP_ID");
            if (!isCustomApp) {
               if (configParams.has("SCOPE")) {
                  Long scopeBitValue = IDMOAuthHandler.getOAuthScopeBitValue(configParams.get("SCOPE"));
                  configParams.put("OAUTH_SCOPE", scopeBitValue);
               }

               DataObject dataObject = persistence.get(
                  "IDMFOAuthConfigProps",
                  new Criteria(Column.getColumn("IDMFOAuthConfigProps", "APP_CONFIG_ID"), configParams.optLong("APP_CONFIG_ID", -1L), 0)
               );
               if (!isUpdateConfig || !dataObject.containsTable("IDMFOAuthConfigProps")) {
                  IDMOAuthHandler.fillOAuthDefaultProps(appId, configParams);
               }
            } else {
               if (configParams.has("OAUTH_GRANT_TYPES")) {
                  Long implicitConfigBitValue = IDMOAuthHandler.getImplicitConfigBitValue(configParams.get("OAUTH_GRANT_TYPES"));
                  configParams.put("IMPLICIT_CONFIG_BITS", implicitConfigBitValue);
               }

               Criteria critoauthAppProps = new Criteria(Column.getColumn("IDMFOAuthProps", "APP_ID"), appId, 0, false);
               DataObject oauthAppPropsDo = persistence.get("IDMFOAuthProps", critoauthAppProps);
               Row oauthAppPropsRow;
               if (isUpdateConfig && oauthAppPropsDo.containsTable("IDMFOAuthProps")) {
                  oauthAppPropsRow = oauthAppPropsDo.getFirstRow("IDMFOAuthProps");
               } else {
                  oauthAppPropsRow = new Row("IDMFOAuthProps");
                  oauthAppPropsRow.set("APP_ID", appId);
                  oauthAppPropsRow.set("DEFAULT_DIR_ATTRIB_MAPPING", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirSrcAttributesforApp());
                  oauthAppPropsRow.set("DEFAULT_APP_ATTRIB_MAPPING", IDMOAuthHandler.getDefaultOAuthMappingAttribute());
               }

               if (configParams.has("IMPLICIT_CONFIG_BITS")) {
                  oauthAppPropsRow.set("DEFAULT_IMPLICIT_CONFIG_BITS", configParams.get("IMPLICIT_CONFIG_BITS"));
               }

               if (configParams.has("CLIENT_AUTHENTICATION_METHOD")) {
                  oauthAppPropsRow.set("DEFAULT_CLIENT_AUTHENTICATION_METHOD", configParams.get("CLIENT_AUTHENTICATION_METHOD"));
               }

               if (isUpdateConfig && oauthAppPropsDo.containsTable("IDMFOAuthProps")) {
                  oauthAppPropsDo.updateRow(oauthAppPropsRow);
                  persistence.update(oauthAppPropsDo);
               } else {
                  oauthAppPropsDo.addRow(oauthAppPropsRow);
                  persistence.add(oauthAppPropsDo);
               }
            }
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception occurred in preAdd :: " + var9.getMessage(), (Throwable)var9);
         }
      }
   }

   @Override
   public void validateFormDetails(JSONObject configParams, boolean isUpdateConfig) throws Exception {
      ArrayList<String> oauthErrors = new ArrayList<>(
         Arrays.asList(
            IDMOAuthErrorCode.INVALID_CALLBACK_URL.getI18nMsg(),
            IDMOAuthErrorCode.DUPLICATE_REDIRECT_URL.getI18nMsg(),
            IDMOAuthErrorCode.NOT_REACHABLE_JWKS_URI.getI18nMsg(),
            IDMOAuthErrorCode.INVALID_JWKS.getI18nMsg(),
            IDMOAuthErrorCode.NO_KEY_FOUND_JWKS.getI18nMsg()
         )
      );

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (configParams.optBoolean("IS_CUSTOM_APP", false)) {
            if (configParams.has("OAUTH_KEY_ALGORITHM") && StrUtil.isEmpty(configParams.optString("OAUTH_KEY_ALGORITHM"))) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }

            if (configParams.optString("SELECTED_OAUTH_FLOW").equalsIgnoreCase("IDP")
               && IDMAppHandler.isMandatoryFieldEmpty(configParams, "IDP_INITIATE_URL", isUpdateConfig)) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }

            if (configParams.has("CLIENT_AUTHENTICATION_METHOD")) {
               int oauthMethodBitValue = Integer.parseInt(configParams.get("CLIENT_AUTHENTICATION_METHOD").toString());
               if (oauthMethodBitValue == 2 && IDMAppHandler.isMandatoryFieldEmpty(configParams, "JWKS_URL", isUpdateConfig)) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }

               if ((Long.valueOf(configParams.optLong("CLIENT_AUTHENTICATION_METHOD")) & IDMOAuthConstants.TokenConfiguredClientAuthType.NONE)
                     == IDMOAuthConstants.TokenConfiguredClientAuthType.NONE
                  && !configParams.optBoolean("IS_PKCE_ENABLED", false)) {
                  throw new Exception(IDMOAuthErrorCode.PKCE_ENABLE_FOR_NONE_AUTH.getI18nMsg());
               }

               if (oauthMethodBitValue != 1 && oauthMethodBitValue != 2 && oauthMethodBitValue != 4) {
                  throw new Exception("idm.iamapps.app_config.alert");
               }
            } else if (!isUpdateConfig) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }

            if (configParams.has("OAUTH_GRANT_TYPES")) {
               if (!IDMAppsAPI.isJSONValid(configParams.optString("OAUTH_GRANT_TYPES")) || configParams.getJSONArray("OAUTH_GRANT_TYPES").length() == 0) {
                  throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
               }

               JSONArray oauthGrantTypes = configParams.getJSONArray("OAUTH_GRANT_TYPES");

               for (int i = 0; i < oauthGrantTypes.length(); i++) {
                  Long bitValue = oauthGrantTypes.getLong(i);
                  if (bitValue != 1L && bitValue != 2L && bitValue != 4L) {
                     throw new Exception("idm.iamapps.app_config.alert");
                  }
               }
            } else if (!isUpdateConfig) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         }

         if (configParams.has("LOGIN_REDIRECT_URI")) {
            if (!IDMAppsAPI.isJSONValid(configParams.optString("LOGIN_REDIRECT_URI")) || configParams.getJSONArray("LOGIN_REDIRECT_URI").length() == 0) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }

            JSONArray loginRedirecturls = configParams.getJSONArray("LOGIN_REDIRECT_URI");
            JSONObject tempRedirecturls = new JSONObject();

            for (int ix = 0; ix < loginRedirecturls.length(); ix++) {
               JSONObject urlObj = loginRedirecturls.getJSONObject(ix);
               if (urlObj.optString("URL").isEmpty()) {
                  throw new Exception(IDMOAuthErrorCode.INVALID_CALLBACK_URL.getI18nMsg());
               }

               if (tempRedirecturls.length() > 0 && tempRedirecturls.has(urlObj.optString("URL"))) {
                  throw new Exception(IDMOAuthErrorCode.DUPLICATE_REDIRECT_URL.getI18nMsg());
               }

               tempRedirecturls.put(urlObj.optString("URL"), true);
            }
         } else if (!isUpdateConfig) {
            throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
         }

         if (configParams.has("SCOPE")) {
            if (IDMAppsAPI.isJSONValid(configParams.optString("SCOPE")) && new JSONArray(configParams.optString("SCOPE")).length() == 0) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }

            if (StrUtil.isEmpty(configParams.optString("SCOPE"))) {
               throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
            }
         } else if (!isUpdateConfig && !configParams.optBoolean("IS_CUSTOM_APP")) {
            throw new Exception("idm.iamapps.app_config.alert.fill_required_data");
         }

         if (configParams.optBoolean("IS_CUSTOM_APP")) {
            Long tokenAuthMethodBitValue = configParams.getLong("CLIENT_AUTHENTICATION_METHOD");
            if ((tokenAuthMethodBitValue & IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT)
                  == IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT
               && configParams.has("JWKS_URL")) {
               JSONObject headerProperties = new JSONObject();
               headerProperties.put("Content-Type", ContentType.APPLICATION_JSON.toString());
               headerProperties.put("Accept", ContentType.WILDCARD.toString());
               String jwksString = "";

               try {
                  if (!configParams.getString("JWKS_URL").equalsIgnoreCase("%developer_tool%")) {
                     jwksString = HttpUtil.processHttpRequest(configParams.getString("JWKS_URL"), "GET", headerProperties, (HttpEntity)null).getContent();
                  } else {
                     jwksString = this.getJWKS().toString();
                  }
               } catch (Exception var18) {
                  throw new Exception(rb.getString(IDMOAuthErrorCode.NOT_REACHABLE_JWKS_URI.getI18nMsg()));
               }

               if (!JSONUtil.isJSONValid(jwksString) || !new JSONObject(jwksString).has("keys")) {
                  throw new Exception(rb.getString(IDMOAuthErrorCode.INVALID_JWKS.getI18nMsg()));
               }

               JSONObject jwksObject = new JSONObject(jwksString);
               JSONArray keys = jwksObject.getJSONArray("keys");
               boolean isValidKeyFound = false;
               if (keys.length() > 0) {
                  for (int ix = 0; ix < keys.length(); ix++) {
                     JSONObject key = (JSONObject)keys.get(ix);
                     if (key.getString("kty").equalsIgnoreCase("RSA")) {
                        KeyFactory kf = KeyFactory.getInstance(key.getString("kty"));
                        BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("n")));
                        BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode(key.getString("e")));
                        PublicKey publicKey = kf.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                        String publicKeyString = Base64.getEncoder().encodeToString(publicKey.getEncoded());
                        configParams.put("TOKEN_ENDPOINT_KEY", publicKeyString);
                        configParams.put("TOKEN_ENDPOINT_KID", key.getString("kid"));
                        isValidKeyFound = true;
                     }
                  }
               }

               if (!isValidKeyFound) {
                  throw new Exception(rb.getString(IDMOAuthErrorCode.NO_KEY_FOUND_JWKS.getI18nMsg()));
               }
            }
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var19);
         String errMsg = var19.getMessage();
         if (!oauthErrors.contains(errMsg) && !errMsg.equals("idm.iamapps.app_config.alert.fill_required_data")) {
            throw new Exception("idm.iamapps.app_config.alert");
         } else {
            throw new Exception(errMsg);
         }
      }
   }

   public JSONObject getJWKS() {
      return new JSONObject();
   }

   @Override
   public void postAdd(JSONObject configParams, boolean isUpdateConfig, Long configId) {
      IDMOAuthHandler.addOrUpdateOauthConfigProps(configId, configParams, isUpdateConfig);
   }

   @Override
   public void clearAppConfigCache(Long configId) {
      JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(configId);
      String oauthConfigIdentifier = (String)oauthConfigProps.get("OAUTH_CONFIG_IDENTIFIER");
      if (CacheHandler.containsKey(oauthConfigIdentifier, false)) {
         CacheHandler.removeCache(oauthConfigIdentifier, false, false, false);
      }
   }

   @Override
   public void getModuleAppConfigProps(Long configId, String appName, JSONObject attributes, Boolean isModuleEnabled, Boolean isClientProps) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria oauthConfigPropsCriteria = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "APP_CONFIG_ID"), configId, 0);
         DataObject oauthConfigPropsDO = persistence.get("IDMFOAuthConfigProps", oauthConfigPropsCriteria);
         if (oauthConfigPropsDO.containsTable("IDMFOAuthConfigProps")) {
            JSONObject oauthProps = new JSONObject();
            IDMOAuthHandler.getOauthConfigProps(oauthConfigPropsDO, oauthProps);
            List<String> oauthConfigUpdatePropsList = Arrays.asList(
               isClientProps ? IDMOAuthConstants.APP_CONFIG_CLIENT_PROPS : IDMOAuthConstants.APP_CONFIG_PROPS
            );
            Iterator<String> oauthKeys = oauthProps.keys();

            while (oauthKeys.hasNext()) {
               String key = oauthKeys.next();
               if (oauthConfigUpdatePropsList.contains(key)) {
                  attributes.put(key, oauthProps.get(key));
               }
            }

            JSONObject idpDetails = IDMOAuthHandler.getOauthIdpDetails(oauthProps);
            Iterator<String> idpKeys = idpDetails.keys();

            while (idpKeys.hasNext()) {
               String key = idpKeys.next();
               attributes.put(key, idpDetails.get(key));
            }

            List<String> oauthConfigParams = Arrays.asList(IDMOAuthConstants.OAUTH_CONFIG_PARAMS);
            DataObject oauthConfigDO = persistence.get(
               "IDMFOAuthConfigParams", new Criteria(Column.getColumn("IDMFOAuthConfigParams", "APP_CONFIG_ID"), configId, 0)
            );
            if (oauthConfigDO.containsTable("IDMFOAuthConfigParams")) {
               Iterator<Row> paramsItr = oauthConfigDO.getRows("IDMFOAuthConfigParams");

               while (paramsItr.hasNext()) {
                  Row paramsRow = paramsItr.next();
                  String paramName = paramsRow.get("PARAM_NAME").toString();
                  if (oauthConfigParams.contains(paramName)) {
                     attributes.put(paramName, paramsRow.get("PARAM_VALUE"));
                  }
               }

               if (attributes.has("SCOPE")) {
                  attributes.put(
                     "SCOPE",
                     IDMAppsAPI.isJSONValid(attributes.getString("SCOPE")) ? new JSONArray(attributes.getString("SCOPE")) : attributes.getString("SCOPE")
                  );
               }
            }
         }

         attributes.put("IS_OAUTH_ENABLED", isModuleEnabled);
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting OAuth module configuration :: " + var19.getMessage(), (Throwable)var19);
      }
   }

   @Override
   public void getIDPConfigDetails(JSONObject request, JSONObject idpDetails) {
      try {
         String oauthConfigIdentidier = request.optString("OAUTH_CONFIG_IDENTIFIER", "null");
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthConfigProps", new Criteria(Column.getColumn("IDMFOAuthConfigProps", "OAUTH_CONFIG_IDENTIFIER"), oauthConfigIdentidier, 0));
         if (!dataObject.containsTable("IDMFOAuthConfigProps")) {
            IDMOAuthHandler.fillOAuthIDPDetails(idpDetails);
         } else {
            JSONUtil.mergeJSON(
               IDMOAuthHandler.getOauthIdpDetails(
                  IDMOAuthHandler.getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentidier).getLong("APP_CONFIG_ID")
               ),
               idpDetails,
               false
            );
            idpDetails.put("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentidier);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }
   }

   @Override
   public void handleAdvConfiguration(long appId, long appConfigId) {
      try {
         DataObject dO = DBUtil.getDataObject("IDMFOAuthClaimAttributeMapping", "APP_CONFIG_ID", appConfigId);
         if (dO.isEmpty()) {
            ArrayList<Long> enabledScopes = new ArrayList<>();
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
               .get("IDMFOAuthScopes", new Criteria(Column.getColumn("IDMFOAuthScopes", "IS_DEFAULT"), true, 0));
            Iterator<Row> it = dataObject.getRows("IDMFOAuthScopes");

            while (it.hasNext()) {
               Row r = it.next();
               enabledScopes.add((Long)r.get("SCOPE_ID"));
            }

            SelectQuery scopeQuery = new SelectQueryImpl(Table.getTable("IDMFOAuthScopeVsClaim"));
            Join scopeJoin = new Join("IDMFOAuthScopeVsClaim", "IDMFOAuthClaims", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 1);
            scopeQuery.addJoin(scopeJoin);
            scopeQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaims", "*"));
            Criteria claimCrit = new Criteria(Column.getColumn("IDMFOAuthScopeVsClaim", "SCOPE_ID"), enabledScopes.toArray(), 8);
            scopeQuery.setCriteria(claimCrit);
            DataObject scopeMappingDO = CommonUtil.getPersistence(new boolean[0]).get(scopeQuery);
            if (!scopeMappingDO.isEmpty()) {
               Iterator<Row> rows = scopeMappingDO.getRows("IDMFOAuthClaims");
               DataObject claimMappingDO = new WritableDataObject();

               while (rows.hasNext()) {
                  Row r = rows.next();
                  Row row = new Row("IDMFOAuthClaimAttributeMapping");
                  row.set("APP_CONFIG_ID", appConfigId);
                  row.set("DIRECTORY_TYPE_ID", r.get("DIRECTORY_TYPE_ID"));
                  row.set("ATTRIBUTE_ID", r.get("ATTRIBUTE_ID"));
                  row.set("CLAIM_ID", r.get("CLAIM_ID"));
                  claimMappingDO.addRow(row);
               }

               CommonUtil.getPersistence(new boolean[0]).add(claimMappingDO);
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var17);
      }
   }

   @Override
   public String getDefaultAttribForModule(long appId, String defaultAttribColumn) {
      try {
         DataObject dO = DBUtil.getDataObject("IDMFOAuthProps", "APP_ID", appId);
         if (!dO.isEmpty()) {
            Row r = dO.getFirstRow("IDMFOAuthProps");
            if (r.get(defaultAttribColumn) != null) {
               return (String)r.get(defaultAttribColumn);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return null;
   }

   @Override
   public void constructIdpLoginUrl(Long appConfigId, JSONObject appConfigProps, String mapperUsername) {
      try {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(appConfigId);
         String oauthLoginurl = null;
         if (oauthConfigProps.getString("SELECTED_OAUTH_FLOW").equals("IDP")) {
            oauthLoginurl = IDMOAuthUtils.getIssuer(oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER")) + "/" + "idpinit";
            appConfigProps.put("SSO_OAUTH_URL", oauthLoginurl);
         } else if (oauthConfigProps.getString("SELECTED_OAUTH_FLOW").equals("SP") && !StrUtil.isEmpty(oauthConfigProps.optString("SP_INIT_LOGIN_URL"))) {
            oauthLoginurl = oauthConfigProps.optString("SP_INIT_LOGIN_URL");
            appConfigProps.put("SSO_OAUTH_URL", oauthLoginurl);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }
   }

   @Override
   public boolean isAppAllowedForUserAccess(Long appConfigId) {
      try {
         JSONObject oauthConfigProps = IDMOAuthHandler.getOauthConfigProps(appConfigId);
         if (oauthConfigProps.getString("SELECTED_OAUTH_FLOW").equals("IDP")) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return false;
   }

   @Override
   public Long[] getModuleSupportedBit() {
      return IDMAppHandler.OAUTH_SSO_MODULE_SUPPORTED_BIT;
   }
}
