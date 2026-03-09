package com.manageengine.ads.fw.sso;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.iamapps.interfaces.SAMLInterface;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.File;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSSAMLAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ADSSAMLAPI instance = null;

   public static ADSSAMLAPI getInstance() {
      if (instance == null) {
         synchronized (ADSSAMLAPI.class) {
            if (instance == null) {
               instance = new ADSSAMLAPI();
            }
         }
      }

      return instance;
   }

   private ADSSAMLAPI() {
   }

   public String getSAMLSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
      JSONObject responseObj = new JSONObject();
      boolean isSAMLEnabled = SAMLIDPAuthHandler.isSAMLEnabled();
      responseObj.put("IS_SAML_CONFIGURED", SAMLIDPAuthHandler.getSAMLConfigurations("LOGIN_AUTH").length() > 0);
      responseObj.put("isSAMLEnabled", isSAMLEnabled);
      JSONObject samlSSOProps = SAMLIDPAuthHandler.getSAMLSSOProperties();
      JSONArray samlIDPList = SAMLIDPAuthHandler.getSAMLIdpAuthenticators();
      responseObj.put("SAML_IDP_LIST", samlIDPList);
      JSONObject samlSPDetails = SAMLIDPAuthHandler.getSPDetails(samlSSOProps);
      responseObj.put("SAML_SP_CONFIG", samlSPDetails);
      JSONObject samlIDPConfig = SAMLIDPAuthHandler.parseSAMLIDPConfiguration(samlSSOProps, false);
      responseObj.put("SAML_IDP_CONFIG", samlIDPConfig);
      JSONObject samlMappingAttrDetails = SAMLIDPAuthHandler.getSAMLMappingAttrDetails(samlSSOProps, loginId);
      responseObj.put("SAML_MAPPING_ATTR_DETAILS", samlMappingAttrDetails);
      responseObj.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
      responseObj.put("FORCE_SAML_LOGIN", SAMLIDPAuthHandler.isForceSAMLLogin());
      responseObj.put("SAML_CERT_DETAILS", SAMLIDPAuthHandler.getSAMLCertificateDetails(samlSSOProps));
      CommonUtil.setResponseText(response, responseObj.toString());
      return null;
   }

   public void saveSAMLConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         JSONObject fileJson = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "logoimage")
            : FileUtil.getFileFromRequest(request, "logoimage");
         this.saveSAMLConfig(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), fileJson);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in saveSAMLConfig :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public String saveSAMLConfig(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject fileJson) throws Exception {
      new JSONObject();
      String message = "";
      String messageType = "";
      JSONObject result = new JSONObject();
      boolean isCustomIDP = false;

      try {
         String logonParams = requestParams.optString("LOGONPARAMS", null);
         JSONObject samlConfiguration = new JSONObject(logonParams);
         JSONObject samlIdpConfig = samlConfiguration.getJSONObject("SAML_IDP_CONFIG");
         String forceSAMLLogin = samlConfiguration.optString("FORCE_SAML_LOGIN");
         JSONObject samlMappingAttrValue = samlConfiguration.has("SAML_MAPPING_ATTR_VALUE") ? samlConfiguration.getJSONObject("SAML_MAPPING_ATTR_VALUE") : null;
         String providerName = samlIdpConfig.has("IDP_AUTHENTICATOR") ? (String)samlIdpConfig.get("IDP_AUTHENTICATOR") : "";
         if (providerName.equals("Custom SAML")) {
            isCustomIDP = true;
            providerName = samlIdpConfig.has("IDP_PROVIDER_NAME") ? (String)samlIdpConfig.get("IDP_PROVIDER_NAME") : "";
            samlIdpConfig.put("IDP_PROVIDER_NAME", providerName);
         }

         String customServerUrl = samlConfiguration.optString("SAML_SP_CUSTOM_SERVER_URL", null);
         String mappingAttributeName = "";
         String mappingAttributeDomainName = "";
         JSONObject samlConfigDetails = SAMLIDPAuthHandler.parseSAMLIDPConfiguration(samlIdpConfig, true);
         samlConfigDetails.put("SAML_AUTH_CLASS", CommonUtil.getProductParamValue("SAML_IMPL_CLASS", "com.manageengine.ads.fw.sso.ADSSAMLImpl"));
         samlConfigDetails.put("AUTH_MODE_NAME", "LOGIN_AUTH");
         if (SAMLIDPAuthHandler.isRelayStateEnabled()) {
            samlConfigDetails.put("IS_RELAY_STATE_MAND", "true");
         } else if (samlConfigDetails.has("RELAY_STATE")) {
            samlConfigDetails.remove("RELAY_STATE");
         }

         samlConfigDetails.put("SAML_REQ_BINDING", "GET");
         if (samlMappingAttrValue != null) {
            mappingAttributeName = samlMappingAttrValue.optString("MAP_PARAM_NAME", "");
            mappingAttributeDomainName = samlMappingAttrValue.optString("MAP_PARAM_DOMAIN_NAME", "");
         }

         samlConfigDetails.put("MAP_PARAM_NAME", mappingAttributeName);
         samlConfigDetails.put("MAP_PARAM_DOMAIN_NAME", mappingAttributeDomainName);
         String urlConfigId = samlIdpConfig.optString("URL_CONFIG_ID", ProductUniqueSeqGenerator.generateUniqueIdentifier());
         samlConfigDetails.put("URL_CONFIG_ID", urlConfigId);
         if (isCustomIDP) {
            String idpLogoName = null;
            if (fileJson != null) {
               idpLogoName = fileJson.has("FILE_NAME") ? (String)fileJson.get("FILE_NAME") : null;
               File file = (File)fileJson.opt("FILE");
               SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigDetails.optString("SAML_AUTH_CLASS", null));
               boolean status = samlAuthClass.storeSAMLLogo(idpLogoName, file);
               if (status) {
                  samlConfigDetails.put("IDP_PROVIDER_LOGO_PATH", "images/saml_logos/" + idpLogoName);
               }
            }
         }

         boolean isSAMLConfigured = true;
         String errorMsg = SAMLIDPAuthHandler.validateSAMLConfigParams(samlConfigDetails);
         if (errorMsg == null) {
            isSAMLConfigured = SAMLIDPAuthHandler.saveSAMLIDPSettings(samlConfigDetails);
            if (isSAMLConfigured) {
               message = "ads.common.text.saml_saved_success";
               messageType = "success";
               CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "isSSOEnabled", String.valueOf(true));
               CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "FORCE_SAML_LOGIN", forceSAMLLogin);
               if (!StrUtil.isEmpty(customServerUrl)) {
                  CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "SAML_CUSTOM_URL", customServerUrl);
               }
            }

            SAMLIDPAuthHandler.setSAMLStatus(true);
            SAMLIDPAuthHandler.addMETrackEntry(providerName);
         } else {
            message = errorMsg;
            messageType = "failed";
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, ":: Exception in saveSAMLConfig :: " + var24.getMessage(), (Throwable)var24);
         message = ADSErrorHandler.getErrorObject(var24.getMessage()).has("STATUS_MESSAGE")
            ? ADSErrorHandler.getErrorObject(var24.getMessage()).optString("STATUS_MESSAGE", null)
            : var24.getMessage();
         messageType = "failed";
      }

      result.put("samlMessage", message);
      result.put("samlMessageType", messageType);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String updateSAMLSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      String status = "failed";
      String messageType = "success";
      JSONObject result = new JSONObject();

      try {
         boolean isSamlEnabled = Boolean.parseBoolean(request.getParameter("IS_SSO_ENABLED"));
         SAMLIDPAuthHandler.setSAMLStatus(isSamlEnabled);
         SAMLIDPAuthHandler.addMETrackEntry(null);
         status = "ads.common.text.success_update";
         messageType = "success";
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in updateSAMLSettings :: " + var7.getMessage(), (Throwable)var7);
         status = var7.getMessage();
         messageType = "failed";
      }

      result.put("samlMessage", status);
      result.put("samlMessageType", messageType);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String downloadSPMetadata(HttpServletRequest request, HttpServletResponse response) {
      try {
         String urlConfigId = request.getParameter("URL_CONFIG_ID");
         SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(
            CommonUtil.getProductParamValue("SAML_IMPL_CLASS", "com.manageengine.ads.fw.sso.ADSSAMLImpl")
         );
         String accessURL = samlAuthClass.getProductAccessUrl();
         String samlAssertionEncrypted = request.getParameter("SAML_ASSERTION_ENCRYPTED");
         JSONObject spMetadata = new JSONObject();
         if ("true".equals(samlAssertionEncrypted)) {
            spMetadata.put("REQUIRE_ASSERTION_ENC_KEYINFO", true);
            spMetadata.put("SP_ENC_PUBLIC_KEY", SAMLIDPAuthHandler.getEncPublicKeyInfo(urlConfigId));
         }

         SAMLIDPAuthHandler.downloadSPMetadata(urlConfigId, accessURL, response, spMetadata);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in downloadSPMetadata :: " + var8.getMessage(), (Throwable)var8);
      }

      return null;
   }

   public String downloadSPX509Cert(HttpServletRequest request, HttpServletResponse response) {
      try {
         String shaMethod = request.getParameter("SHA_METHOD") != null ? request.getParameter("SHA_METHOD") : "SHA256";
         SAMLIDPAuthHandler.downloadSPX509Cert(shaMethod, response);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in downloadSPX509Cert :: " + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public String downloadEncSelfSignedCert(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         SAMLIDPAuthHandler.downloadEncSelfSignedCert(response);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in downloadEncSelfSignedCert :: " + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public String regenerateSPX509Cert(HttpServletRequest request, HttpServletResponse response) {
      SAMLIDPAuthHandler.regenerateSAMLSPCert(request, response);
      return null;
   }

   public String validateCACert(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
      JSONObject fileJson = requestParams.has("REQUEST_ITEMS")
         ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "uploadCASignedCert")
         : FileUtil.getFileFromRequest(request, "uploadCASignedCert");
      return this.validateCACert(request, response, requestParams, fileJson);
   }

   public String validateCACert(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject fileJson) {
      String requestType = requestParams.optString("samlCAUploadtype");
      File certFile = (File)fileJson.opt("FILE");
      if ("PUBLIC_KEY".equalsIgnoreCase(requestType)) {
         SAMLIDPAuthHandler.validateCAPublicKey(response, certFile);
      } else if ("PRIVATE_KEY".equalsIgnoreCase(requestType)) {
         SAMLIDPAuthHandler.validateCAPrivateKey(response, certFile);
      }

      return null;
   }
}
