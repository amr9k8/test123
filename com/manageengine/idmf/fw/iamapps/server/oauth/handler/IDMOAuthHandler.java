package com.manageengine.idmf.fw.iamapps.server.oauth.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.client.IDMAppsAPI;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthConstants;
import com.manageengine.idmf.fw.iamapps.server.oauth.IDMOAuthUtils;
import java.net.URLDecoder;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Base64.Encoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMOAuthHandler {
   public static final Logger LOGGER = Logger.getLogger(IDMOAuthHandler.class.getName());

   public static void addOrUpdateOauthConfigProps(Long appConfigId, JSONObject oauthConfigProps, Boolean isUpdate) {
      try {
         DataObject oauthConfigPropsDO = null;
         Row oauthConfigPropRow = null;
         String keyAlgorithm = oauthConfigProps.optString("OAUTH_KEY_ALGORITHM", "HS256");
         Long accessTokenLifetime = oauthConfigProps.optLong("ACCESS_TOKEN_LIFE_TIME", 3600L);
         String clientId = null;
         String clientSecret = null;
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "APP_CONFIG_ID"), appConfigId, 0);
         oauthConfigPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         Boolean isOAuthUpdate = isUpdate && oauthConfigPropsDO.containsTable("IDMFOAuthConfigProps");
         if (isOAuthUpdate) {
            oauthConfigPropRow = oauthConfigPropsDO.getFirstRow("IDMFOAuthConfigProps");
            clientId = (String)oauthConfigPropRow.get("CLIENT_ID");
            clientSecret = (String)oauthConfigPropRow.get("CLIENT_SECRET");
         } else {
            oauthConfigPropsDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            oauthConfigPropRow = new Row("IDMFOAuthConfigProps");
            oauthConfigPropRow.set("APP_CONFIG_ID", appConfigId);
            clientId = oauthConfigProps.optString("OAUTH_CLIENT_ID");
            clientSecret = oauthConfigProps.optString("OAUTH_CLIENT_SECRET");
            oauthConfigPropRow.set("CLIENT_ID", clientId);
            oauthConfigPropRow.set("OAUTH_CONFIG_IDENTIFIER", oauthConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"));
            oauthConfigPropRow.set("CLIENT_SECRET", clientSecret);
         }

         if (oauthConfigProps.has("OAUTH_KEY_ALGORITHM") || !isOAuthUpdate) {
            oauthConfigPropRow.set("ALGORITHM", keyAlgorithm);
         }

         for (String oauthConfigProp : IDMOAuthConstants.OAUTH_UPDATE_CONFIG_PROPS) {
            if (oauthConfigProps.has(oauthConfigProp)) {
               oauthConfigPropRow.set(oauthConfigProp, oauthConfigProps.get(oauthConfigProp));
            }
         }

         if (oauthConfigProps.has("SELECTED_OAUTH_FLOW")) {
            oauthConfigPropRow.set("IS_IDP_INITIATED_FLOW", oauthConfigProps.getString("SELECTED_OAUTH_FLOW").equalsIgnoreCase("idp"));
         }

         oauthConfigPropRow.set("IMPLICIT_CONFIG_BITS", oauthConfigProps.get("IMPLICIT_CONFIG_BITS"));
         oauthConfigPropRow.set("CLIENT_AUTHENTICATION_METHOD", oauthConfigProps.get("CLIENT_AUTHENTICATION_METHOD"));
         if (oauthConfigProps.has("OAUTH_SCOPE")) {
            oauthConfigPropRow.set("SCOPE", oauthConfigProps.get("OAUTH_SCOPE"));
         } else if (!isOAuthUpdate) {
            oauthConfigPropRow.set("SCOPE", 0L);
            oauthConfigProps.put("SCOPE", 0L);
         }

         if (oauthConfigProps.has("ACCESS_TOKEN_LIFE_TIME") || !isOAuthUpdate) {
            oauthConfigPropRow.set("ACCESS_TOKEN_LIFE_TIME", accessTokenLifetime);
         }

         if (oauthConfigProps.has("IS_REFRESH_TOKEN_ENABLED")) {
            oauthConfigPropRow.set("IS_REFRESH_TOKEN_ENABLED", oauthConfigProps.get("IS_REFRESH_TOKEN_ENABLED"));
         }

         if (oauthConfigProps.has("IS_PKCE_ENABLED")) {
            oauthConfigPropRow.set("IS_PKCE_ENABLED", oauthConfigProps.get("IS_PKCE_ENABLED"));
         }

         if (isOAuthUpdate) {
            oauthConfigPropsDO.updateRow(oauthConfigPropRow);
            CommonUtil.getPersistence(new boolean[0]).update(oauthConfigPropsDO);
         } else {
            oauthConfigPropsDO.addRow(oauthConfigPropRow);
            CommonUtil.getPersistence(new boolean[0]).add(oauthConfigPropsDO);
            addDefaultScopeMapping(appConfigId);
         }

         Long tokenAuthMethodBitValue = oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD");
         if ((tokenAuthMethodBitValue & IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT)
            == IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT) {
            oauthConfigPropRow.set("JWKS_URL", oauthConfigProps.get("JWKS_URL"));
            if (oauthConfigProps.has("TOKEN_ENDPOINT_KEY")) {
               addClientTokenEndpointKeys(
                  oauthConfigProps.getString("TOKEN_ENDPOINT_KEY"), oauthConfigProps.getString("TOKEN_ENDPOINT_KID"), clientId, appConfigId
               );
            }
         }

         if (!isOAuthUpdate || !keyAlgorithm.equalsIgnoreCase(oauthConfigProps.getString("ALGORITHM"))) {
            generateKey(appConfigId, keyAlgorithm, isOAuthUpdate);
         }

         if (oauthConfigProps.has("LOGIN_REDIRECT_URI")) {
            JSONArray loginCallbackUris = new JSONArray();
            JSONArray loginRedirectUri = oauthConfigProps.getJSONArray("LOGIN_REDIRECT_URI");

            for (int i = 0; i < loginRedirectUri.length(); i++) {
               JSONObject urlObj = loginRedirectUri.getJSONObject(i);
               if (urlObj.has("URL") && !urlObj.getString("URL").trim().equals("")) {
                  loginCallbackUris.put(urlObj.getString("URL"));
               }
            }

            addCallbackURI(appConfigId, "LOGIN_REDIRECT_URI", loginCallbackUris);
         }

         if (oauthConfigProps.has("LOGOUT_REDIRECT_URI")) {
            JSONArray logoutCallbackUris = new JSONArray();
            JSONArray logoutRedirectUri = oauthConfigProps.getJSONArray("LOGOUT_REDIRECT_URI");

            for (int ix = 0; ix < logoutRedirectUri.length(); ix++) {
               JSONObject urlObj = logoutRedirectUri.getJSONObject(ix);
               if (urlObj.has("URL") && !urlObj.getString("URL").trim().equals("")) {
                  logoutCallbackUris.put(urlObj.getString("URL"));
               }
            }

            addCallbackURI(appConfigId, "LOGOUT_REDIRECT_URI", logoutCallbackUris);
         }

         List oauthConfigParams = Arrays.asList(IDMOAuthConstants.OAUTH_CONFIG_PARAMS);
         Iterator<String> paramsItr = oauthConfigParams.iterator();
         DataObject configDO = new WritableDataObject();

         while (paramsItr.hasNext()) {
            String param = paramsItr.next();
            if (oauthConfigProps.has(param)) {
               Criteria appCrit = new Criteria(Column.getColumn("IDMFOAuthConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
               DataObject oauthParamsDo = CommonUtil.getPersistence(new boolean[0])
                  .get("IDMFOAuthConfigParams", appCrit.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_NAME"), param, 0)));
               if (oauthParamsDo.containsTable("IDMFOAuthConfigParams")) {
                  Row configRow = oauthParamsDo.getFirstRow("IDMFOAuthConfigParams");
                  configRow.set("PARAM_VALUE", String.valueOf(oauthConfigProps.get(param)));
                  oauthParamsDo.updateRow(configRow);
                  CommonUtil.getPersistence(new boolean[0]).update(oauthParamsDo);
               } else {
                  Row configRow = new Row("IDMFOAuthConfigParams");
                  configRow.set("APP_CONFIG_ID", appConfigId);
                  configRow.set("PARAM_NAME", param);
                  configRow.set("PARAM_VALUE", String.valueOf(oauthConfigProps.get(param)));
                  configDO.addRow(configRow);
               }
            }
         }

         if (!configDO.isEmpty()) {
            CommonUtil.getPersistence(new boolean[0]).add(configDO);
         }

         LOGGER.log(Level.INFO, "Addorupdate OAUTH config props completed");
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Error occurred at addOrUpdateOauthConfigProps :: ", (Throwable)var19);
      }
   }

   public static JSONObject getOauthConfigProps(Long appConfigId) {
      JSONObject oauthConfigProps = new JSONObject();

      try {
         getOauthConfigProps(appConfigId, oauthConfigProps);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var3);
      }

      return oauthConfigProps;
   }

   public static void getOauthConfigProps(Long appConfigId, JSONObject configProps) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "APP_CONFIG_ID"), appConfigId, 0);
         DataObject oauthConfigPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         getOauthConfigProps(oauthConfigPropsDO, configProps);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var4);
      }
   }

   public static JSONObject getOauthConfigProps(String clientId) {
      JSONObject configProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "CLIENT_ID"), clientId, 0);
         DataObject oauthConfigPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         getOauthConfigProps(oauthConfigPropsDO, configProps);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var4);
      }

      return configProps;
   }

   public static JSONObject getOauthConfigProps(String column, String value) {
      JSONObject configProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", column), value, 0);
         DataObject oauthConfigPropsDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         getOauthConfigProps(oauthConfigPropsDO, configProps);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var5);
      }

      return configProps;
   }

   public static JSONObject getOauthJWKSProps(String clientId) {
      JSONObject configProps = new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthClientTokenEndpointKeys", "CLIENT_ID"), clientId, 0);
         DataObject keysDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthClientTokenEndpointKeys", crit);
         if (keysDO.containsTable("IDMFOAuthClientTokenEndpointKeys")) {
            configProps = DBUtil.getRowAsJSON(keysDO.getFirstRow("IDMFOAuthClientTokenEndpointKeys"));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var4);
      }

      return configProps;
   }

   public static void getOauthConfigProps(DataObject oauthConfigPropsDO, JSONObject configProps) {
      try {
         if (!oauthConfigPropsDO.isEmpty()) {
            Row row = oauthConfigPropsDO.getFirstRow("IDMFOAuthConfigProps");
            Long appConfigId = (Long)row.get("APP_CONFIG_ID");
            configProps.put("APP_CONFIG_ID", appConfigId);
            configProps.put("CLIENT_ID", (String)row.get("CLIENT_ID"));
            configProps.put("CLIENT_SECRET", (String)row.get("CLIENT_SECRET"));
            configProps.put("OAUTH_CONFIG_IDENTIFIER", (String)row.get("OAUTH_CONFIG_IDENTIFIER"));
            configProps.put("ALGORITHM", (String)row.get("ALGORITHM"));
            configProps.put("SCOPE", (Long)row.get("SCOPE"));
            configProps.put("IDP_INITIATE_URL", (String)row.get("IDP_INITIATE_URL"));
            configProps.put("SP_INIT_LOGIN_URL", (String)row.get("SP_INIT_LOGIN_URL"));
            configProps.put("ACCESS_TOKEN_LIFE_TIME", (Long)row.get("ACCESS_TOKEN_LIFE_TIME"));
            configProps.put("JWKS_URL", (String)row.get("JWKS_URL"));
            configProps.put("CLIENT_AUTHENTICATION_METHOD", (Long)row.get("CLIENT_AUTHENTICATION_METHOD"));
            configProps.put("IS_PKCE_ENABLED", (Boolean)row.get("IS_PKCE_ENABLED"));
            configProps.put("IS_REFRESH_TOKEN_ENABLED", (Boolean)row.get("IS_REFRESH_TOKEN_ENABLED"));
            configProps.put("IMPLICIT_CONFIG_BITS", (Long)row.get("IMPLICIT_CONFIG_BITS"));
            configProps.put("SELECTED_OAUTH_FLOW", row.get("IS_IDP_INITIATED_FLOW") ? "IDP" : "SP");
            if (((String)row.get("ALGORITHM")).toUpperCase().startsWith("RS")) {
               JSONObject keyInfo = getCurrentKeyInfo((Long)row.get("APP_CONFIG_ID"));
               configProps.put("PUBLIC_KEY", keyInfo.getString("PUBLIC_KEY"));
               configProps.put("KID", keyInfo.getString("KID"));
            }

            getCallbackURI(appConfigId, "LOGIN_REDIRECT_URI", configProps);
            getCallbackURI(appConfigId, "LOGOUT_REDIRECT_URI", configProps);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthConfigProps :: ", (Throwable)var5);
      }
   }

   public static JSONObject getOauthIdpDetails(Long appConfigId) {
      return getOauthIdpDetails(getOauthConfigProps(appConfigId));
   }

   public static JSONObject getOauthIdpDetails(JSONObject authConfigProps) {
      JSONObject oauthIdPDetails = new JSONObject();

      try {
         oauthIdPDetails.put("OAUTH_CLIENT_ID", authConfigProps.getString("CLIENT_ID"));
         oauthIdPDetails.put("OAUTH_CLIENT_SECRET", authConfigProps.getString("CLIENT_SECRET"));
         IDMApplicationsInterface idmApplicationImpl = IDMAPIFactory.getIdmApplicationsImpl();
         String accessUrl = idmApplicationImpl.getProductAccessURL();
         oauthIdPDetails.put("OAUTH_ISSUER", accessUrl + "/sso/oauth/" + authConfigProps.getString("OAUTH_CONFIG_IDENTIFIER"));
         String baseUrl = accessUrl + "/sso/oauth/" + authConfigProps.getString("OAUTH_CONFIG_IDENTIFIER") + "/";
         oauthIdPDetails.put("OAUTH_AUTHORIZATION_ENDPOINT", baseUrl + "authorize");
         oauthIdPDetails.put("OAUTH_TOKEN_ENDPOINT", baseUrl + "token");
         oauthIdPDetails.put("OAUTH_USER_ENDPOINT", baseUrl + "userinfo");
         oauthIdPDetails.put("OAUTH_KEY_ENDPOINT", baseUrl + "keys");
         oauthIdPDetails.put("OAUTH_TOKEN_REVOKE_ENDPOINT", baseUrl + "revoke");
         oauthIdPDetails.put(
            "WELL_KNOWN_CONFIGURATION_LINK", "../sso/oauth/" + authConfigProps.getString("OAUTH_CONFIG_IDENTIFIER") + "/" + ".well-known/openid-configuration"
         );
         oauthIdPDetails.put("WELL_KNOWN_CONFIGURATION_URL", baseUrl + ".well-known/openid-configuration");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting OAuth IDP details :: " + var5.getMessage(), (Throwable)var5);
      }

      return oauthIdPDetails;
   }

   public static JSONObject getWellKnowConfiguration(String oauthConfigIdentifier) {
      JSONObject configuration = new JSONObject();

      try {
         if (!oauthConfigIdentifier.equalsIgnoreCase("common")) {
            JSONObject oauthConfigProps = getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", oauthConfigIdentifier);
            Boolean refreshTokenStatus = oauthConfigProps.getBoolean("IS_REFRESH_TOKEN_ENABLED");
            JSONObject idpDetails = getOauthIdpDetails(oauthConfigProps.getLong("APP_CONFIG_ID"));
            configuration.put("issuer", IDMOAuthUtils.getIssuer(oauthConfigIdentifier));
            configuration.put("authorization_endpoint", idpDetails.get("OAUTH_AUTHORIZATION_ENDPOINT"));
            configuration.put("token_endpoint", idpDetails.get("OAUTH_TOKEN_ENDPOINT"));
            configuration.put("userinfo_endpoint", idpDetails.get("OAUTH_USER_ENDPOINT"));
            configuration.put("revocation_endpoint", idpDetails.get("OAUTH_TOKEN_REVOKE_ENDPOINT"));
            configuration.put("jwks_uri", idpDetails.get("OAUTH_KEY_ENDPOINT"));
            Long implicitConfigBits = oauthConfigProps.getLong("IMPLICIT_CONFIG_BITS");
            JSONArray responseTypes = new JSONArray();
            if ((implicitConfigBits & IDMOAuthConstants.ResponseTypeBit.CODE) == IDMOAuthConstants.ResponseTypeBit.CODE) {
               responseTypes.put("code");
            }

            if ((implicitConfigBits & IDMOAuthConstants.ResponseTypeBit.TOKEN) == IDMOAuthConstants.ResponseTypeBit.TOKEN) {
               responseTypes.put("token");
            }

            if ((implicitConfigBits & IDMOAuthConstants.ResponseTypeBit.ID_TOKEN) == IDMOAuthConstants.ResponseTypeBit.ID_TOKEN) {
               responseTypes.put("id_token");
            }

            configuration.put("response_types_supported", responseTypes);
            JSONArray responseModes = new JSONArray().put("query").put("form_post").put("fragment");
            configuration.put("response_modes_supported", responseModes);
            JSONArray grantTypes = new JSONArray().put("authorization_code");
            if (refreshTokenStatus) {
               grantTypes.put("refresh_token");
            }

            configuration.put("grant_types_supported", grantTypes);
            JSONArray algorithms = new JSONArray().put(oauthConfigProps.getString("ALGORITHM"));
            configuration.put("id_token_signing_alg_values_supported", algorithms);
            JSONArray scopes = new JSONArray().put("openid").put("email").put("profile");
            configuration.put("scopes_supported", scopes);
            JSONArray subjectTypesSupported = new JSONArray().put("public");
            configuration.put("subject_types_supported", subjectTypesSupported);
            JSONArray clientAuthMethod = new JSONArray();
            Long clientAuthBit = oauthConfigProps.getLong("CLIENT_AUTHENTICATION_METHOD");
            if ((clientAuthBit & IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET)
               == IDMOAuthConstants.TokenConfiguredClientAuthType.CLIENT_SECRET) {
               clientAuthMethod.put("client_secret_basic");
               clientAuthMethod.put("client_secret_post");
               clientAuthMethod.put("client_secret_jwt");
            }

            if ((clientAuthBit & IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT)
               == IDMOAuthConstants.TokenConfiguredClientAuthType.PRIVATE_KEY_JWT) {
               clientAuthMethod.put("private_key_jwt");
            }

            if ((clientAuthBit & IDMOAuthConstants.TokenConfiguredClientAuthType.NONE) == IDMOAuthConstants.TokenConfiguredClientAuthType.NONE) {
               clientAuthMethod.put("none");
            }

            if ((Boolean)oauthConfigProps.get("IS_PKCE_ENABLED")) {
               configuration.put("code_challenge_methods_supported", new JSONArray().put("S256").put("plain"));
            }

            configuration.put("token_endpoint_auth_methods_supported", clientAuthMethod);
         } else {
            IDMApplicationsInterface idmApplicationImpl = IDMAPIFactory.getIdmApplicationsImpl();
            String baseUrl = idmApplicationImpl.getProductAccessURL() + "/sso/oauth/" + "${app_oauth_id}/";
            configuration.put("issuer", IDMOAuthUtils.getIssuer("${app_oauth_id}"));
            configuration.put("authorization_endpoint", "authorize");
            configuration.put("token_endpoint", baseUrl + "token");
            configuration.put("userinfo_endpoint", baseUrl + "userinfo");
            configuration.put("revocation_endpoint", baseUrl + "revoke");
            configuration.put("jwks_uri", baseUrl + "keys");
            JSONArray responseTypesx = new JSONArray().put("code").put("token").put("token");
            configuration.put("response_types_supported", responseTypesx);
            JSONArray responseModesx = new JSONArray().put("query").put("form_post").put("fragment");
            configuration.put("response_modes_supported", responseModesx);
            JSONArray grantTypesx = new JSONArray().put("authorization_code").put("refresh_token");
            configuration.put("grant_types_supported", grantTypesx);
            JSONArray algorithmsx = new JSONArray().put("HS256").put("RS256").put("RS384").put("RS512");
            configuration.put("id_token_signing_alg_values_supported", algorithmsx);
            JSONArray scopesx = new JSONArray().put("openid").put("email").put("profile");
            configuration.put("scopes_supported", scopesx);
            JSONArray clientAuthMethodx = new JSONArray()
               .put("client_secret_basic")
               .put("client_secret_post")
               .put("client_secret_jwt")
               .put("private_key_jwt")
               .put("none");
            configuration.put("code_challenge_methods_supported", new JSONArray().put("S256").put("plain"));
            configuration.put("token_endpoint_auth_methods_supported", clientAuthMethodx);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var14);
      }

      return configuration;
   }

   public static void fillOAuthDefaultProps(Long appId, JSONObject formData) {
      String[] defaultReplaceableProps = IDMOAuthConstants.OAUTH_DEFAULT_REPLACEABLE_PROPS;

      try {
         JSONObject oauthProps = getOAuthProps(appId);

         for (String defaultReplaceableProp : defaultReplaceableProps) {
            if (defaultReplaceableProp.equals("ALGORITHM")) {
               if (!formData.has("OAUTH_KEY_ALGORITHM") && !oauthProps.isNull("DEFAULT_" + defaultReplaceableProp)) {
                  formData.put("OAUTH_KEY_ALGORITHM", oauthProps.get("DEFAULT_" + defaultReplaceableProp));
                  formData.put(defaultReplaceableProp + "_FIELD_FOR", 8);
               }
            } else if (!formData.has(defaultReplaceableProp) && !oauthProps.isNull("DEFAULT_" + defaultReplaceableProp)) {
               formData.put(defaultReplaceableProp, oauthProps.get("DEFAULT_" + defaultReplaceableProp));
               formData.put(defaultReplaceableProp + "_FIELD_FOR", 8);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var8);
      }
   }

   public static void fillOAuthIDPDetails(JSONObject idpDetails) {
      try {
         idpDetails.put("OAUTH_CLIENT_ID", IDMOAuthUtils.generateClientID());
         idpDetails.put("OAUTH_CLIENT_SECRET", IDMOAuthUtils.generateClientSecret());
         String configIdentifier = ProductUniqueSeqGenerator.generateUniqueIdentifier();
         idpDetails.put("OAUTH_CONFIG_IDENTIFIER", configIdentifier);
         IDMApplicationsInterface idmApplicationImpl = IDMAPIFactory.getIdmApplicationsImpl();
         String accessUrl = idmApplicationImpl.getProductAccessURL();
         idpDetails.put("OAUTH_ISSUER", accessUrl + "/sso/oauth/" + configIdentifier);
         String baseUrl = accessUrl + "/sso/oauth/" + configIdentifier + "/";
         idpDetails.put("OAUTH_AUTHORIZATION_ENDPOINT", baseUrl + "authorize");
         idpDetails.put("OAUTH_TOKEN_ENDPOINT", baseUrl + "token");
         idpDetails.put("OAUTH_USER_ENDPOINT", baseUrl + "userinfo");
         idpDetails.put("OAUTH_KEY_ENDPOINT", baseUrl + "keys");
         idpDetails.put("OAUTH_TOKEN_REVOKE_ENDPOINT", baseUrl + "revoke");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }
   }

   public static JSONObject getOAuthProps(Long appId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthProps", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthProps", crit);
         return dataObj.isEmpty() ? null : JSONUtil.getTableFirstRowAsJSON(dataObj, "IDMFOAuthProps");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var3);
         return null;
      }
   }

   public static void generateKey(Long appConfigId, String algorithm, Boolean isUpdate) {
      try {
         if (algorithm.startsWith("RS")) {
            if (isUpdate) {
               Criteria crit = new Criteria(Column.getColumn("IDMFOAuthKeys", "APP_CONFIG_ID"), appConfigId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(crit);
            }

            KeyPair keyPair = IDMOAuthUtils.getKeyPair(algorithm);
            Encoder encoder = Base64.getEncoder();
            DataObject dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            Row row = new Row("IDMFOAuthKeys");
            row.set("APP_CONFIG_ID", appConfigId);
            row.set("ALGORITHM", algorithm);
            row.set("PRIVATE_KEY", encoder.encodeToString(keyPair.getPrivate().getEncoded()));
            row.set("PUBLIC_KEY", encoder.encodeToString(keyPair.getPublic().getEncoded()));
            row.set("STATUS", "CURRENT");
            row.set("STATUS_MODIFIED_TIME", System.currentTimeMillis());
            row.set("KID", IDMOAuthUtils.generateKeyID());
            dO.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dO);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred at generateKey :: ", (Throwable)var7);
      }
   }

   public static JSONObject getCurrentKeyInfo(Long appConfigId) {
      try {
         return getKeyInfo(appConfigId, null, "CURRENT");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error occurred at getCurrentKeyInfo :: ", (Throwable)var2);
         return null;
      }
   }

   public static JSONObject getKeyInfo(Long appConfigId, String kid, String keyStatus) {
      JSONObject keyInfo = new JSONObject();
      Criteria crit = new Criteria(Column.getColumn("IDMFOAuthKeys", "APP_CONFIG_ID"), appConfigId, 0);

      try {
         if (kid != null) {
            crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthKeys", "KID"), kid, 0));
         }

         if (keyStatus != null) {
            crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthKeys", "STATUS"), keyStatus, 0));
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthKeys", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("IDMFOAuthKeys");
            keyInfo.put("PUBLIC_KEY", (String)row.get("PUBLIC_KEY"));
            keyInfo.put("KID", (String)row.get("KID"));
            keyInfo.put("ALGORITHM", (String)row.get("ALGORITHM"));
            keyInfo.put("PRIVATE_KEY", (String)row.get("PRIVATE_KEY"));
         }

         return keyInfo;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred at getKeyInfo :: ", (Throwable)var7);
         return null;
      }
   }

   public static void addCallbackURI(Long appConfigId, String paramName, JSONArray uriArray) {
      try {
         deleteOAuthConfigParams(appConfigId, paramName);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < uriArray.length(); i++) {
            String uri = (String)uriArray.get(i);
            if (uri != null) {
               Row row = new Row("IDMFOAuthConfigParams");
               row.set("APP_CONFIG_ID", appConfigId);
               row.set("PARAM_NAME", paramName);
               row.set("PARAM_VALUE", uri);
               dO.addRow(row);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dO);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred at addCallbackURI :: ", (Throwable)var7);
      }
   }

   public static void getCallbackURI(Long appConfigId, String paramName, JSONObject oauthConfigProps) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_NAME"), paramName, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigParams", crit);
         if (!dO.isEmpty()) {
            JSONArray callbackUris = new JSONArray();
            int key = 1;
            Iterator it = dO.getRows("IDMFOAuthConfigParams");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject urlObj = new JSONObject();
               urlObj.put("URL", (String)row.get("PARAM_VALUE"));
               urlObj.put("ORDER", key++);
               callbackUris.put(urlObj);
            }

            oauthConfigProps.put(paramName, callbackUris);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Error occurred at getCallbackURI :: ", (Throwable)var10);
      }
   }

   public static void addDefaultScopeMapping(Long appConfigId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthScopes", new Criteria(Column.getColumn("IDMFOAuthScopes", "IS_DEFAULT"), true, 0));
         if (dataObject.containsTable("IDMFOAuthScopes")) {
            DataObject scopeDO = new WritableDataObject();
            Iterator<Row> rows = dataObject.getRows("IDMFOAuthScopes");

            while (rows.hasNext()) {
               Row scopeRow = rows.next();
               Row appScopeMapping = new Row("IDMFOAuthAppVsScope");
               appScopeMapping.set("SCOPE_ID", scopeRow.get("SCOPE_ID"));
               appScopeMapping.set("APP_CONFIG_ID", appConfigId);
               scopeDO.addRow(appScopeMapping);
            }

            CommonUtil.getPersistence(new boolean[0]).add(scopeDO);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at addDefaultScopeMapping :: ", (Throwable)var6);
      }
   }

   public static void deleteOAuthConfigParams(Long appConfigId, String paramName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_NAME"), paramName, 0));
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred at deleteOAuthConfigParams :: ", (Throwable)var3);
      }
   }

   public static Boolean isOAuthSSOConfiguredForApp(Long configId, Boolean enabledStatus) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), enabledStatus, 0);
         if (configId != null) {
            c = c.and(new Criteria(Column.getColumn("IDMFAppConfig", "APP_CONFIG_ID"), configId, 0));
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAppConfig", c);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("IDMFAppConfig");

            while (rowIterator.hasNext()) {
               Long enabledModulesBit = (Long)rowIterator.next().get("MODULES");
               if ((enabledModulesBit & IDMAppHandler.OAUTH_SSO_MODULE_FLAG) == IDMAppHandler.OAUTH_SSO_MODULE_FLAG) {
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var6);
      }

      return false;
   }

   public static Boolean isValidCallbackURI(Long appConfigId, String paramName, String callbcakUri) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_NAME"), paramName, 0));
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_VALUE"), callbcakUri, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigParams", crit);
         return !dO.isEmpty();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred at isValidCallbackURI :: ", (Throwable)var5);
         return false;
      }
   }

   public static Boolean isValidClientId(String clientId, Long configId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "CLIENT_ID"), clientId, 0);
         crit = crit.and(new Criteria(Column.getColumn("IDMFOAuthConfigProps", "APP_CONFIG_ID"), configId, 0));
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         return !dO.isEmpty();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error Occurred at  :: ", (Throwable)var4);
         return false;
      }
   }

   public static Boolean isValidTokenRequest(String oauthConfigIdentifier, Object value) {
      try {
         List<Object> oauthConfigIdentifierProps = (List<Object>)CacheHandler.get(oauthConfigIdentifier, false, false, false);
         return oauthConfigIdentifierProps.contains(value);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred at  :: ", (Throwable)var3);
         return false;
      }
   }

   public static Boolean isValidClientId(String clientId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "CLIENT_ID"), clientId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthConfigProps", crit);
         return !dO.isEmpty();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred at  :: ", (Throwable)var3);
         return false;
      }
   }

   public static Boolean isOauthAppEnabled(Long appConfigId) {
      try {
         return IDMAppHandler.isAppEnabledForModule(appConfigId, IDMAppHandler.OAUTH_SSO_MODULE_FLAG);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error Occurred at isOauthAppEnabled :: ", (Throwable)var2);
         return false;
      }
   }

   public static Boolean isValidToOAuthLogin(String configIdentifier) {
      Boolean isValidToOAuthLogin = false;

      try {
         Criteria appsCriteria = new Criteria(Column.getColumn("IDMFAppConfig", "IS_ENABLED"), true, 0);
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         appsCriteria = appsCriteria.and(new Criteria(Column.getColumn("IDMFOAuthConfigProps", "OAUTH_CONFIG_IDENTIFIER"), configIdentifier, 0));
         List<String> appsTableList = new ArrayList<>();
         appsTableList.add("IDMFAppConfig");
         appsTableList.add("IDMFAppConfigParams");
         appsTableList.add("IDMFOAuthConfigProps");
         DataObject appsDO = CommonUtil.getPersistence(new boolean[0]).get(appsTableList, appsCriteria);
         if (appsDO.containsTable("IDMFAppConfigParams")) {
            Iterator<Row> appsRowIterator = appsDO.getRows("IDMFAppConfigParams");

            while (appsRowIterator.hasNext()) {
               Long suppModuleBit = Long.parseLong((String)appsRowIterator.next().get("PARAM_VALUE"));
               if ((suppModuleBit & IDMAppHandler.OAUTH_SSO_MODULE_FLAG) == IDMAppHandler.OAUTH_SSO_MODULE_FLAG) {
                  isValidToOAuthLogin = true;
               }
            }
         }

         if (isValidToOAuthLogin && !CacheHandler.containsKey(configIdentifier, false)) {
            Row row = appsDO.getFirstRow("IDMFOAuthConfigProps");
            List<Object> oauthConfigIdentifierProps = new LinkedList<>();
            oauthConfigIdentifierProps.add(row.get("APP_CONFIG_ID"));
            oauthConfigIdentifierProps.add(row.get("CLIENT_ID"));
            CacheHandler.put(configIdentifier, oauthConfigIdentifierProps, null, false, false, false);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while checking SSO module is enabled or not for an application :: " + var7.getMessage(), (Throwable)var7);
      }

      return isValidToOAuthLogin;
   }

   public static Long getImplicitConfigBitValue(Object grantTypes) {
      Long implicitConfigBitValue = 0L;

      try {
         JSONArray implicitConfigBitArray = new JSONArray(grantTypes.toString());

         for (int i = 0; i < implicitConfigBitArray.length(); i++) {
            Long implicitBit = implicitConfigBitArray.getLong(i);
            implicitConfigBitValue = implicitConfigBitValue + implicitBit;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getImplicitConfigBitValue :: ", (Throwable)var5);
      }

      return implicitConfigBitValue;
   }

   public static Long getTokenAuthMethodBitValue(Object authMethods) {
      Long tokenAuthMethodBitValue = 0L;

      try {
         JSONArray authMethodArray = new JSONArray(authMethods.toString());

         for (int i = 0; i < authMethodArray.length(); i++) {
            Long tokenAuthMethodBit = authMethodArray.getLong(i);
            tokenAuthMethodBitValue = tokenAuthMethodBitValue + tokenAuthMethodBit;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getTokenAuthMethodBitValue :: ", (Throwable)var5);
      }

      return tokenAuthMethodBitValue;
   }

   public static Long getOAuthScopeBitValue(Object scopes) {
      Long scopeBitValue = 0L;

      try {
         if (IDMAppsAPI.isJSONValid(scopes.toString())) {
            JSONArray scopeArray = (JSONArray)scopes;

            for (int i = 0; i < scopeArray.length(); i++) {
               String scopeBitValueStr = (String)scopeArray.get(i);
               scopeBitValue = scopeBitValue + Integer.parseInt(scopeBitValueStr);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getOAuthScopeBitValue :: ", (Throwable)var5);
      }

      return scopeBitValue;
   }

   public static JSONArray getOAUTHGrantTypeArray(Long implicitConfigBit) {
      try {
         JSONArray implicitConfigBitArray = new JSONArray();
         Long[] grantTypeBits = IDMOAuthConstants.OAUTH_TOKEN_GRANT_TYPE_BITS;

         for (Long grantTypeBit : grantTypeBits) {
            if ((implicitConfigBit & grantTypeBit) == grantTypeBit) {
               implicitConfigBitArray.put(String.valueOf(grantTypeBit));
            }
         }

         return implicitConfigBitArray;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getOAUTHGrantTypeArray :: ", (Throwable)var7);
         return null;
      }
   }

   public static JSONArray getOAUTHAuthMethodArray(Long tokenAuthMethodBit) {
      try {
         JSONArray authMethodArray = new JSONArray();
         Long[] authModeBits = IDMOAuthConstants.OAUTH_CLIENT_AUTH_MODE_BITS;

         for (Long authModeBit : authModeBits) {
            if ((tokenAuthMethodBit & authModeBit) == authModeBit) {
               authMethodArray.put(String.valueOf(authModeBit));
            }
         }

         return authMethodArray;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error Occurred at getOAUTHAuthMethodArray :: ", (Throwable)var7);
         return null;
      }
   }

   public static String getDefaultOAuthScopeList(Long scopeBit) {
      String scopesList = "";

      try {
         if ((scopeBit & IDMOAuthConstants.ScopeBits.OPENID) == IDMOAuthConstants.ScopeBits.OPENID) {
            scopesList = scopesList + "openid ";
         }

         if ((scopeBit & IDMOAuthConstants.ScopeBits.EMAIL) == IDMOAuthConstants.ScopeBits.EMAIL) {
            scopesList = scopesList + "email ";
         }

         if ((scopeBit & IDMOAuthConstants.ScopeBits.PROFILE) == IDMOAuthConstants.ScopeBits.PROFILE) {
            scopesList = scopesList + "profile";
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error Occurred   at getOAuthScopeList :: ", (Throwable)var3);
      }

      return scopesList;
   }

   public static JSONObject getOauthRequestDetails(Long authorizationId) {
      JSONObject requestDetails = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthAuthorizationReqBuffer", new Criteria(new Column("IDMFOAuthAuthorizationReqBuffer", "AUTHORIZATION_ID"), authorizationId, 0));
         if (dataObject.containsTable("IDMFOAuthAuthorizationReqBuffer")) {
            Row r = dataObject.getFirstRow("IDMFOAuthAuthorizationReqBuffer");
            requestDetails = DBUtil.getRowAsJSON(r, requestDetails);
            JSONObject requestParams = new JSONObject(requestDetails.getString("REQUEST_PARAMS"));
            if (requestParams.has("scope")) {
               requestDetails.put("SCOPE", requestParams.getString("scope"));
            }

            if (requestParams.has("response_type")) {
               requestDetails.put("RESPONSE_TYPE", requestParams.getString("response_type"));
            }

            if (requestParams.has("redirect_uri")) {
               requestDetails.put("REDIRECT_URI", requestParams.getString("redirect_uri"));
            }

            if (requestParams.has("nonce")) {
               requestDetails.put("nonce", requestParams.getString("nonce"));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at getOauthRequestDetails :: ", (Throwable)var5);
      }

      return requestDetails;
   }

   public static JSONObject getUserClaims(Long userId, Long appConfigId, JSONObject requestedClaims, JSONObject appAttributeList) {
      JSONObject userInfo = new JSONObject();

      try {
         IDMAPIFactory.getInstance();
         userInfo = IDMAPIFactory.getIdmApplicationsImpl().getOauthUserInfo(userId, appConfigId, requestedClaims, appAttributeList);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at getUserClaims :: ", (Throwable)var6);
      }

      return userInfo;
   }

   public static void addClientTokenEndpointKeys(String publicKey, String kid, String clientId, Long appConfigId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthClientTokenEndpointKeys", "CLIENT_ID"), clientId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
         DataObject dataObject = new WritableDataObject();
         Row r = new Row("IDMFOAuthClientTokenEndpointKeys");
         r.set("APP_CONFIG_ID", appConfigId);
         r.set("CLIENT_ID", clientId);
         r.set("PUBLIC_KEY", publicKey);
         r.set("KID", kid);
         r.set("CREATED_TIME", System.currentTimeMillis());
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         dataObject.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred at addClientTokenEndpointKeys ::", (Throwable)var7);
      }
   }

   public static String addAuthorizationReqBuffer(HttpServletRequest request, Long auditId) {
      try {
         String oauthUniqueID = ProductUniqueSeqGenerator.generateUniqueIdentifier();
         String requestUrlPath = request.getPathInfo();
         requestUrlPath = requestUrlPath.substring(1, requestUrlPath.length());
         String[] urlPathList = requestUrlPath.split("/");
         int urlPathListLength = urlPathList.length;
         String configIdentifier = urlPathList[urlPathListLength - 2];
         String queryString = request.getQueryString();
         JSONObject requestParams = new JSONObject();
         String[] params = queryString.split("&");

         for (String param : params) {
            String[] keypairs = param.split("=");
            if (keypairs.length > 1) {
               requestParams.put(keypairs[0], URLDecoder.decode(keypairs[1], "UTF-8"));
            }
         }

         JSONObject appConfigDetails = getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", configIdentifier);
         if (requestParams.optString("scope", "").equals("")) {
            requestParams.put("scope", getDefaultOAuthScopeList(appConfigDetails.getLong("SCOPE")));
         }

         requestParams.put("AUDIT_ID", auditId);
         DataObject authBufferDO = new WritableDataObject();
         Row authBufferRow = new Row("IDMFOAuthAuthorizationReqBuffer");
         authBufferRow.set("OAUTH_REQ_ID", oauthUniqueID);
         authBufferRow.set("APP_CONFIG_ID", appConfigDetails.getLong("APP_CONFIG_ID"));
         authBufferRow.set("REQUEST_PARAMS", requestParams.toString());
         authBufferDO.addRow(authBufferRow);
         CommonUtil.getPersistence(new boolean[0]).add(authBufferDO);
         return oauthUniqueID;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, var15.getMessage(), (Throwable)var15);
         return null;
      }
   }

   public static JSONObject getOAuthRequestParams(String oauthRequestId) {
      try {
         DataObject authBufferDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthAuthorizationReqBuffer", new Criteria(new Column("IDMFOAuthAuthorizationReqBuffer", "OAUTH_REQ_ID"), oauthRequestId, 0));
         if (authBufferDO.containsTable("IDMFOAuthAuthorizationReqBuffer")) {
            Row authBufferRow = authBufferDO.getFirstRow("IDMFOAuthAuthorizationReqBuffer");
            JSONObject requestParams = DBUtil.getRowAsJSON(authBufferRow);
            return JSONUtil.appendJSON(requestParams, new JSONObject(requestParams.getString("REQUEST_PARAMS")));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public static boolean validateOAuthRequest(String oauthRequestId) {
      boolean isValidRequest = false;

      try {
         Criteria criteria = new Criteria(new Column("IDMFOAuthAuthorizationReqBuffer", "OAUTH_REQ_ID"), oauthRequestId, 0);
         DataObject authBufferDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthAuthorizationReqBuffer", criteria);
         if (authBufferDO.containsTable("IDMFOAuthAuthorizationReqBuffer")) {
            Row authBufferRow = authBufferDO.getFirstRow("IDMFOAuthAuthorizationReqBuffer");
            isValidRequest = (Boolean)authBufferRow.get("STATUS");
            if (isValidRequest) {
               authBufferRow.set("STATUS", false);
               authBufferDO.updateRow(authBufferRow);
               CommonUtil.getPersistence(new boolean[0]).update(authBufferDO);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return isValidRequest;
   }

   public static void updateAuthorizationReqBuffer(HttpServletRequest request, String oauthRequestId) {
      try {
         Criteria criteria = new Criteria(new Column("IDMFOAuthAuthorizationReqBuffer", "OAUTH_REQ_ID"), oauthRequestId, 0);
         DataObject authBufferDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthAuthorizationReqBuffer", criteria);
         if (authBufferDO.containsTable("IDMFOAuthAuthorizationReqBuffer")) {
            JSONObject userDetails = IDMAPIFactory.getIdmApplicationsImpl().getUserLoginDetails(request);
            Row authBufferRow = authBufferDO.getFirstRow("IDMFOAuthAuthorizationReqBuffer");
            authBufferRow.set("USER_ID", userDetails.optLong("LOGIN_ID"));
            authBufferRow.set("ENTITY_ID", userDetails.optLong("ENTITY_ID"));
            authBufferRow.set("AUTHENTICATED_TYPE", "pwd");
            authBufferRow.set("AUTHENTICATED_TIME", System.currentTimeMillis() / 1000L);
            authBufferDO.updateRow(authBufferRow);
            CommonUtil.getPersistence(new boolean[0]).update(authBufferDO);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static Long addAuthorizationReqBuffer(JSONObject requestDetails) {
      try {
         DataObject authDO = new WritableDataObject();
         Row authRow = new Row("IDMFOAuthAuthorizationReqBuffer");
         authRow.set("REQUEST_PARAMS", requestDetails.get("REQUEST_PARAMS"));
         authRow.set("APP_CONFIG_ID", requestDetails.get("APP_CONFIG_ID"));
         authRow.set("USER_ID", requestDetails.get("USER_ID"));
         authRow.set("ENTITY_ID", requestDetails.get("ENTITY_ID"));
         authRow.set("AUTHENTICATED_TIME", requestDetails.get("AUTHENTICATED_TIME"));
         authRow.set("AUTHENTICATED_TYPE", requestDetails.get("AUTHENTICATED_TYPE"));
         authDO.addRow(authRow);
         CommonUtil.getPersistence(new boolean[0]).add(authDO);
         return (Long)authRow.get("AUTHORIZATION_ID");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public static void auditOAuthRequest(HttpServletRequest request, JSONObject resultObj) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String requestUrlPath = request.getPathInfo();
         JSONObject urlPaths = IDMOAuthRequestHandler.getURLPaths(requestUrlPath);
         String operationType = urlPaths.optString("OAUTH_ACTION");
         String configIdentifier = urlPaths.optString("CONFIG_IDENTIFIER");
         JSONObject auditDetails = new JSONObject();
         if (!configIdentifier.equalsIgnoreCase("common")) {
            JSONObject oauthAppConfigDetails = getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", configIdentifier);
            Long appConfigId = oauthAppConfigDetails.getLong("APP_CONFIG_ID");
            auditDetails.put("APP_CONFIG_ID", appConfigId);
            auditDetails.put("APPLICATION_NAME", IDMAppHandler.getAppConfigProperty(appConfigId, "APPLICATION_NAME"));
            auditDetails.put("OPERATION_TYPE", operationType.toLowerCase());
            auditDetails.put("STATUS", !resultObj.has("error"));
            if (resultObj.has("error")) {
               auditDetails.put("FAILURE_REASON", resultObj.getJSONObject("error").getString("error_description"));
            }

            if (operationType.equalsIgnoreCase("token")) {
               JSONObject requestDetails = new JSONObject();
               int clientAuthType = IDMOAuthRequestHandler.getAuthMethodType(request, oauthAppConfigDetails);
               String clientAuthMethod = clientAuthType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_POST
                  ? "Client Secret Post"
                  : (
                     clientAuthType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_JWT
                        ? "Client Secret JWT / Private Key JWT"
                        : (
                           clientAuthType == IDMOAuthConstants.TokenClientAuthType.CLIENT_SECRET_BASIC
                              ? "Client Secret Basic"
                              : (clientAuthType == -1 ? "None (PKCE)" : "Client Auth Method not found")
                        )
                  );
               requestDetails.put("idmf.idmapps.sso.oauth.titile.client_authentication", clientAuthMethod);
               String grantType = request.getParameter("grant_type");
               requestDetails.put("idmf.idmapps.sso.oauth.titile.grant_type", grantType);
               auditDetails.put("REQUEST_DETAILS", requestDetails.toString());
            }

            try {
               Long userId = IDMOAuthRequestHandler.getOAuthRequestUser(request, operationType);
               if (userId != -1L) {
                  auditDetails.put("USER_ID", userId);
                  auditDetails.put("USERNAME", ObjectFactory.getInstance().getUserAdapter().getUserDisplayName(userId));
               }
            } catch (Exception var14) {
               LOGGER.log(Level.SEVERE, "Error while geting user details for oauth audit :: ", (Throwable)var14);
               return;
            }

            auditDetails.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
            addOAuthAuditRow(auditDetails);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Error occurred at auditOAuthRequest :: ", (Throwable)var15);
      }
   }

   public static Long auditOAuthAuthorizationRequest(HttpServletRequest request) {
      try {
         String requestUrlPath = request.getPathInfo();
         requestUrlPath = requestUrlPath.substring(1, requestUrlPath.length());
         String[] urlPathList = requestUrlPath.split("/");
         int urlPathListLength = urlPathList.length;
         String operationType = urlPathList[urlPathListLength - 1];
         String configIdentifier = urlPathList[urlPathListLength - 2];
         JSONObject oauthAppConfigDetails = getOauthConfigProps("OAUTH_CONFIG_IDENTIFIER", configIdentifier);
         Long appConfigId = oauthAppConfigDetails.getLong("APP_CONFIG_ID");
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("APP_CONFIG_ID", appConfigId);
         auditDetails.put("OPERATION_TYPE", operationType.toUpperCase());
         auditDetails.put("STATUS", false);
         Enumeration<String> enumeration = request.getParameterNames();
         JSONObject requestParams = new JSONObject();

         while (enumeration.hasMoreElements()) {
            String parameterName = enumeration.nextElement();
            requestParams.put(parameterName, request.getParameter(parameterName));
         }

         String[] requiredParameters = IDMOAuthConstants.AUTHORIZE_ENDPOINT_REQUIRED_PARAMS;
         JSONObject requestDetails = new JSONObject();

         for (String paramName : requiredParameters) {
            if (requestParams.has(paramName)) {
               requestDetails.put(paramName, requestParams.getString(paramName));
            }
         }

         auditDetails.put("REQUEST_DETAILS", requestDetails.toString());
         auditDetails.put("CLIENT_DETAILS", CommonUtil.getClientDetails(request).toString());
         return addOAuthAuditRow(auditDetails);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Error occurred at auditOAuthAuthorizationRequest :: ", (Throwable)var17);
         return null;
      }
   }

   public static Long addOAuthAuditRow(JSONObject auditDetails) {
      try {
         DataObject auditDO = new WritableDataObject();
         Row auditRow = new Row("IDMFOAuthRequestAudit");
         auditRow.set("TIMESTAMP", System.currentTimeMillis());
         Iterator<String> auditParams = auditDetails.keys();

         while (auditParams.hasNext()) {
            String auditParam = auditParams.next();
            auditRow.set(auditParam, auditDetails.get(auditParam));
         }

         auditDO.addRow(auditRow);
         CommonUtil.getPersistence(new boolean[0]).add(auditDO);
         return (Long)auditRow.get("AUDIT_ID");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred at addOAuthAuditRow :: ", (Throwable)var5);
         return null;
      }
   }

   public static Long updateOAuthAuthorizationAudit(Boolean status, Long userId, String errorMsg, Long auditId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthRequestAudit", new Criteria(Column.getColumn("IDMFOAuthRequestAudit", "AUDIT_ID"), auditId, 0));
         if (dataObject.containsTable("IDMFOAuthRequestAudit")) {
            Row auditRow = dataObject.getFirstRow("IDMFOAuthRequestAudit");
            if (!status) {
               auditRow.set("FAILURE_REASON", errorMsg);
            }

            auditRow.set("STATUS", status);
            auditRow.set("USER_ID", userId);
            auditRow.set("USERNAME", IDMAPIFactory.getIdmApplicationsImpl().getUserDetails(userId).optString("LOGON_NAME"));
            dataObject.updateRow(auditRow);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred at updateOAuthAuthorizationAudit :: ", (Throwable)var6);
      }

      return null;
   }

   public static Long addAppAccessAudit(HttpServletRequest request, Long auditId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthRequestAudit", new Criteria(Column.getColumn("IDMFOAuthRequestAudit", "AUDIT_ID"), auditId, 0));
         if (dataObject.containsTable("IDMFOAuthRequestAudit")) {
            Row auditRow = dataObject.getFirstRow("IDMFOAuthRequestAudit");
            JSONObject auditObj = DBUtil.getRowAsJSON(auditRow);
            JSONObject userDetails = IDMAPIFactory.getIdmApplicationsImpl().getUserLoginDetails(request);
            JSONObject auditParams = new JSONObject();
            auditParams.put("APP_CONFIG_ID", auditObj.get("APP_CONFIG_ID"));
            auditParams.put("USER_ID", userDetails.optLong("LOGIN_ID"));
            auditParams.put("USER_NAME", userDetails.optString("USERNAME"));
            auditParams.put("TIMESTAMP", System.currentTimeMillis());
            auditParams.put("ACCESS_STATUS", auditObj.get("STATUS"));
            auditParams.put("REMARKS", auditObj.opt("FAILURE_REASON"));
            auditParams.put("CLIENT_DETAILS", auditObj.opt("CLIENT_DETAILS"));
            auditParams.put("IS_IDP_INITIATED", false);
            auditParams.put("MODULE", "idmf.iamapps.module.sso.oauth");
            auditParams.put("MODULE_NAME", "OAUTH_SSO");
            auditParams.put("APPLICATION_NAME", IDMAppConfigurationHandler.getAppConfigDetails(auditObj.optLong("APP_CONFIG_ID")).optString("APPLICATION_NAME"));
            IDMAPIFactory.getIdmApplicationsImpl().auditApplicationAccess(request, auditParams);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while adding OAuth authorization audit entry :: " + var7.getMessage(), (Throwable)var7);
      }

      return null;
   }

   public static Long getClaimID(Long dirId, String claimName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthClaims", "CLAIM_NAME"), claimName, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFOAuthClaims", crit.and(new Criteria(Column.getColumn("IDMFOAuthClaims", "DIRECTORY_TYPE_ID"), dirId, 0)));
         if (attributesDO.containsTable("IDMFOAuthClaims")) {
            Row r = attributesDO.getFirstRow("IDMFOAuthClaims");
            return (Long)r.get("CLAIM_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getClaimDetails(Long claimID) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFOAuthClaims", "CLAIM_ID"), claimID, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFOAuthClaims", crit);
         if (attributesDO.containsTable("IDMFOAuthClaims")) {
            Row r = attributesDO.getFirstRow("IDMFOAuthClaims");
            return DBUtil.getRowAsJSON(r);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }

      return null;
   }

   public static String parseOAuthScope(String scopeBit) {
      try {
         if (scopeBit.equals("0")) {
            return null;
         }

         String scopeBitValue = scopeBit.toString();
         StringBuilder scopes = new StringBuilder();
         if (scopeBitValue.contains("0")) {
            scopes.append("none,");
         }

         if (scopeBitValue.contains("1")) {
            scopes.append("openid,");
         }

         if (scopeBitValue.contains("2")) {
            scopes.append("email,");
         }

         if (scopeBitValue.contains("4")) {
            scopes.append("profile,");
         }

         if (scopes.length() > 0) {
            return scopes.substring(0, scopes.length() - 1);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while getting parseOAuthScope: " + var3.getMessage(), (Throwable)var3);
      }

      return null;
   }

   public static String parseOAuthClientAuthMethod(String clientAuthBit) {
      try {
         String tokenAuthString = clientAuthBit.toString();
         StringBuilder authMethod = new StringBuilder();
         if (tokenAuthString.contains("\"1\"")) {
            authMethod.append("Client Secret");
         }

         if (tokenAuthString.contains("\"2\"")) {
            authMethod.append("Private key JWT");
         }

         if (tokenAuthString.contains("\"4\"")) {
            authMethod.append("none");
         }

         String result = authMethod.toString();
         return result.endsWith(",") ? result.substring(0, result.length() - 1) : result;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while getting parseOAuthClientAuthMethod: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static String parseOAuthGrantTypes(String grantTypeBit) {
      try {
         String responseTypeString = grantTypeBit.toString();
         StringBuilder responseType = new StringBuilder();
         if (responseTypeString.contains("\"1\"")) {
            responseType.append("Code,");
         }

         if (responseTypeString.contains("\"4\"")) {
            responseType.append("ID_Token,");
         }

         if (responseTypeString.contains("\"2\"")) {
            responseType.append("Token,");
         }

         String result = responseType.toString();
         return result.endsWith(",") ? result.substring(0, result.length() - 1) : result;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while getting getCustomAppAttributeName: " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static String parseLoginRedirectUri(String loginRedirectUrl) {
      try {
         String urls = "";
         JSONArray redirectUrls = new JSONArray(loginRedirectUrl);

         for (int i = 0; i < redirectUrls.length(); i++) {
            JSONObject jsonObj = redirectUrls.getJSONObject(i);
            if (jsonObj.has("URL")) {
               urls = urls + jsonObj.getString("URL") + ",";
            }
         }

         if (urls.length() > 0) {
            urls = urls.substring(0, urls.length() - 1);
         }

         return urls;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while getting getCustomAppAttributeName: " + var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   public static JSONObject getOAuthAppAttributeList(Long appConfigId) {
      try {
         Long appId = IDMAppHandler.getAppIdFromAppConfigId(appConfigId);
         JSONObject oauthProps = getOAuthProps(appId);
         return new JSONObject(oauthProps != null ? oauthProps.optString("DEFAULT_APP_ATTRIB_MAPPING") : getDefaultOAuthMappingAttribute());
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error while getting getOAuthAppAttributeList: " + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public static String getDefaultOAuthMappingAttribute() {
      try {
         JSONObject appAttribute = new JSONObject();
         appAttribute.put("1", "sub");
         return appAttribute.toString();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error while getting getDefaultOAuthMappingAttribute: " + var1.getMessage(), (Throwable)var1);
         return null;
      }
   }

   public static boolean isValidOrigin(String oauthConfigIdentifier, String origin) {
      try {
         if (isValidToOAuthLogin(oauthConfigIdentifier)) {
            SelectQuery selectQuery = new SelectQueryImpl(new Table("IDMFOAuthConfigParams"));
            selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthConfigParams", "UNIQUE_ID"));
            selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthConfigParams", "PARAM_VALUE"));
            Join join = new Join("IDMFOAuthConfigParams", "IDMFOAuthConfigProps", new String[]{"APP_CONFIG_ID"}, new String[]{"APP_CONFIG_ID"}, 2);
            Criteria criteria = new Criteria(Column.getColumn("IDMFOAuthConfigProps", "OAUTH_CONFIG_IDENTIFIER"), oauthConfigIdentifier, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("IDMFOAuthConfigParams", "PARAM_NAME"), "LOGIN_REDIRECT_URI", 0));
            selectQuery.setCriteria(criteria);
            selectQuery.addJoin(join);
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
            if (!dataObject.isEmpty()) {
               Iterator<Row> rows = dataObject.getRows("IDMFOAuthConfigParams");

               while (rows.hasNext()) {
                  Row row = rows.next();
                  if (((String)row.get("PARAM_VALUE")).startsWith(origin)) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Error while getting isValidOrigin: " + var8.getMessage(), (Throwable)var8);
      }

      return false;
   }

   public static boolean validRequestAttrs(Long dirId, JSONArray attributesList) {
      try {
         for (int i = 0; i < attributesList.length(); i++) {
            JSONObject selAttrData = attributesList.getJSONObject(i);
            if (IDMAttributeHandler.getAttributeID(dirId, selAttrData.optString("ATTRIBUTE_NAME", null)) == null
               || getClaimID(dirId, selAttrData.optString("CLAIM_NAME", null)) == null) {
               return false;
            }
         }

         return true;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in checking the request attribute list :: ", var4.getMessage());
         return false;
      }
   }

   public static JSONObject getTokenClaims(Long appConfigID, Long responseTypeBit, String[] scopes) {
      try {
         ArrayList<Long> tokenTypeList = new ArrayList<>();
         boolean isAccessToken = (responseTypeBit & 2L) == 2L;
         boolean isIdToken = (responseTypeBit & 4L) == 4L;
         boolean isUserInfo = responseTypeBit == 0L;
         if (isIdToken) {
            tokenTypeList.add(1L);
            if (!tokenTypeList.contains(3L)) {
               tokenTypeList.add(3L);
            }

            if (!tokenTypeList.contains(5L)) {
               tokenTypeList.add(5L);
            }

            if (!tokenTypeList.contains(7L)) {
               tokenTypeList.add(7L);
            }
         }

         if (isAccessToken) {
            tokenTypeList.add(2L);
            if (!tokenTypeList.contains(3L)) {
               tokenTypeList.add(3L);
            }

            if (!tokenTypeList.contains(7L)) {
               tokenTypeList.add(7L);
            }
         }

         if (isUserInfo) {
            tokenTypeList.add(4L);
            if (!tokenTypeList.contains(5L)) {
               tokenTypeList.add(5L);
            }

            if (!tokenTypeList.contains(7L)) {
               tokenTypeList.add(7L);
            }
         }

         SelectQuery selectQuery = new SelectQueryImpl(new Table("IDMFOAuthClaimAttributeMapping"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaims", "*"));
         selectQuery.addSelectColumn(Column.getColumn("IDMFOAuthClaimAttributeMapping", "*"));
         Criteria criteria = new Criteria(Column.getColumn("IDMFOAuthClaimAttributeMapping", "APP_CONFIG_ID"), appConfigID, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFOAuthClaims", "CLAIM_RESPONSE_TYPE"), tokenTypeList.toArray(), 8));
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFOAuthScopes", "SCOPE_NAME"), scopes, 8));
         Join join = new Join("IDMFOAuthClaimAttributeMapping", "IDMFOAuthClaims", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 2);
         Join scopeJoin = new Join("IDMFOAuthClaims", "IDMFOAuthScopeVsClaim", new String[]{"CLAIM_ID"}, new String[]{"CLAIM_ID"}, 1);
         Join enabledScopeJoin = new Join("IDMFOAuthScopeVsClaim", "IDMFOAuthAppVsScope", new String[]{"SCOPE_ID"}, new String[]{"SCOPE_ID"}, 2);
         Join scopeNameJoin = new Join("IDMFOAuthAppVsScope", "IDMFOAuthScopes", new String[]{"SCOPE_ID"}, new String[]{"SCOPE_ID"}, 2);
         selectQuery.addJoin(join);
         selectQuery.addJoin(scopeJoin);
         selectQuery.addJoin(enabledScopeJoin);
         selectQuery.addJoin(scopeNameJoin);
         selectQuery.setCriteria(criteria);
         JSONObject claimsObj = new JSONObject();
         JSONArray accessTokenClaims = new JSONArray();
         JSONArray idTokenClaims = new JSONArray();
         JSONArray customIDTokenClaims = new JSONArray();
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (dataObject.containsTable("IDMFOAuthClaims")) {
            Iterator<Row> rows = dataObject.getRows("IDMFOAuthClaims");

            while (rows.hasNext()) {
               Row claimRow = rows.next();
               Row attributeMappingRow = dataObject.getRow("IDMFOAuthClaimAttributeMapping", claimRow);
               Long attributeID = (Long)attributeMappingRow.get("ATTRIBUTE_ID");
               Long tokenType = (Long)claimRow.get("CLAIM_RESPONSE_TYPE");
               if ((tokenType & 2L) == 2L) {
                  accessTokenClaims.put(claimRow.get("CLAIM_NAME").toString());
               }

               if ((tokenType & 1L) == 1L) {
                  if ((Boolean)claimRow.get("IS_DEFAULT")) {
                     idTokenClaims.put(claimRow.get("CLAIM_NAME").toString());
                  } else {
                     customIDTokenClaims.put(claimRow.get("CLAIM_NAME").toString());
                  }
               }

               Long dirTypeId = (Long)claimRow.get("DIRECTORY_TYPE_ID");
               JSONObject attributeDetails = IDMAttributeHandler.getAttributeProps(dirTypeId, attributeID);
               claimsObj.put(claimRow.get("CLAIM_NAME").toString(), attributeDetails.getString("ATTRIBUTE_NAME"));
            }
         }

         JSONObject resultObj = new JSONObject();
         resultObj.put("claims", claimsObj);
         resultObj.put("accessTokenClaims", accessTokenClaims);
         resultObj.put("idTokenClaims", idTokenClaims);
         resultObj.put("customIDTokenClaims", customIDTokenClaims);
         return resultObj;
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, "Exception in getting custom oauth claims :: ", var25.getMessage());
         return new JSONObject();
      }
   }
}
