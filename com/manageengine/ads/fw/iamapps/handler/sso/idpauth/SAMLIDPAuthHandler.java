package com.manageengine.ads.fw.iamapps.handler.sso.idpauth;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.SSOSAMLConstants;
import com.manageengine.ads.fw.iamapps.interfaces.SAMLInterface;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class SAMLIDPAuthHandler {
   public static final String SAML2_STATUSCODE_SUCCESS = "urn:oasis:names:tc:SAML:2.0:status:Success";
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static boolean isForceSAMLLogin() {
      boolean forceSAMLLogin = false;
      if (CommonUtil.getProductParamValue("FORCE_SAML_LOGIN") != null) {
         forceSAMLLogin = Boolean.valueOf(CommonUtil.getProductParamValue("FORCE_SAML_LOGIN"));
      }

      return forceSAMLLogin;
   }

   public static boolean isSAMLEnabled() {
      return FeatureUtil.getProductFeatureStatus("SAML_AUTHENTICATION");
   }

   public static boolean isRelayStateEnabled() {
      return CommonUtil.getProductParamBooleanValue("SAML_RELAY_STATE_MAND");
   }

   public static void setSAMLStatus(boolean status) {
      FeatureUtil.setProductFeatureStatus("SAML_AUTHENTICATION", status);
   }

   public static boolean saveSAMLIDPSettings(JSONObject samlConfigDetails) throws Exception {
      DataObject dataObject = null;
      Row row = null;
      Criteria c = null;
      boolean isUpdate = false;
      long authConfigId = 0L;

      try {
         if (samlConfigDetails.has("UPDATE_AUTH_CONFIG_ID")) {
            updateAuthConfigId(samlConfigDetails.getLong("UPDATE_AUTH_CONFIG_ID"), getAuthModeBitVsName(samlConfigDetails.optString("AUTH_MODE_NAME", null)));
            samlConfigDetails.put("URL_CONFIG_ID", ProductUniqueSeqGenerator.generateUniqueIdentifier());
         }

         if (!SAMLIDPUtil.isValidCertificate(samlConfigDetails.optString("PUBLIC_KEY", null))) {
            throw new Exception("00000013");
         } else {
            dataObject = CommonUtil.getPersistence().constructDataObject();
            row = new Row("ADSIAMIDPAuthConfig");
            if (samlConfigDetails.has("AUTH_CONFIG_ID")) {
               isUpdate = true;
               authConfigId = samlConfigDetails.getLong("AUTH_CONFIG_ID");
               c = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
               dataObject = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", c);
               if (!dataObject.isEmpty()) {
                  row = dataObject.getFirstRow("ADSIAMIDPAuthConfig");
               }
            }

            row.set("URL_CONFIG_ID", samlConfigDetails.optString("URL_CONFIG_ID", null));
            row.set("IDP_AUTHENTICATOR_ID", samlConfigDetails.optLong("IDP_AUTHENTICATOR_ID", 1L));
            if (!isUpdate) {
               row.set("AUTH_MODE_BIT", getAuthModeBitVsName(samlConfigDetails.optString("AUTH_MODE_NAME", null)));
               row.set("IS_ENABLED", true);
               dataObject.addRow(row);
               CommonUtil.getPersistence().add(dataObject);
               authConfigId = (Long)row.get("AUTH_CONFIG_ID");
            } else {
               long prevAuthModeBit = (Long)row.get("AUTH_MODE_BIT");
               row.set("AUTH_MODE_BIT", getAuthModeBitVsName(samlConfigDetails.optString("AUTH_MODE_NAME", null)));
               dataObject.updateRow(row);
               CommonUtil.getPersistence().update(dataObject);
               c = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigId, 0, false);
               CommonUtil.getPersistence().delete(c);
            }

            dataObject = CommonUtil.getPersistence().constructDataObject();
            String[] samlConfigParams = new String[]{
               "ISSUER_URL",
               "LOGIN_URL",
               "PUBLIC_KEY",
               "LOGOUT_URL",
               "IDP_PROVIDER_NAME",
               "IDP_PROVIDER_LOGO_NAME",
               "IDP_PROVIDER_LOGO_PATH",
               "SAML_MFA_CLASS_LOCATION",
               "SAML_MFA_METHOD_CALL",
               "IS_RELAY_STATE_MAND",
               "SAML_LOGOUT_REQ_SIGNED",
               "SAML_LOGOUT_RES_SIGNED",
               "SAML_LOGOUT_CLASS_LOCATION",
               "SAML_LOGOUT_METHOD_CALL",
               "SAML_AUTH_CLASS",
               "IS_ASSERTION_SIGNED_FORCED",
               "IS_SAML_LOGOUT_DISABLED",
               "SAML_REQUEST_SIGNED",
               "SAML_RESPONSE_SIGNED",
               "SAML_ASSERTION_SIGNED",
               "ASSERTION_SIG_ALG",
               "SAML_ASSERTION_ENCRYPTED",
               "ENCRYPTION_CERT_SELECTED",
               "SAML_SLO_ENABLED",
               "SAML_REQ_BINDING",
               "CA_SIGNED_PUBLIC_KEY",
               "CA_SIGNED_PRIVATE_KEY",
               "MAP_PARAM_NAME",
               "MAP_PARAM_DOMAIN_NAME",
               "SAML_AUTHN_CONTEXT",
               "CA_SIGNED_PUBLIC_KEY_FILE_NAME",
               "CA_SIGNED_PRIVATE_KEY_FILE_NAME"
            };

            for (int i = 0; i < samlConfigParams.length; i++) {
               if (samlConfigDetails.has(samlConfigParams[i])) {
                  row = new Row("ADSIAMIDPAuthConfigParams");
                  row.set("AUTH_CONFIG_ID", authConfigId);
                  row.set("PARAM_NAME", samlConfigParams[i]);
                  row.set("PARAM_VALUE", samlConfigDetails.optString(samlConfigParams[i], null));
                  dataObject.addRow(row);
               }
            }

            CommonUtil.getPersistence().add(dataObject);
            return true;
         }
      } catch (Exception var9) {
         throw new Exception(var9.getMessage());
      }
   }

   public static String getAuthParamValue(String paramName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthType", "AUTH_TYPE"), "SAML_AUTH", 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthType", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSIAMIDPAuthType");
            return (String)row.get(paramName);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public static void updateAuthConfigId(long authConfigId, long redAuthModeBit) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", crit);
         long currAuthModeBit = 0L;
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMIDPAuthConfig");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               currAuthModeBit = (Long)row.get("AUTH_MODE_BIT");
               row.set("AUTH_MODE_BIT", currAuthModeBit - redAuthModeBit);
               dO.updateRow(row);
               CommonUtil.getPersistence().update(dO);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static JSONObject getSAMLLoginConfigurations() {
      JSONObject samlLoginConfig = null;

      try {
         samlLoginConfig = getSAMLConfigurations("LOGIN_AUTH");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var2.getMessage(), (Throwable)var2);
      }

      return samlLoginConfig;
   }

   public static JSONObject getSAMLConfigurations(String authMode) {
      JSONObject samlConfigurations = new JSONObject();
      JSONObject samlConfiguration = null;
      Criteria crit1 = null;
      Criteria crit2 = null;
      DataObject dO = null;
      Row row1 = null;
      Row row2 = null;
      Long reqModeBit = getAuthModeBitVsName(authMode);

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", (Criteria)null);
         if (!dataobject.isEmpty()) {
            Iterator it1 = dataobject.getRows("ADSIAMIDPAuthConfig");

            while (it1.hasNext()) {
               samlConfiguration = new JSONObject();
               row1 = (Row)it1.next();
               Long authModeBit = (Long)row1.get("AUTH_MODE_BIT");
               if ((reqModeBit & authModeBit) == reqModeBit) {
                  Long authConfigId = (Long)row1.get("AUTH_CONFIG_ID");
                  Long authenticatorId = (Long)row1.get("IDP_AUTHENTICATOR_ID");
                  samlConfiguration.put("AUTH_CONFIG_ID", authConfigId);
                  samlConfiguration.put("IDP_AUTHENTICATOR_ID", row1.get("IDP_AUTHENTICATOR_ID"));
                  crit1 = new Criteria(Column.getColumn("ADSIAMIDPAuthenticators", "IDP_AUTHENTICATOR_ID"), authenticatorId, 0);
                  dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthenticators", crit1);
                  if (!dO.isEmpty()) {
                     Iterator it2 = dO.getRows("ADSIAMIDPAuthenticators");

                     while (it2.hasNext()) {
                        row2 = (Row)it2.next();
                        samlConfiguration.put("ICON_STYLE", (String)row2.get("ICON_STYLE"));
                        samlConfiguration.put("IDP_AUTHENTICATOR", (String)row2.get("IDP_AUTHENTICATOR"));
                     }
                  }

                  samlConfiguration.put("AUTH_MODE_BIT", row1.get("AUTH_MODE_BIT"));
                  samlConfiguration.put("URL_CONFIG_ID", row1.get("URL_CONFIG_ID"));
                  crit2 = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigId, 0);
                  dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", crit2);
                  if (!dO.isEmpty()) {
                     Iterator it2 = dO.getRows("ADSIAMIDPAuthConfigParams");

                     while (it2.hasNext()) {
                        row2 = (Row)it2.next();
                        samlConfiguration.put((String)row2.get("PARAM_NAME"), (String)row2.get("PARAM_VALUE"));
                     }
                  }

                  samlConfigurations.put(authConfigId.toString(), samlConfiguration);
               }
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var15.getMessage(), (Throwable)var15);
      }

      return samlConfigurations;
   }

   public static JSONObject getSAMLConfigurations(Long authConfigId) {
      JSONObject samlConfigurations = new JSONObject();
      JSONObject samlConfiguration = null;
      Criteria crit1 = null;
      Criteria crit2 = null;
      DataObject dO = null;
      Row row1 = null;
      Row row2 = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", criteria);
         if (!dataobject.isEmpty()) {
            samlConfiguration = new JSONObject();
            row1 = dataobject.getFirstRow("ADSIAMIDPAuthConfig");
            Long authenticatorId = (Long)row1.get("IDP_AUTHENTICATOR_ID");
            samlConfiguration.put("AUTH_CONFIG_ID", authConfigId);
            samlConfiguration.put("IDP_AUTHENTICATOR_ID", row1.get("IDP_AUTHENTICATOR_ID"));
            crit1 = new Criteria(Column.getColumn("ADSIAMIDPAuthenticators", "IDP_AUTHENTICATOR_ID"), authenticatorId, 0);
            dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthenticators", crit1);
            if (!dO.isEmpty()) {
               Iterator it2 = dO.getRows("ADSIAMIDPAuthenticators");

               while (it2.hasNext()) {
                  row2 = (Row)it2.next();
                  samlConfiguration.put("ICON_STYLE", row2.get("ICON_STYLE"));
                  samlConfiguration.put("IDP_AUTHENTICATOR", row2.get("IDP_AUTHENTICATOR"));
               }
            }

            samlConfiguration.put("AUTH_MODE_BIT", row1.get("AUTH_MODE_BIT"));
            samlConfiguration.put("URL_CONFIG_ID", row1.get("URL_CONFIG_ID"));
            crit2 = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigId, 0);
            dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", crit2);
            if (!dO.isEmpty()) {
               Iterator it2 = dO.getRows("ADSIAMIDPAuthConfigParams");

               while (it2.hasNext()) {
                  row2 = (Row)it2.next();
                  samlConfiguration.put((String)row2.get("PARAM_NAME"), row2.get("PARAM_VALUE"));
               }
            }

            samlConfigurations.put(authConfigId.toString(), samlConfiguration);
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var12.getMessage(), (Throwable)var12);
      }

      return samlConfigurations;
   }

   public static JSONObject getSAMLIdpList() {
      JSONObject samlIDPAuthList = new JSONObject();
      JSONObject samlIDPAuthenticator = null;
      Row row = null;

      try {
         List<String> tables = Arrays.asList("ADSIAMIDPAuthenticators", "ADSIAMIDPAuthType");
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthType", "AUTH_TYPE"), "SAML_AUTH", 0);
         DataObject dataobject = CommonUtil.getPersistence().get(tables, crit);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("ADSIAMIDPAuthenticators");

            while (it.hasNext()) {
               samlIDPAuthenticator = new JSONObject();
               row = (Row)it.next();
               samlIDPAuthenticator.put("IDP_AUTHENTICATOR_ID", row.get("IDP_AUTHENTICATOR_ID").toString());
               samlIDPAuthenticator.put("IDP_AUTHENTICATOR", row.get("IDP_AUTHENTICATOR"));
               samlIDPAuthenticator.put("SERVER_VALUE", row.get("IDP_AUTHENTICATOR_ID").toString());
               samlIDPAuthenticator.put("CLIENT_VALUE", row.get("IDP_AUTHENTICATOR"));
               samlIDPAuthList.put(row.get("IDP_AUTHENTICATOR_ID").toString(), samlIDPAuthenticator);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var7.getMessage(), (Throwable)var7);
      }

      return samlIDPAuthList;
   }

   public static JSONArray getSAMLIdpAuthenticators() {
      JSONArray samlIDPAuthList = new JSONArray();
      JSONObject samlIDPAuthenticator = null;
      Row row = null;

      try {
         List<String> tables = Arrays.asList("ADSIAMIDPAuthenticators", "ADSIAMIDPAuthType");
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthType", "AUTH_TYPE"), "SAML_AUTH", 0);
         DataObject dataobject = CommonUtil.getPersistence().get(tables, crit);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("ADSIAMIDPAuthenticators");

            while (it.hasNext()) {
               samlIDPAuthenticator = new JSONObject();
               row = (Row)it.next();
               samlIDPAuthenticator.put("SERVER_VALUE", row.get("IDP_AUTHENTICATOR_ID"));
               String displayName = (String)row.get("DISPLAY_NAME");
               displayName = StrUtil.isEmpty(displayName) ? (String)row.get("IDP_AUTHENTICATOR") : displayName;
               samlIDPAuthenticator.put("CLIENT_VALUE", displayName);
               samlIDPAuthenticator.put("IDP_AUTHENTICATOR", (String)row.get("IDP_AUTHENTICATOR"));
               samlIDPAuthList.put(samlIDPAuthenticator);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var8.getMessage(), (Throwable)var8);
      }

      return samlIDPAuthList;
   }

   public static JSONArray getLoginMappingAttributeList() throws Exception {
      JSONArray mappingAttributeList = new JSONArray();
      JSONObject mappingAttributeValueList = null;
      Row row = null;

      try {
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMIDPMappingAttributes", (Criteria)null);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("ADSIAMIDPMappingAttributes");

            while (it.hasNext()) {
               mappingAttributeValueList = new JSONObject();
               row = (Row)it.next();
               mappingAttributeValueList.put("SERVER_VALUE", row.get("UNIQUE_ID"));
               mappingAttributeValueList.put("CLIENT_VALUE", (String)row.get("MAPPING_ATTRIBUTE_NAME"));
               mappingAttributeList.put(mappingAttributeValueList);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var5.getMessage(), (Throwable)var5);
      }

      return mappingAttributeList;
   }

   public static JSONObject getCustomServerUrl() throws Exception {
      JSONObject customUrlProps = new JSONObject();
      JSONObject serverDetails = CommonUtil.getServerDetails();
      String protocol = serverDetails.optString("PROTOCOL").equals("HTTP") ? "http" : "https";
      String port = serverDetails.optString("PORT", null);
      String hostName = serverDetails.optString("HOST_NAME", null);
      String customServerUrl = CommonUtil.getProductParamValue("SAML_CUSTOM_URL");
      if (customServerUrl.equalsIgnoreCase("")) {
         customServerUrl = hostName + ":" + port;
      }

      customUrlProps.put("protocol", protocol + "://");
      customUrlProps.put("customServerUrl", customServerUrl);
      customUrlProps.put("serverURL", protocol + "://" + customServerUrl);
      return customUrlProps;
   }

   public static JSONObject getIDPLoginUrl(HttpServletRequest request) throws Exception {
      String acsUrl = null;
      String relayState = null;
      String portNumber = "";
      String protocol = "http";
      int serverport = request.getServerPort();
      boolean isProtocolSecured = request.isSecure();

      try {
         if (serverport != 80 && serverport != 443) {
            portNumber = ":" + String.valueOf(serverport);
         }

         if (isProtocolSecured) {
            protocol = "https";
         }

         acsUrl = protocol + "://" + InetAddress.getLocalHost().getHostName() + portNumber;
         relayState = protocol + "://" + InetAddress.getLocalHost().getHostName() + portNumber + getAuthParamValue("AUTH_LOGIN_URL");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var8.getMessage(), (Throwable)var8);
      }

      return getIDPLoginUrl(1L, acsUrl, null, relayState);
   }

   public static JSONObject getIDPLoginUrl(String acsUrl) throws Exception {
      return getIDPLoginUrl(1L, acsUrl, null, null);
   }

   public static JSONObject getIDPLoginUrl(String acsUrl, String relayState) throws Exception {
      return getIDPLoginUrl(1L, acsUrl, null, relayState);
   }

   public static JSONObject getIDPLoginUrl(Long authModeBit, String acsUrl, String relayState) throws Exception {
      return getIDPLoginUrl(authModeBit, acsUrl, null, relayState);
   }

   public static JSONObject getIDPLoginUrl(Long authModeBit, String acsUrl) throws Exception {
      return getIDPLoginUrl(authModeBit, acsUrl, null, null);
   }

   public static JSONObject getIDPLoginUrl(Long authModeBit, String acsUrl, Long authConfigId, String relayState) throws Exception {
      JSONObject samlConfiguration = new JSONObject();

      try {
         String loginUrl = null;
         String issuerUrl = null;
         String samlRequest = null;
         String samlReqBinding = "GET";
         String samlAuthnReqContext = null;
         Boolean isSamlReqSigned = false;
         Boolean requireAdditionalAuthnProp = true;
         Boolean isReqRedirectBinding = true;
         String[] authnContext = null;
         Criteria crit = null;
         if (authConfigId != null) {
            crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
         }

         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", crit);
         DataObject dataObject = null;
         String samlLoginPath = getAuthParamValue("AUTH_LOGIN_URL");
         if (!dO.isEmpty()) {
            Iterator it1 = dO.getRows("ADSIAMIDPAuthConfig");

            while (it1.hasNext()) {
               Row row1 = (Row)it1.next();
               if ((authModeBit & (Long)row1.get("AUTH_MODE_BIT")) == authModeBit) {
                  samlConfiguration.put("ACS_URL", acsUrl + samlLoginPath + "/" + (String)row1.get("URL_CONFIG_ID"));
                  samlConfiguration.put("URL_CONFIG_ID", (String)row1.get("URL_CONFIG_ID"));
                  samlConfiguration.put("SP_ISSUER_URL", acsUrl + samlLoginPath + "/" + (String)row1.get("URL_CONFIG_ID"));
                  crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), (Long)row1.get("AUTH_CONFIG_ID"), 0);
                  dataObject = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", crit);
                  Iterator it2 = dataObject.getRows("ADSIAMIDPAuthConfigParams");

                  while (it2.hasNext()) {
                     Row row2 = (Row)it2.next();
                     if ("LOGIN_URL".equals((String)row2.get("PARAM_NAME"))) {
                        loginUrl = (String)row2.get("PARAM_VALUE");
                     }

                     if ("ISSUER_URL".equals((String)row2.get("PARAM_NAME"))) {
                        issuerUrl = (String)row2.get("PARAM_VALUE");
                     }

                     if ("SAML_REQUEST_SIGNED".equals((String)row2.get("PARAM_NAME"))) {
                        isSamlReqSigned = Boolean.parseBoolean((String)row2.get("PARAM_VALUE"));
                     }

                     if ("SAML_REQ_BINDING".equals((String)row2.get("PARAM_NAME"))) {
                        samlReqBinding = (String)row2.get("PARAM_VALUE");
                     }

                     if ("WANT_ADDITONAL_AUTHN_PROPS".equals((String)row2.get("PARAM_NAME"))) {
                        requireAdditionalAuthnProp = Boolean.parseBoolean((String)row2.get("PARAM_VALUE"));
                     }

                     if ("SAML_AUTHN_CONTEXT".equals(row2.get("PARAM_NAME"))) {
                        authnContext = row2.get("PARAM_VALUE").toString().replaceAll("[\\[\\]\"]", "").split(",");
                     }
                  }

                  String encodedRelayState = Base64.encodeBase64String(relayState.getBytes());
                  samlConfiguration.put("LOGIN_URL", loginUrl);
                  samlConfiguration.put("ISSUER_URL", issuerUrl);
                  samlConfiguration.put("RELAY_STATE", encodedRelayState);
                  samlConfiguration.put("SAML_REQ_BINDING", samlReqBinding);
                  samlConfiguration.put("SAML_REQUEST_SIGNED", isSamlReqSigned);
                  samlConfiguration.put("WANT_ADDITONAL_AUTHN_PROPS", requireAdditionalAuthnProp);
                  samlConfiguration.put("SAML_AUTHN_CONTEXT", authnContext);
                  SAMLAuthnRequestBuilder.generateSAMLRequest(samlConfiguration);
                  samlRequest = samlConfiguration.optString("IDP_SAML_LOGIN_REQUEST", null);
                  loginUrl = loginUrl.contains("?") ? loginUrl + "&SAMLRequest=" + samlRequest : loginUrl + "?SAMLRequest=" + samlRequest;
                  if (!"".equals(relayState)) {
                     loginUrl = loginUrl + "&RelayState=" + samlConfiguration.optString("RELAY_STATE");
                  }

                  if ("GET".equals(samlReqBinding) && isSamlReqSigned) {
                     loginUrl = loginUrl + "&Signature=" + samlConfiguration.optString("SIGNATURE_VALUE");
                     loginUrl = loginUrl + "&SigAlg=" + samlConfiguration.optString("SIGNATURE_ALG");
                  }

                  samlConfiguration.put("SAML_REDIRECT_URL", loginUrl);
               }
            }
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var22.getMessage(), (Throwable)var22);
      }

      return samlConfiguration;
   }

   public static void sendSAMLRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject idpLoginDetails = getIDPLoginUrl(request);
         String idpLoginUrl = idpLoginDetails.optString("SAML_REDIRECT_URL", null);
         response.sendRedirect(idpLoginUrl);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static boolean isInResponseToValid(String inResponseTo) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPSAMLReqEntries", "REQUEST_ID"), inResponseTo, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPSAMLReqEntries", crit);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static String getAccessUrl(String urlConfigId) throws Exception {
      String accessUrl = "";

      try {
         JSONObject samlConfigParams = getSAMLConfigDetails(urlConfigId);
         if (samlConfigParams.has("SAML_AUTH_CLASS")) {
            SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", null));
            accessUrl = samlAuthClass.getProductAccessUrl();
         }

         if (StrUtil.isEmpty(accessUrl)) {
            if (CommonUtil.getProductParamValue("SAML_IMPL_CLASS") != null) {
               SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(CommonUtil.getProductParamValue("SAML_IMPL_CLASS"));
               accessUrl = samlAuthClass.getProductAccessUrl();
            } else {
               accessUrl = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProductAccessUrl();
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var4.getMessage(), (Throwable)var4);
      }

      return accessUrl;
   }

   public static JSONObject getIDPLogoutDetails(HttpServletRequest request, Boolean isSAMLLogoutReq) throws Exception {
      String accessUrl = null;
      String samlSessionIndex = null;
      String samlSubject = null;
      String samlNameIDFormat = null;
      String reqId = null;

      try {
         accessUrl = getAccessUrl((String)request.getAttribute("URL_CONFIG_ID"));
         samlSessionIndex = (String)request.getSession().getAttribute("SAML_SESSION_INDEX");
         samlSubject = (String)request.getSession().getAttribute("SAML_SUBJECT");
         samlNameIDFormat = (String)request.getSession().getAttribute("SAML_NAMEID_FORMAT");
         reqId = (String)request.getAttribute("SAML_LOGOUT_REQUEST_ID");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var8.getMessage(), (Throwable)var8);
      }

      return getIDPLogoutDetails(accessUrl, samlSessionIndex, samlSubject, samlNameIDFormat, isSAMLLogoutReq, reqId);
   }

   public static JSONObject getIDPLogoutDetails(HttpServletRequest request, String relayState, Boolean isSAMLLogoutReq) throws Exception {
      String accessUrl = null;
      String samlSessionIndex = null;
      String samlSubject = null;
      String samlNameIDFormat = null;
      String reqId = null;

      try {
         accessUrl = getAccessUrl((String)request.getAttribute("URL_CONFIG_ID"));
         samlSessionIndex = (String)request.getSession().getAttribute("SAML_SESSION_INDEX");
         samlSubject = (String)request.getSession().getAttribute("SAML_SUBJECT");
         samlNameIDFormat = (String)request.getSession().getAttribute("SAML_NAMEID_FORMAT");
         reqId = (String)request.getAttribute("SAML_LOGOUT_REQUEST_ID");
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var9.getMessage(), (Throwable)var9);
      }

      return getIDPLogoutDetails(accessUrl, relayState, samlSessionIndex, samlSubject, samlNameIDFormat, isSAMLLogoutReq, reqId);
   }

   public static JSONObject getIDPLogoutDetails(HttpServletRequest request, String accessUrl, String relayState, Boolean isSAMLLogoutReq) throws Exception {
      String samlSessionIndex = null;
      String samlSubject = null;
      String samlNameIDFormat = null;
      String reqId = null;

      try {
         samlSessionIndex = (String)request.getSession().getAttribute("SAML_SESSION_INDEX");
         samlSubject = (String)request.getSession().getAttribute("SAML_SUBJECT");
         samlNameIDFormat = (String)request.getSession().getAttribute("SAML_NAMEID_FORMAT");
         reqId = (String)request.getAttribute("SAML_LOGOUT_REQUEST_ID");
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var9.getMessage(), (Throwable)var9);
      }

      return getIDPLogoutDetails(accessUrl, relayState, samlSessionIndex, samlSubject, samlNameIDFormat, isSAMLLogoutReq, reqId);
   }

   public static JSONObject getIDPLogoutDetails(
      String accessUrl, String samlSessionIndex, String samlSubject, String samlNameIDFormat, Boolean isSAMLLogoutReq, String reqId
   ) throws Exception {
      return getIDPLogoutDetails(accessUrl, accessUrl, samlSessionIndex, samlSubject, samlNameIDFormat, isSAMLLogoutReq, reqId);
   }

   public static JSONObject getIDPLogoutDetails(
      String accessUrl, String relayState, String samlSessionIndex, String samlSubject, String samlNameIDFormat, Boolean isSAMLLogoutReq, String reqId
   ) throws Exception {
      return getIDPLogoutDetails(1L, accessUrl, relayState, null, samlSessionIndex, samlSubject, samlNameIDFormat, isSAMLLogoutReq, reqId);
   }

   public static JSONObject getIDPLogoutDetails(
      Long authModeBit,
      String accessUrl,
      String relayState,
      Long authConfigId,
      String samlSessionIndex,
      String samlSubject,
      String samlNameIDFormat,
      Boolean isSAMLLogoutReq,
      String reqId
   ) throws Exception {
      JSONObject samlConfiguration = new JSONObject();

      try {
         String logoutUrl = "";
         String samlLogoutRequest = null;
         String samlLogoutResponse = null;
         String samlSignature = null;
         Boolean isSAMLLogoutSigned = false;
         Boolean isSAMLSLOEnabled = true;
         Criteria criteria = null;
         if (authConfigId != null) {
            criteria = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
         }

         DataObject dO1 = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", criteria);
         DataObject dO2 = null;
         String samlLoginPath = getAuthParamValue("AUTH_LOGIN_URL");
         if (!dO1.isEmpty()) {
            Iterator it1 = dO1.getRows("ADSIAMIDPAuthConfig");

            while (it1.hasNext()) {
               Row row1 = (Row)it1.next();
               if ((authModeBit & (Long)row1.get("AUTH_MODE_BIT")) == authModeBit) {
                  samlConfiguration.put("SP_ISSUER_URL", accessUrl + samlLoginPath + "/" + (String)row1.get("URL_CONFIG_ID"));
                  samlConfiguration.put("SAML_SESSION_INDEX", samlSessionIndex);
                  samlConfiguration.put("SAML_SUBJECT", samlSubject);
                  samlConfiguration.put("SAML_NAMEID_FORMAT", samlNameIDFormat);
                  criteria = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), (Long)row1.get("AUTH_CONFIG_ID"), 0);
                  dO2 = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", criteria);
                  Iterator it2 = dO2.getRows("ADSIAMIDPAuthConfigParams");

                  while (it2.hasNext()) {
                     Row row2 = (Row)it2.next();
                     if ("LOGOUT_URL".equals((String)row2.get("PARAM_NAME"))) {
                        logoutUrl = (String)row2.get("PARAM_VALUE");
                     }

                     if ("SAML_SLO_ENABLED".equals((String)row2.get("PARAM_NAME"))) {
                        isSAMLSLOEnabled = Boolean.parseBoolean((String)row2.get("PARAM_VALUE"));
                     }

                     if (isSAMLLogoutReq && "SAML_LOGOUT_REQ_SIGNED".equals((String)row2.get("PARAM_NAME"))) {
                        isSAMLLogoutSigned = Boolean.parseBoolean((String)row2.get("PARAM_VALUE"));
                     } else if (!isSAMLLogoutReq && "SAML_LOGOUT_RES_SIGNED".equals((String)row2.get("PARAM_NAME"))) {
                        isSAMLLogoutSigned = Boolean.parseBoolean((String)row2.get("PARAM_VALUE"));
                     }
                  }

                  if (isSAMLSLOEnabled && !"".equals(logoutUrl)) {
                     samlConfiguration.put("SAML_STATUS", "urn:oasis:names:tc:SAML:2.0:status:Success");
                     if (samlSessionIndex == null || samlSubject == null) {
                        samlConfiguration.put("SAML_STATUS", "urn:oasis:names:tc:SAML:2.0:status:RequestDenied");
                     }

                     samlConfiguration.put("LOGOUT_URL", logoutUrl);
                     samlConfiguration.put("IS_SIGNED_SAML_LOGOUT", isSAMLLogoutSigned);
                     samlConfiguration.put("SAML_SLO_ENABLED", true);
                     if (isSAMLLogoutReq) {
                        SAMLAuthnRequestBuilder.generateSAMLLogoutRequest(samlConfiguration);
                        samlConfiguration.put("IDP_SAML_RELAYSTATE", Base64.encodeBase64String(relayState.getBytes()));
                        samlConfiguration.put("IDP_SAML_REQUEST_SIGALG", "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256");
                     } else {
                        samlConfiguration.put("SAML_LOGOUT_REQUEST_ID", reqId);
                        SAMLAuthnRequestBuilder.generateSAMLLogoutResponse(samlConfiguration);
                        samlLogoutResponse = samlConfiguration.optString("IDP_SAML_LOGOUT_RESPONSE", null);
                        logoutUrl = logoutUrl
                           + "?SAMLResponse="
                           + samlLogoutResponse
                           + "&Signature="
                           + samlSignature
                           + "&SigAlg="
                           + URLEncoder.encode("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256", "UTF-8");
                        samlConfiguration.put("SAML_LOGOUT_URL", logoutUrl);
                     }
                  }
               }
            }
         }
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var24.getMessage(), (Throwable)var24);
      }

      if (samlConfiguration.has("SAML_LOGOUT_REQUEST_ID")) {
         addSAMLLogoutRequestId(samlConfiguration.optString("SAML_LOGOUT_REQUEST_ID", null));
      }

      return samlConfiguration;
   }

   public static void setSAMLReqProps(JSONObject samlReqProps) {
      try {
         DataObject dO = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSIAMIDPSAMLReqEntries");
         row.set("REQUEST_ID", samlReqProps.optString("REQUEST_ID", null));
         row.set("OPERATION", samlReqProps.optString("OPERATION", null));
         row.set("LOGIN_ID", Long.parseLong(samlReqProps.optString("LOGIN_ID", null)));
         row.set("PARAMS", samlReqProps.optString("PARAMS", null));
         row.set("EXPIRY_TIME", Long.parseLong(samlReqProps.optString("EXPIRY_TIME", null)));
         dO.addRow(row);
         CommonUtil.getPersistence().add(dO);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void getSAMLReqProps(JSONObject samlReqProps) {
      try {
         String requestId = StrUtil.queryEscape(samlReqProps.optString("REQUEST_ID", null));
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPSAMLReqEntries", "REQUEST_ID"), requestId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPSAMLReqEntries", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMIDPSAMLReqEntries");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               samlReqProps.put("LOGIN_ID", (Long)row.get("LOGIN_ID"));
               samlReqProps.put("OPERATION", (String)row.get("OPERATION"));
               samlReqProps.put("PARAMS", (String)row.get("PARAMS"));
               samlReqProps.put("EXPIRY_TIME", (Long)row.get("EXPIRY_TIME"));
            }

            CommonUtil.getPersistence().delete(crit);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getSAMLConfigDetails(String urlConfigId) {
      JSONObject samlConfigDetails = new JSONObject();

      try {
         urlConfigId = StrUtil.queryEscape(urlConfigId);
         Criteria c = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "URL_CONFIG_ID"), urlConfigId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSIAMIDPAuthConfig");
            Long authConfigId = (Long)r.get("AUTH_CONFIG_ID");
            samlConfigDetails.put("AUTH_CONFIG_ID", r.get("AUTH_CONFIG_ID"));
            samlConfigDetails.put("AUTH_MODE_BIT", (Long)r.get("AUTH_MODE_BIT"));
            c = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigId, 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", c);
            if (!dO.isEmpty()) {
               Iterator it = dO.getRows("ADSIAMIDPAuthConfigParams");

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  samlConfigDetails.put((String)row.get("PARAM_NAME"), (String)row.get("PARAM_VALUE"));
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var9.getMessage(), (Throwable)var9);
      }

      return samlConfigDetails;
   }

   public static long getAuthModeBitVsName(String authModeName) {
      Long authModeBit = 0L;

      try {
         JSONObject authModeBitVsName = new JSONObject("{LOGIN_AUTH:1,MFA_AUTH:2,TFA_AUTH:4}");
         String[] authModes = authModeName.split(",");
         int length = authModes.length;

         for (int i = 0; i < length; i++) {
            authModeBit = authModeBit + Long.parseLong(authModeBitVsName.optString(authModes[i], null));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var6.getMessage(), (Throwable)var6);
      }

      return authModeBit;
   }

   public static String getAuthModeNameVsBit(Long authModeBit) {
      String authModeName = "";

      try {
         JSONObject authModeBitVsName = new JSONObject("{LOGIN_AUTH:1,MFA_AUTH:2,TFA_AUTH:4}");
         Iterator<String> keysAuthMode = authModeBitVsName.keys();

         while (keysAuthMode.hasNext()) {
            String authKey = keysAuthMode.next();
            Long authBit = Long.parseLong(authModeBitVsName.optString(authKey, null));
            if ((authModeBit & authBit) == authBit) {
               authModeName = authModeName + authKey + ",";
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var6.getMessage(), (Throwable)var6);
      }

      return authModeName;
   }

   public static String getEncPublicKeyInfo(String urlConfigId) {
      String spPublicKey = null;

      try {
         JSONObject samlIdpAuthConfig = getSAMLConfigDetails(urlConfigId);
         if (samlIdpAuthConfig.optString("ENCRYPTION_CERT_SELECTED", "SELF_SIGNED").equals("CA_SIGNED")) {
            spPublicKey = samlIdpAuthConfig.getString("CA_SIGNED_PUBLIC_KEY");
         } else {
            spPublicKey = SAMLIDPUtil.getSelfSignedKeyFromFile(SSOSAMLConstants.SP_SAML_ENC_PUB_PEM);
         }

         spPublicKey = spPublicKey.replace("-----BEGIN CERTIFICATE-----", "");
         spPublicKey = spPublicKey.replace("-----END CERTIFICATE-----", "");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: " + var3.getMessage());
      }

      return spPublicKey;
   }

   public static boolean isValidUrlConfigId(String urlConfigId) throws Exception {
      try {
         urlConfigId = StrUtil.queryEscape(urlConfigId);
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "URL_CONFIG_ID"), urlConfigId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", crit);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static boolean isValidIssuerUrl(String issuerUrl, String urlConfigId) throws Exception {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "URL_CONFIG_ID"), urlConfigId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfig", crit);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADSIAMIDPAuthConfig");
            Long authConfigId = (Long)row.get("AUTH_CONFIG_ID");
            crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigId, 0);
            crit = crit.and(new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "PARAM_NAME"), "ISSUER_URL", 0));
            dO = CommonUtil.getPersistence().get("ADSIAMIDPAuthConfigParams", crit);
            if (!dO.isEmpty()) {
               Row r = dO.getFirstRow("ADSIAMIDPAuthConfigParams");
               String idpIssuerUrl = (String)r.get("PARAM_VALUE");
               if (idpIssuerUrl.equals(issuerUrl)) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var8.getMessage(), (Throwable)var8);
      }

      return false;
   }

   public static String getAuthFlow(HttpServletRequest request, String urlConfigId) throws Exception {
      try {
         Boolean isValidUrl = true;
         Boolean isRelayStateMand = false;
         Boolean isPortValid = false;
         String relayState = request.getParameter("RelayState");
         String accessUrl = "";
         if (relayState == null || "".equals(relayState)) {
            relayState = "samlLogin";
         }

         JSONObject samlConfigParams = getSAMLConfigDetails(urlConfigId);
         if (samlConfigParams.has("IS_RELAY_STATE_MAND")) {
            isRelayStateMand = Boolean.parseBoolean(samlConfigParams.optString("IS_RELAY_STATE_MAND", null));
         }

         if (!relayState.equals("samlLogin") || isRelayStateMand) {
            if (!relayState.equals("samlLogin")) {
               relayState = SAMLIDPUtil.decode(relayState);
            }

            URI actualUri = new URI(relayState);
            if (samlConfigParams.has("SAML_AUTH_CLASS")) {
               SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", null));
               accessUrl = samlAuthClass.getProductAccessUrl();
            }

            URI accessUri = new URI(accessUrl);
            String samlrequestProtocol = accessUri.getScheme();
            int samlRequestPort = Integer.valueOf(accessUri.getPort());
            if (actualUri.getPort() == -1 && (samlRequestPort == 80 || samlRequestPort == 443)) {
               isPortValid = true;
            }

            isValidUrl = samlrequestProtocol.equalsIgnoreCase(actualUri.getScheme()) && (samlRequestPort == actualUri.getPort() || isPortValid);
         }

         if (isValidUrl) {
            if (relayState.contains("samlLogin")) {
               return "SAML_LOGIN";
            }

            if (relayState.contains("factorAuth")) {
               return "FACTOR_AUTHENTICATION";
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, var12.getMessage());
      }

      return null;
   }

   public static void addSAMLLogoutRequestId(String requestId) throws Exception {
      try {
         DataObject dO = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSIAMIDPSAMLLogoutReqEntries");
         row.set("REQUEST_ID", requestId);
         row.set("IDP_AUTHENTICATOR", "SAML_AUTHENTICATOR");
         dO.addRow(row);
         CommonUtil.getPersistence().add(dO);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void deleteSAMLLogoutRequestId(String requestId) throws Exception {
      try {
         Criteria crit = null;
         if (requestId != null) {
            crit = new Criteria(Column.getColumn("ADSIAMIDPSAMLLogoutReqEntries", "REQUEST_ID"), requestId, 0);
         }

         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static boolean isSAMLLogoutRequestExists(String requestId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMIDPSAMLLogoutReqEntries", "REQUEST_ID"), requestId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMIDPSAMLLogoutReqEntries", crit);
         if (!dO.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static JSONObject getSPDetails(JSONObject samlConfigurations) throws Exception {
      JSONObject spConfigDetails = new JSONObject();
      String spLoginPath = getAuthParamValue("AUTH_LOGIN_URL");
      String spLogoutPath = getAuthParamValue("AUTH_LOGOUT_URL");
      String urlConfigId = samlConfigurations.optString("URL_CONFIG_ID");
      String serverURL = getAccessUrl(urlConfigId);
      if (CommonUtil.getProductParamValue("SAML_CUSTOM_URL") != null) {
         JSONObject customUrlProps = getCustomServerUrl();
         serverURL = customUrlProps.optString("serverURL", null);
         customUrlProps.put("urlConfig", spLoginPath + "/" + urlConfigId);
         customUrlProps.put("logoutUrlConfig", spLogoutPath + "/" + urlConfigId);
         spConfigDetails.put("CUSTOM_URL_PROPS", customUrlProps);
      }

      String acsURL = serverURL + spLoginPath + "/" + urlConfigId;
      String logoutURL = serverURL + spLogoutPath + "/" + urlConfigId;
      spConfigDetails.put("SP_ACS_URL", acsURL);
      spConfigDetails.put("SP_LOGOUT_URL", logoutURL);
      spConfigDetails.put("URL_CONFIG_ID_GEN", urlConfigId);
      spConfigDetails.put("AUTH_MODE_NAME", samlConfigurations.optString("AUTH_MODE_NAME", "LOGIN_AUTH"));
      spConfigDetails.put("AUTH_MODE_BIT", samlConfigurations.optLong("AUTH_MODE_BIT", 1L));
      if (isRelayStateEnabled()) {
         String relayStateAuthName = spLoginPath;
         if (spConfigDetails.optString("AUTH_MODE_NAME").equals("LOGIN_AUTH")) {
            relayStateAuthName = spLoginPath + "/LoginAuth";
         }

         String relayState = serverURL + relayStateAuthName;
         relayState = Base64.encodeBase64String(relayState.getBytes());
         spConfigDetails.put("RELAY_STATE", relayState);
         spConfigDetails.put("RELAY_STATE_AUTH_NAME", relayStateAuthName);
      }

      return spConfigDetails;
   }

   public static JSONObject getSAMLMappingAttrDetails(JSONObject samlSSOProps, Long loginId) throws Exception {
      JSONObject samlMappingAttrDetails = new JSONObject();
      JSONObject selectedValues = new JSONObject();
      JSONArray mappingAttributeList = getLoginMappingAttributeList();
      JSONArray domainList = getDomainList(loginId);
      samlMappingAttrDetails.put("MAPPING_ATTR_LIST", mappingAttributeList);
      samlMappingAttrDetails.put("DOMAIN_LIST", domainList);
      if (!StrUtil.isEmpty(samlSSOProps.optString("MAP_PARAM_NAME"))) {
         String currentMappingAttribute = samlSSOProps.getString("MAP_PARAM_NAME");

         for (int i = 0; mappingAttributeList != null && i < mappingAttributeList.length(); i++) {
            JSONObject currMappingAttributeObj = (JSONObject)mappingAttributeList.get(i);
            if (currentMappingAttribute.equals(currMappingAttributeObj.getString("CLIENT_VALUE"))) {
               selectedValues.put("MAP_PARAM_NAME", currentMappingAttribute);
               selectedValues.put("IDP_MAPPING_ATTRIBUTE_ID", currMappingAttributeObj.get("SERVER_VALUE"));
               selectedValues.put("IDP_MAPPING_ATTRIBUTE_DOMAIN_ID", 0);
            }
         }

         if (!StrUtil.isEmpty(samlSSOProps.optString("MAP_PARAM_DOMAIN_NAME"))) {
            String currentMappingAttributeDomainName = samlSSOProps.optString("MAP_PARAM_DOMAIN_NAME");

            for (int ix = 0; domainList != null && ix < domainList.length(); ix++) {
               JSONObject currMappingAttributeDomainObj = (JSONObject)domainList.get(ix);
               if (currentMappingAttributeDomainName.equals(currMappingAttributeDomainObj.getString("CLIENT_VALUE"))) {
                  selectedValues.put("MAP_PARAM_DOMAIN_NAME", currentMappingAttributeDomainName);
                  selectedValues.put("IDP_MAPPING_ATTRIBUTE_DOMAIN_ID", currMappingAttributeDomainObj.get("SERVER_VALUE"));
               }
            }
         }

         samlMappingAttrDetails.put("SELECTED_VALUES", selectedValues);
      }

      return samlMappingAttrDetails;
   }

   public static JSONObject getSAMLSSOProperties() throws Exception {
      JSONObject samlSSOProps = new JSONObject();
      String urlConfigId = "";
      JSONObject samlConfiguration = getSAMLConfigurations("LOGIN_AUTH");
      Iterator keys = samlConfiguration.keys();
      if (keys.hasNext()) {
         samlSSOProps = samlConfiguration.optJSONObject(keys.next().toString());
      }

      if (samlSSOProps != null && samlSSOProps.length() > 0) {
         urlConfigId = samlSSOProps.optString("URL_CONFIG_ID", "");
         if (samlSSOProps.has("SAML_AUTHN_CONTEXT")) {
            samlSSOProps.put("SAML_AUTHN_CONTEXT", new JSONArray(samlSSOProps.optString("SAML_AUTHN_CONTEXT")));
         }
      }

      if (urlConfigId.equals("")) {
         urlConfigId = ProductUniqueSeqGenerator.generateUniqueIdentifier();
      }

      samlSSOProps.put("URL_CONFIG_ID", urlConfigId);
      return samlSSOProps;
   }

   public static JSONArray getDomainList(Long loginId) throws Exception {
      JSONArray domainNameList = new JSONArray();
      JSONArray domainList = ADSDomainHandler.getAllDomainDetails(loginId);
      JSONObject responseObj = null;

      for (int i = 0; i < domainList.length(); i++) {
         responseObj = new JSONObject();
         JSONObject temp = domainList.getJSONObject(i);
         responseObj.put("SERVER_VALUE", i);
         responseObj.put("CLIENT_VALUE", temp.get("DOMAIN_NAME"));
         domainNameList.put(responseObj);
      }

      return domainNameList;
   }

   public void startThread(String requestId, HttpSession session) {
      try {
         SAMLIDPAuthHandler.SAMLIDPLogoutThread logoutThread = new SAMLIDPAuthHandler.SAMLIDPLogoutThread(requestId, session);
         Thread t = new Thread(logoutThread);
         t.start();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void doLogout(String urlConfigId, HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject samlConfigParams = getSAMLConfigDetails(urlConfigId);
         if (samlConfigParams.has("SAML_AUTH_CLASS")) {
            SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", null));
            samlAuthClass.logout(request, response);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void downloadSPMetadata(String urlConfigId, String accessUrl, HttpServletResponse response) throws Exception {
      downloadSPMetadata(urlConfigId, accessUrl, response, new JSONObject());
   }

   public static void downloadSPMetadata(String urlConfigId, String accessUrl, HttpServletResponse response, JSONObject spMetadata) throws Exception {
      InputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         String samlLoginPath = getAuthParamValue("AUTH_LOGIN_URL");
         String samlLogoutPath = getAuthParamValue("AUTH_LOGOUT_URL");
         spMetadata.put("ENTITY_ID", accessUrl + samlLoginPath + "/" + urlConfigId);
         spMetadata.put("LOGOUT_URL", accessUrl + samlLogoutPath + "/" + urlConfigId);
         spMetadata.put("ACS_URL", accessUrl + samlLoginPath + "/" + urlConfigId);
         spMetadata.put("SUPPORTED_KEYINFO", "true");
         String metaDataStr = SAMLAuthnRequestBuilder.generateSPMetaData(spMetadata);
         response.setContentType("application/octet-stream");
         response.setContentLength(metaDataStr.length());
         response.setHeader("Content-Disposition", "attachment;filename=\"sp_metadata.xml\"");
         in = new ByteArrayInputStream(metaDataStr.getBytes());
         byte[] sendData = new byte[metaDataStr.length()];
         in.read(sendData);
         bos.write(sendData, 0, sendData.length);
         bos.flush();
         response.flushBuffer();
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var14.getMessage(), (Throwable)var14);
      } finally {
         if (outStream != null) {
            outStream.close();
         }

         if (bos != null) {
            bos.close();
         }

         if (in != null) {
            in.close();
         }
      }
   }

   public static void downloadSPX509Cert(String shaMethod, HttpServletResponse response) throws Exception {
      FileInputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject certDetails = dataProvider.getSAMLCertConfigDetails();
         String productHome = System.getProperty("server.home");
         String filePath = productHome + File.separator + SSOSAMLConstants.SAML_PUBLIC_CERT;
         if ("SHA256".equals(shaMethod)) {
            filePath = productHome + File.separator + SSOSAMLConstants.SAML_PUBLIC_CERT256;
         }

         File file = new File(filePath);
         if (!file.exists()) {
            SAMLIDPUtil.generateSAMLCertificates();
         }

         response.setContentType("application/octet-stream");
         response.setContentLength((int)file.length());
         response.setHeader("Content-Disposition", "attachment;filename=\"" + certDetails.optString("CN", CommonUtil.getProductTagName()) + "cert.pem\"");
         in = new FileInputStream(file);
         byte[] sendData = new byte[(int)file.length()];
         in.read(sendData);
         bos.write(sendData, 0, sendData.length);
         bos.flush();
         response.flushBuffer();
      } catch (FileNotFoundException var15) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var15.getMessage(), (Throwable)var15);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var16.getMessage(), (Throwable)var16);
      } finally {
         outStream.close();
         bos.close();
         in.close();
      }
   }

   public static void downloadEncSelfSignedCert(HttpServletResponse response) throws Exception {
      FileInputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         String productHome = System.getProperty("server.home");
         String filePath = productHome + File.separator + SSOSAMLConstants.SP_SAML_ENC_PUB_PEM;
         File file = new File(filePath);
         if (!file.exists() && SAMLIDPUtil.generateSPEncCertificate()) {
            file = new File(filePath);
         }

         response.setContentType("application/octet-stream");
         response.setContentLength((int)file.length());
         response.setHeader("Content-Disposition", "attachment;filename=\"PublicEncryptionCert.pem\"");
         in = new FileInputStream(file);
         byte[] sendData = new byte[(int)file.length()];
         in.read(sendData);
         bos.write(sendData, 0, sendData.length);
         bos.flush();
         response.flushBuffer();
      } catch (FileNotFoundException var12) {
         LOGGER.log(Level.SEVERE, "Error while downloading encryption certificate :: " + var12.getMessage(), (Throwable)var12);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Error while downloading encryption certificate :: " + var13.getMessage(), (Throwable)var13);
      } finally {
         outStream.close();
         bos.close();
         in.close();
      }
   }

   public static void addMETrackEntry(String idpName) {
      JSONObject samlData = new JSONObject();

      try {
         samlData.put("IS_ENABLED", isSAMLEnabled());
         if (idpName != null) {
            samlData.put("IDP_NAME", idpName);
         }

         FeatureUtil.addFeatureAudit("SAML_AUTHENTICATION", samlData);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "unable to fetch add METrack details for saml " + var3.getMessage());
      }
   }

   public static JSONObject getMETrackDetails() {
      return FeatureUtil.getFeatureAudit("SAML_AUTHENTICATION");
   }

   public static String getAuthConfigParamValue(String paramKey) {
      return getAuthConfigParamValue(paramKey, null);
   }

   public static String getAuthConfigParamValue(String paramKey, Long authConfigID) {
      try {
         Column col = Column.getColumn("ADSIAMIDPAuthConfigParams", "PARAM_NAME");
         Criteria criteria = new Criteria(col, paramKey, 0);
         if (authConfigID != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSIAMIDPAuthConfigParams", "AUTH_CONFIG_ID"), authConfigID, 0));
         }

         DataObject dataObject = CommonUtil.getCachedPersistence().get("ADSIAMIDPAuthConfigParams", criteria);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSIAMIDPAuthConfigParams");
            return (String)r.get("PARAM_VALUE");
         } else {
            return null;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.WARNING, "Caught exception while retrieving Parameter:" + paramKey + " from DB.", (Throwable)var7);
         return null;
      }
   }

   public static JSONObject parseSAMLIDPConfiguration(JSONObject jsonObject, boolean excludeEmptyParams) {
      JSONObject samlIDPConfiguration = new JSONObject();
      jsonObject.put("AUTH_CONFIG_ID", jsonObject.optString("AUTH_CONFIG_ID", ""));
      jsonObject.put("IDP_AUTHENTICATOR_ID", jsonObject.optInt("IDP_AUTHENTICATOR_ID", 0));
      jsonObject.put("IDP_AUTHENTICATOR", jsonObject.optString("IDP_AUTHENTICATOR", ""));
      jsonObject.put("IDP_PROVIDER_NAME", jsonObject.optString("IDP_PROVIDER_NAME", ""));
      jsonObject.put("ISSUER_URL", jsonObject.optString("ISSUER_URL", ""));
      jsonObject.put("LOGIN_URL", jsonObject.optString("LOGIN_URL", ""));
      jsonObject.put("LOGOUT_URL", jsonObject.optString("LOGOUT_URL", ""));
      jsonObject.put("PUBLIC_KEY", jsonObject.optString("PUBLIC_KEY", ""));
      jsonObject.put("SAML_REQUEST_SIGNED", jsonObject.optString("SAML_REQUEST_SIGNED", "false"));
      jsonObject.put(
         "SAML_AUTHN_CONTEXT", new JSONArray(jsonObject.optString("SAML_AUTHN_CONTEXT", "[" + SAMLAuthnRequestBuilder.AuthnContextClass.PPT.name() + "]"))
      );
      jsonObject.put("SAML_RESPONSE_SIGNED", jsonObject.optString("SAML_RESPONSE_SIGNED", "false"));
      jsonObject.put("SAML_ASSERTION_SIGNED", jsonObject.optString("SAML_ASSERTION_SIGNED", "true"));
      jsonObject.put("ASSERTION_SIG_ALG", jsonObject.optString("ASSERTION_SIG_ALG", "SHA256"));
      jsonObject.put("SAML_ASSERTION_ENCRYPTED", jsonObject.optString("SAML_ASSERTION_ENCRYPTED", "false"));
      jsonObject.put("ENCRYPTION_CERT_SELECTED", jsonObject.optString("ENCRYPTION_CERT_SELECTED", "SELF_SIGNED"));
      jsonObject.put("CA_SIGNED_PUBLIC_KEY", jsonObject.optString("CA_SIGNED_PUBLIC_KEY", ""));
      jsonObject.put("CA_SIGNED_PRIVATE_KEY", jsonObject.optString("CA_SIGNED_PRIVATE_KEY", ""));
      jsonObject.put("SAML_SLO_ENABLED", jsonObject.optString("SAML_SLO_ENABLED", "false"));
      jsonObject.put("SAML_LOGOUT_REQ_SIGNED", jsonObject.optString("SAML_LOGOUT_REQ_SIGNED", "false"));
      jsonObject.put("SAML_LOGOUT_RES_SIGNED", jsonObject.optString("SAML_LOGOUT_RES_SIGNED", "false"));
      String[] samlIDPProperties = new String[]{
         "ISSUER_URL",
         "LOGIN_URL",
         "PUBLIC_KEY",
         "LOGOUT_URL",
         "IDP_PROVIDER_NAME",
         "IDP_PROVIDER_LOGO_NAME",
         "IDP_PROVIDER_LOGO_PATH",
         "AUTH_MODE_NAME",
         "UPDATE_AUTH_CONFIG_ID",
         "AUTH_MODE_BIT",
         "AUTH_CONFIG_ID",
         "URL_CONFIG_ID",
         "IDP_AUTHENTICATOR",
         "IDP_AUTHENTICATOR_ID",
         "SAML_LOGOUT_REQ_SIGNED",
         "SAML_LOGOUT_RES_SIGNED",
         "SAML_REQUEST_SIGNED",
         "SAML_RESPONSE_SIGNED",
         "SAML_ASSERTION_SIGNED",
         "ASSERTION_SIG_ALG",
         "SAML_ASSERTION_ENCRYPTED",
         "ENCRYPTION_CERT_SELECTED",
         "SAML_SLO_ENABLED",
         "CA_SIGNED_PUBLIC_KEY",
         "CA_SIGNED_PRIVATE_KEY",
         "SAML_AUTHN_CONTEXT",
         "CA_SIGNED_PUBLIC_KEY_FILE_NAME",
         "CA_SIGNED_PRIVATE_KEY_FILE_NAME"
      };

      for (int i = 0; i < samlIDPProperties.length; i++) {
         if (jsonObject.has(samlIDPProperties[i]) && (!excludeEmptyParams || !"".equals(jsonObject.optString(samlIDPProperties[i], "")))) {
            samlIDPConfiguration.put(samlIDPProperties[i], jsonObject.get(samlIDPProperties[i]));
         }
      }

      return samlIDPConfiguration;
   }

   public static JSONObject getSAMLCertificateDetails(JSONObject samlSSOProps) {
      JSONObject signingCertDetails = new JSONObject();
      SAMLIDPUtil.getDefaultCertificateDetails(signingCertDetails, "SIGNING");
      JSONObject encryptionCertDetails = new JSONObject();
      if (samlSSOProps.optString("ENCRYPTION_CERT_SELECTED", "").equals("CA_SIGNED")) {
         String caSignedCertificate = samlSSOProps.optString("CA_SIGNED_PUBLIC_KEY");
         SAMLIDPUtil.getCertificateDetails(encryptionCertDetails, caSignedCertificate);
      } else {
         SAMLIDPUtil.getDefaultCertificateDetails(encryptionCertDetails, "ENCRYPTION");
      }

      JSONObject certDetails = new JSONObject();
      certDetails.put("SIGNING_CERTIFICATE", signingCertDetails);
      certDetails.put("ENCRYPTION_CERTIFICATE", encryptionCertDetails);
      return certDetails;
   }

   public static String validateSAMLConfigParams(JSONObject samlConfigDetails) throws Exception {
      if (StrUtil.isEmpty(samlConfigDetails.optString("ISSUER_URL"))) {
         return "ads.iamapps.config.fields.valid_issuer_url";
      } else if (StrUtil.isEmpty(samlConfigDetails.optString("LOGIN_URL"))) {
         return "ads.iamapps.config.fields.empty_login_url";
      } else if (samlConfigDetails.optString("PUBLIC_KEY", "").isEmpty()) {
         return "ads.iamapps.config.fields.empty_certificate_content";
      } else if (!samlConfigDetails.optBoolean("SAML_RESPONSE_SIGNED") && !samlConfigDetails.optBoolean("SAML_ASSERTION_SIGNED")) {
         return "ads.saml.config.alert.mand_assert_resp_signed";
      } else if (samlConfigDetails.optBoolean("SAML_SLO_ENABLED") && StrUtil.isEmpty(samlConfigDetails.optString("LOGOUT_URL"))) {
         return "ads.saml.config.alert.fill_idp_logout_url";
      } else if (samlConfigDetails.optString("IDP_AUTHENTICATOR").equals("Custom SAML") && StrUtil.isEmpty(samlConfigDetails.optString("IDP_PROVIDER_NAME"))) {
         return "ads.iamapps.config.fields.custom_idp_name";
      } else {
         if (samlConfigDetails.optBoolean("SAML_ASSERTION_ENCRYPTED") && samlConfigDetails.optString("ENCRYPTION_CERT_SELECTED").equalsIgnoreCase("CA_SIGNED")) {
            if (samlConfigDetails.has("AUTH_CONFIG_ID") || samlConfigDetails.has("UPDATE_AUTH_CONFIG_ID")) {
               long authConfigID = samlConfigDetails.optLong("AUTH_CONFIG_ID", samlConfigDetails.optLong("UPDATE_AUTH_CONFIG_ID"));
               if (!samlConfigDetails.has("CA_SIGNED_PUBLIC_KEY")) {
                  samlConfigDetails.put("CA_SIGNED_PUBLIC_KEY", getAuthConfigParamValue("CA_SIGNED_PUBLIC_KEY", authConfigID));
               }

               if (!samlConfigDetails.has("CA_SIGNED_PRIVATE_KEY")) {
                  samlConfigDetails.put("CA_SIGNED_PRIVATE_KEY", getAuthConfigParamValue("CA_SIGNED_PRIVATE_KEY", authConfigID));
               }
            }

            if (StrUtil.isEmpty(samlConfigDetails.optString("CA_SIGNED_PUBLIC_KEY"))) {
               return "ads.saml.config.alert.mand_ca_pub_key";
            }

            if (StrUtil.isEmpty(samlConfigDetails.optString("CA_SIGNED_PRIVATE_KEY"))) {
               return "ads.saml.config.alert.mand_ca_priv_key";
            }

            JSONObject certDetails = new JSONObject();
            SAMLIDPUtil.getCertificateDetails(certDetails, samlConfigDetails.getString("CA_SIGNED_PUBLIC_KEY"));
            if (certDetails.optBoolean("IS_SP_CERTIFICATE_EXPIRED")) {
               return "ads.saml.config.alert.ca_encryption_cert_expired";
            }
         }

         JSONObject certDetails = new JSONObject();
         SAMLIDPUtil.getDefaultCertificateDetails(certDetails, "SIGNING");
         if (certDetails.optBoolean("IS_SP_CERTIFICATE_EXPIRED")) {
            return "ads.saml.config.alert.signing_cert_expired";
         } else {
            SAMLIDPUtil.getDefaultCertificateDetails(certDetails, "ENCRYPTION");
            if (certDetails.optBoolean("IS_SP_CERTIFICATE_EXPIRED")) {
               return "ads.saml.config.alert.encryption_cert_expired";
            } else {
               if (samlConfigDetails.has("MAP_PARAM_NAME") && !StrUtil.isEmpty(samlConfigDetails.optString("MAP_PARAM_NAME"))) {
                  DataObject dataObject = DBUtil.getDataObject("ADSIAMIDPMappingAttributes", "MAPPING_ATTRIBUTE_NAME", "MAP_PARAM_NAME", 0);
                  if (dataObject == null) {
                     return "ads.saml.config.alert.invalid.mapping_attr_value";
                  }
               }

               if (samlConfigDetails.has("MAP_PARAM_DOMAIN_NAME") && !StrUtil.isEmpty(samlConfigDetails.optString("MAP_PARAM_DOMAIN_NAME"))) {
                  DataObject dataObject = DBUtil.getDataObject("ADSDomainConfiguration", "DOMAIN_NAME", "MAP_PARAM_DOMAIN_NAME", 0);
                  if (dataObject == null) {
                     return "ads.saml.config.alert.invalid.mapping_attr_domain_value";
                  }
               }

               return null;
            }
         }
      }
   }

   public static void regenerateSAMLSPCert(HttpServletRequest request, HttpServletResponse response) {
      JSONObject statusJSON = new JSONObject();

      try {
         String certTypes = !StrUtil.isEmpty(request.getParameter("CERT_TYPE")) ? request.getParameter("CERT_TYPE") : "SIGNING";
         String[] certTypeList = certTypes.split(",");

         for (String certType : certTypeList) {
            if ("SIGNING".equalsIgnoreCase(certType)) {
               SAMLIDPUtil.generateNewCertificate();
               JSONObject signingCertDetails = new JSONObject();
               SAMLIDPUtil.getDefaultCertificateDetails(signingCertDetails, "SIGNING");
               statusJSON.put("SIGNING_CERTIFICATE", signingCertDetails);
            } else if ("ENCRYPTION".equalsIgnoreCase(certType)) {
               SAMLIDPUtil.generateNewSPEncCertificate();
               JSONObject encryptionCertDetails = new JSONObject();
               SAMLIDPUtil.getDefaultCertificateDetails(encryptionCertDetails, "ENCRYPTION");
               statusJSON.put("ENCRYPTION_CERTIFICATE", encryptionCertDetails);
            }
         }

         statusJSON.put("sSTATUS", "ads.iamapps.alert.regen_success");
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in regenerateSAMLSPCert :: " + var10.getMessage(), (Throwable)var10);
         statusJSON.put("eSTATUS", "ads.iamapps.alert.regen_failed");
      }

      CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   public static void validateCAPublicKey(HttpServletResponse response, File caPublicKey) {
      JSONObject responseObj = new JSONObject();

      try {
         String caPublicKeyStr = SAMLIDPUtil.getCAEncPublicKey(caPublicKey);
         responseObj.put("CA_SIGNED_PUBLIC_KEY", caPublicKeyStr);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in validateCAPublicKey :: " + var4.getMessage(), (Throwable)var4);
         responseObj.put("eSTATUS", "ads.saml.config.alert.mand_ca_pub_key");
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   public static void validateCAPrivateKey(HttpServletResponse response, File caPrivateKey) {
      JSONObject responseObj = new JSONObject();

      try {
         String caPrivateKeyStr = SAMLIDPUtil.getCAEncPrivateKey(caPrivateKey);
         responseObj.put("CA_SIGNED_PRIVATE_KEY", caPrivateKeyStr);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in validateCAPrivateKey :: " + var4.getMessage(), (Throwable)var4);
         responseObj.put("eSTATUS", "ads.saml.config.alert.mand_ca_priv_key");
      }

      CommonUtil.setResponseText(response, responseObj.toString());
   }

   public class SAMLIDPLogoutThread implements Runnable {
      String requestId;
      HttpSession session;

      public SAMLIDPLogoutThread(String requestId, HttpSession session) {
         this.requestId = requestId;
         this.session = session;
      }

      @Override
      public void run() {
         this.clockTimer();
      }

      public void clockTimer() {
         try {
            Thread.sleep(60000L);
            if (SAMLIDPAuthHandler.isSAMLLogoutRequestExists(this.requestId)) {
               this.session.invalidate();
               SAMLIDPAuthHandler.deleteSAMLLogoutRequestId(this.requestId);
            }
         } catch (Exception var2) {
            SAMLIDPAuthHandler.LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var2.getMessage(), (Throwable)var2);
         }
      }
   }
}
