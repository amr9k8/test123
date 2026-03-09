package com.manageengine.adssp.client.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.authenticators.userenumeration.SQAAuthenticator;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.sso.NTLMHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CaptchaUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogonSettingsServlet {
   private static final Logger LOGGER = Logger.getLogger(LogonSettingsServlet.class.getName());
   private static volatile LogonSettingsServlet instance = null;

   public static LogonSettingsServlet getInstance() {
      if (instance == null) {
         synchronized (LogonSettingsServlet.class) {
            if (instance == null) {
               instance = new LogonSettingsServlet();
            }
         }
      }

      return instance;
   }

   public void getLogonSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject formElements = new JSONObject(
            "{hideAdminDiv:false,IP_RESTRICT_CHECKED:false,SingleSignOn:false, showDomainBox:false, selectDomainOption:false, SHOW_CAPTCHA_LOGIN_PAGE:false, SHOW_CAPTCHA_RUL_PAGE:false,HIDE_DU_HELP:false,HIDE_MACCESS_BUTTON:false,otherLoginAttributes:false,audioCaptcha:false,PREVENT_USERNAME_ENUMERATION:false,IS_SQA_CONFIGURED_FOR_ENUMERATION:true,IS_MAIL_CONFIGURED_FOR_ENUMERATION:false}"
         );
         Iterator it = formElements.keys();
         ArrayList<String> formElementsList = new ArrayList<>();

         while (it.hasNext()) {
            formElementsList.add((String)it.next());
         }

         JSONObject formObjects = new JSONObject();
         Criteria elementsCrit = new Criteria(Column.getColumn("SystemParams", "PARAM_NAME"), formElementsList.toArray(), 8);
         DataObject formDataObj = DBUtil.getDataObject("SystemParams", elementsCrit, new SSPPersistenceBean[0]);

         for (String formElement : formElementsList) {
            Criteria criteria = new Criteria(Column.getColumn("SystemParams", "PARAM_NAME"), formElement, 0);
            Row formRow = formDataObj.getRow("SystemParams", criteria);
            String formValue = formRow != null ? (String)formRow.get("PARAM_VALUE") : formElements.optString(formElement, null);
            formObjects.put(formElement, Boolean.parseBoolean(formValue));
         }

         JSONObject ipRestrictionDetail = IPRestrictionHandler.getSettings();
         JSONObject ipAddress = new JSONObject(ipRestrictionDetail.optString("IP_ADDRESS", null));
         JSONArray uniqueAddresses = ipAddress.getJSONArray("uniqueAddress");
         JSONArray ipRanges = ipAddress.getJSONArray("ipRange");
         ipRestrictionDetail.put("ipRange", ipRanges);
         ipRestrictionDetail.put("uniqueAddress", uniqueAddresses);
         Properties productDetails = LicenseUtil.getProductDetails();
         if (productDetails.containsKey("product.rebranding_enabled") && Boolean.parseBoolean((String)productDetails.get("product.rebranding_enabled"))) {
            ipRestrictionDetail.put("COMPONENT_NAME", productDetails.get("product.rebranding_name"));
         }

         if (ADSSPRoleHandler.isDefaultAdmin()) {
            responseObj.put("IP_RESTRICT_DETAILS", ipRestrictionDetail);
         }

         JSONObject mobileSettings = MobileUtil.getMobileAppSettings();
         formObjects.put("MOBILE_SHOW_DOMAIN_LIST", mobileSettings.get("MOBILE_SHOW_DOMAIN_LIST"));
         formObjects.put("MOBILE_SELECT_DOMAIN_OPTION", mobileSettings.get("MOBILE_SELECT_DOMAIN_OPTION"));
         JSONObject userDisclaimerDetails = ADSSPPersUtil.getUserDisclaimerSettings();
         formObjects.put("ENABLE_USER_DISCLAIMER", userDisclaimerDetails.getBoolean("USER_DISCLAIMER_ENABLE_STATUS"));
         responseObj.put("USER_DISCLAIMER_DETAILS", userDisclaimerDetails);
         JSONObject requestObject = new JSONObject();
         requestObject.put("LOCALE", ResourceBundleMgr.getInstance().getUserLocale(request));
         responseObj.put("SQA_DETAILS", SQAAuthenticator.getConfiguredSQADetails(requestObject, false));
         responseObj.put("FORM_ELEMENTS", formObjects);
         responseObj.put("LOGIN_ATTRIBUTES", DomainUtil.getLoginAttributeList());
         responseObj.put("DOMAIN_SHOW_STATUS", DomainUtil.getDomainShowStatus(AuthUtil.getUserCredential().getLoginId()));
         responseObj.put("CAPTCHA_DETAILS", CaptchaUtil.getLogonCaptchaSettings());
         responseObj.put("HTML_CUSTOMIZATION_ENABLED", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("CUSTOMIZED_HTML_LOGIN_ENABLED")));
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, ":: Exception in getLogonSettings :: " + var18.getMessage(), (Throwable)var18);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void setLogonSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String errorMsg = "adssp.common.text.update_failed";

      try {
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject requestFormElements = new JSONObject(requestObj.optString("FORM_ELEMENTS", null));
         JSONArray domainShowStatusList = new JSONArray(requestObj.optString("DOMAIN_SHOW_STATUS", null));
         JSONArray loginAttrList = new JSONArray(requestObj.optString("LOGIN_ATTRIBUTES", null));
         JSONObject customCaptchaDetails = new JSONObject(requestObj.optString("CAPTCHA_DETAILS", null));
         JSONArray domains = new JSONArray();

         for (int i = 0; i < domainShowStatusList.length(); i++) {
            domains.put(domainShowStatusList.optJSONObject(i).get("DOMAIN_NAME"));
         }

         if (!PrivilegeAuthorizer.isAuthorizedDomains(domains)) {
            errorMsg = "adssp.login.permission_denied_contact_admin";
            throw new Exception(errorMsg);
         }

         if ("true".equalsIgnoreCase(requestFormElements.optString("PREVENT_USERNAME_ENUMERATION"))
            && !ADSSPPersUtil.isMailConfiguredForEnumeration()
            && !ADSSPPersUtil.isSQAConfiguredForEnumeration()) {
            errorMsg = "adssp.admin.prevent_user_enumeration.configuration.sqa.update_failed";
            throw new Exception();
         }

         if (requestFormElements.getBoolean("showDomainBox")) {
            for (int i = 0; i < domainShowStatusList.length(); i++) {
               JSONObject domainShowStatus = (JSONObject)domainShowStatusList.get(i);
               DomainUtil.addUpdateLogonDomains(
                  domainShowStatus.optString("DOMAIN_NAME", null),
                  new String[]{"DISPLAY_STATUS"},
                  new int[]{domainShowStatus.getBoolean("DISPLAY_STATUS") ? 1 : 0}
               );
            }
         }

         if (requestFormElements.getBoolean("MOBILE_SHOW_DOMAIN_LIST")) {
            for (int i = 0; i < domainShowStatusList.length(); i++) {
               JSONObject domainShowStatus = (JSONObject)domainShowStatusList.get(i);
               DomainUtil.addUpdateLogonDomains(
                  domainShowStatus.optString("DOMAIN_NAME", null),
                  new String[]{"MOBILE_DISPLAY_STATUS"},
                  new int[]{domainShowStatus.getBoolean("MOBILE_DISPLAY_STATUS") ? 1 : 0}
               );
            }
         }

         JSONObject mobSettingsProp = new JSONObject();
         Boolean showDomainList = requestFormElements.getBoolean("MOBILE_SHOW_DOMAIN_LIST");
         mobSettingsProp.put("MOBILE_SHOW_DOMAIN_LIST", showDomainList);
         Boolean selectDomainOption = requestFormElements.getBoolean("MOBILE_SELECT_DOMAIN_OPTION");
         mobSettingsProp.put("MOBILE_SELECT_DOMAIN_OPTION", selectDomainOption);
         MobileUtil.updateMobileAppSettings(mobSettingsProp, null);
         DomainUtil.setLoginAttributeList(loginAttrList);
         if (requestFormElements.getBoolean("SHOW_CAPTCHA_RUL_PAGE") || requestFormElements.getBoolean("SHOW_CAPTCHA_LOGIN_PAGE")) {
            Boolean isCustomCaptchaEnabled = customCaptchaDetails.getBoolean("IS_ENABLED");
            int maxLogin = isCustomCaptchaEnabled ? customCaptchaDetails.getInt("MAX_INVALID_LOGIN") : 0;
            int resetTime = isCustomCaptchaEnabled ? customCaptchaDetails.getInt("TIME_TO_RESET") : 0;
            CaptchaUtil.updateLogonCaptchaSettings(isCustomCaptchaEnabled, maxLogin, resetTime);
         }

         if (requestFormElements.has("ENABLE_USER_DISCLAIMER")) {
            ADSSPPersUtil.updateUDEnableSettings(requestFormElements.optString("ENABLE_USER_DISCLAIMER", null));
         }

         JSONObject formElements = new JSONObject(
            "{hideAdminDiv:false,IP_RESTRICT_CHECKED:false,SingleSignOn:false, showDomainBox:true, selectDomainOption:true, SHOW_CAPTCHA_LOGIN_PAGE:true, SHOW_CAPTCHA_RUL_PAGE:true,HIDE_DU_HELP:true,HIDE_MACCESS_BUTTON:true,otherLoginAttributes:false,audioCaptcha:true,PREVENT_USERNAME_ENUMERATION:false}"
         );
         Iterator it = formElements.keys();
         ArrayList<String> formElementsList = new ArrayList<>();

         while (it.hasNext()) {
            formElementsList.add((String)it.next());
         }

         Criteria elementsCrit = new Criteria(Column.getColumn("SystemParams", "PARAM_NAME"), formElementsList.toArray(), 8);
         DataObject formDataObj = CommonUtil.getPersistence(new boolean[0]).get("SystemParams", elementsCrit);

         for (String formElement : formElementsList) {
            if (!formElement.equalsIgnoreCase("IP_RESTRICT_CHECKED") || ADSSPRoleHandler.isDefaultAdmin()) {
               Criteria criteria = new Criteria(Column.getColumn("SystemParams", "PARAM_NAME"), formElement, 0);
               Row formRow = formDataObj.getRow("SystemParams", criteria);
               if (formRow != null) {
                  formRow.set("PARAM_VALUE", requestFormElements.optString(formElement, null));
                  formDataObj.updateRow(formRow);
               } else {
                  Row symParamRow = new Row("SystemParams");
                  symParamRow.set("PARAM_NAME", formElement);
                  symParamRow.set("PARAM_VALUE", requestFormElements.optString(formElement, null));
                  formDataObj.addRow(symParamRow);
               }
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(formDataObj);
         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var24) {
         responseObj.put("eSTATUS", errorMsg);
         LOGGER.log(Level.SEVERE, ":: Exception in setLogonSettings :: " + var24.getMessage(), (Throwable)var24);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getSSOSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String sso = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         responseObj.put("isHideAdmin", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("hideAdminDiv")));
         responseObj.put("SINGLE_SIGN_ON", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("SingleSignOn")));
         responseObj.put("SSO_AUTH_TYPE", sso != null ? ADSSPPersUtil.getSyMParameter("SSOAuthType") : "SAML");
         responseObj.put("IS_SSL_ENABLED", AccessURLHandler.isHttpsEnabled());
         JSONArray domainsList = DomainUtil.getDomainShowStatus(AuthUtil.getUserCredential().getLoginId());
         NTLMHandler.getNTLMSSOSettings(domainsList);
         responseObj.put("IS_JESPA_EXISTS", NTLMHandler.isJespaJarExist());
         responseObj.put("NTLM_SSO_PROPS", domainsList);
         String caSignedCertificate = "";
         JSONObject samlConfigDetails = new JSONObject();
         JSONObject samlSSOProps = SAMLIDPAuthHandler.getSAMLSSOProperties();
         JSONObject samlIDPConfig = SAMLIDPAuthHandler.parseSAMLIDPConfiguration(samlSSOProps, false);
         samlConfigDetails.put("SAML_IDP_CONFIG", samlIDPConfig);
         samlConfigDetails.put("SAML_SP_CONFIG", SAMLIDPAuthHandler.getSPDetails(samlSSOProps));
         samlConfigDetails.put("SAML_IDP_LIST", SAMLIDPAuthHandler.getSAMLIdpAuthenticators());
         samlConfigDetails.put("IS_SAML_CONFIGURED", SAMLIDPAuthHandler.getSAMLConfigurations("LOGIN_AUTH").length() > 0);
         JSONObject accessUrlProps = AccessURLHandler.getAccessURLProperties();
         samlConfigDetails.put("ACCESS_URL_PROPS", accessUrlProps);
         samlConfigDetails.put("SAML_CERT_DETAILS", SAMLIDPAuthHandler.getSAMLCertificateDetails(samlSSOProps));
         responseObj.put("SAML_SSO_PROPS", samlConfigDetails);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception in getSSOSettings :: " + var11.getMessage(), (Throwable)var11);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void updateSSOAuth(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         Boolean isSSOEnabled = Boolean.parseBoolean(request.getParameter("IS_SSO_ENABLED"));
         String ssoAuthType = request.getParameter("SSO_AUTH_TYPE");
         ADSSPPersUtil.updateSyMParameter("SSOAuthType", isSSOEnabled ? ssoAuthType : "NTLM");
         ADSSPPersUtil.updateSyMParameter("SingleSignOn", String.valueOf(isSSOEnabled));
         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var6) {
         responseObj.put("eSTATUS", "adssp.common.text.update_failed");
         LOGGER.log(Level.SEVERE, ":: Exception in updateSSOAuth :: " + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void changeNTLMStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.common.error.not_authorized.title");
         }

         Boolean isEnabled = Boolean.parseBoolean(request.getParameter("IS_ENABLED"));
         NTLMHandler.setDomainStatus(domainName, isEnabled);
         JSONArray domainsList = DomainUtil.getDomainShowStatus(AuthUtil.getUserCredential().getLoginId());
         NTLMHandler.getNTLMSSOSettings(domainsList);
         responseObj.put("NTLM_SSO_PROPS", domainsList);
         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (ADSSPException var7) {
         LOGGER.log(Level.SEVERE, "Exception in changeNTLMStatus :: " + var7.getMessage(), (Throwable)var7);
         responseObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         responseObj.put("eSTATUS", var8.getMessage());
         LOGGER.log(Level.SEVERE, ":: Exception in changeNTLMStatus :: " + var8.getMessage(), (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void saveNTLMSSOConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);

      try {
         if (NTLMHandler.isJespaJarExist()) {
            JSONObject ntlmSSOProps = new JSONObject(request.getParameter("NTLM_SSO_PROPS"));
            if (!PrivilegeAuthorizer.isAuthorizedDomain(ntlmSSOProps.optString("DOMAIN_NAME"))) {
               throw new ADSSPException("adssp.common.error.not_authorized.title");
            }

            NTLMHandler.setSSOProps(ntlmSSOProps);
            ADSSPPersUtil.updateSyMParameter("SingleSignOn", "true");
            ADSSPPersUtil.updateSyMParameter("SSOAuthType", "NTLM");
            JSONArray domainsList = DomainUtil.getDomainShowStatus(AuthUtil.getUserCredential().getLoginId());
            NTLMHandler.getNTLMSSOSettings(domainsList);
            responseObj.put("NTLM_SSO_PROPS", domainsList);
            responseObj.put("sSTATUS", "adssp.common.text.success_update");
         } else {
            responseObj.put("eSTATUS", "JESPA jar not found");
         }
      } catch (ADSSPException var7) {
         LOGGER.log(Level.SEVERE, "Exception in saveNTLMSSOConfig :: " + var7.getMessage(), (Throwable)var7);
         responseObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         String eMessage = rb.getString(var8.getMessage());
         if (eMessage.equalsIgnoreCase(var8.getMessage())) {
            eMessage = "adssp.common.text.update_failed";
         } else if ("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong".equalsIgnoreCase(var8.getMessage())) {
            eMessage = "adssp.common.admin.error.domain_service_acc_expired";
         } else {
            eMessage = var8.getMessage();
         }

         responseObj.put("eSTATUS", eMessage);
         LOGGER.log(Level.SEVERE, ":: Exception in saveNTLMSSOConfig :: " + var8.getMessage(), (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void saveSAMLSSOConfig(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      JSONObject samlIDPConfigDetails = new JSONObject();
      String message = "";

      try {
         if (AccessURLHandler.isHttpsEnabled()) {
            if (!StringUtil.isEmpty(request.getParameter("SAML_IDP_CONFIG"))) {
               File uploadMetadataFile = ClientUtil.getFileFromRequest(request, "uploadMetadataFile");
               MFAConfigurationHandler.prePopulateDataFromRequest(request, samlIDPConfigDetails, responseObj, uploadMetadataFile);
            }

            boolean result = false;
            String idpLogoName = null;
            String idpLogoPath = "images/logos/saml_idp/";
            File idpLogoFile = ClientUtil.getFileFromRequest(request, "logoimage");
            if (idpLogoFile != null) {
               idpLogoName = ClientUtil.getUploadedFileName(request, "logoimage");
            }

            if (!StringUtil.isEmpty(idpLogoName)) {
               if (!ClusterUtil.isFileUpdateAllowed()) {
                  responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
                  com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
                  return;
               }

               try {
                  String serverHome = System.getProperty("user.dir");
                  String directory = new String(
                     serverHome
                        + File.separator
                        + ".."
                        + File.separator
                        + "webapps"
                        + File.separator
                        + "adssp"
                        + File.separator
                        + "images"
                        + File.separator
                        + "logos"
                        + File.separator
                        + "saml_idp"
                  );
                  idpLogoPath = FileUtil.storeFile(idpLogoFile, directory, idpLogoName, WHITE_LISTED_FILE_PATHS.LOGON_SETTINGS);
               } catch (Exception var12) {
                  LOGGER.log(Level.SEVERE, ":: Exception in saveSAMLSSOConfig :: " + var12.getMessage(), (Throwable)var12);
               }

               samlIDPConfigDetails.put("IDP_PROVIDER_LOGO_PATH", "images/logos/saml_idp");
               samlIDPConfigDetails.put("IDP_PROVIDER_LOGO_NAME", idpLogoName);
            }

            samlIDPConfigDetails.put("SAML_AUTH_CLASS", "com.adventnet.sym.adsm.common.webclient.api.SSPSAMLApi");
            samlIDPConfigDetails.put("IS_RELAY_STATE_MAND", "true");
            samlIDPConfigDetails.put("SAML_REQ_BINDING", "GET");
            result = SAMLIDPAuthHandler.saveSAMLIDPSettings(samlIDPConfigDetails);
            if (result) {
               ADSSPPersUtil.updateSyMParameter("SSOAuthType", "SAML");
               ADSSPPersUtil.updateSyMParameter("SingleSignOn", "true");
               responseObj.put("sSTATUS", "adssp.common.text.success_update");
            } else {
               responseObj.put("eSTATUS", "adssp.common.text.update_failed");
            }
         } else {
            responseObj.put("eSTATUS", "adssp.configuration.mfa.saml_https_enabled");
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in saveSAMLSSOConfig :: " + var13.getMessage(), (Throwable)var13);
         JSONObject errorObj = !StringUtil.isEmpty(var13.getMessage()) ? ADSErrorHandler.getErrorObject(var13.getMessage()) : null;
         if (!responseObj.has("eSTATUS")) {
            message = errorObj != null && errorObj.has("STATUS_MESSAGE") ? errorObj.optString("STATUS_MESSAGE") : "ads.common.text.unexpected_error";
            responseObj.put("eSTATUS", message);
         }
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
   }

   public void validateCACert(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String requestType = request.getParameter("samlCAUploadtype");
      File certFile = ClientUtil.getFileFromRequest(request, "uploadCASignedCert");
      if ("PUBLIC_KEY".equalsIgnoreCase(requestType)) {
         SAMLIDPAuthHandler.validateCAPublicKey(response, certFile);
      } else if ("PRIVATE_KEY".equalsIgnoreCase(requestType)) {
         SAMLIDPAuthHandler.validateCAPrivateKey(response, certFile);
      }
   }

   public void downloadSPMetadata(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String accessURL = AccessURLHandler.getCustomAccessUrl();
         String urlConfigId = request.getParameter("URL_CONFIG_ID");
         String samlAssertionEncrypted = request.getParameter("SAML_ASSERTION_ENCRYPTED");
         JSONObject spMetadata = new JSONObject();
         if ("true".equals(samlAssertionEncrypted)) {
            spMetadata.put("REQUIRE_ASSERTION_ENC_KEYINFO", true);
            spMetadata.put("SP_ENC_PUBLIC_KEY", SAMLIDPAuthHandler.getEncPublicKeyInfo(urlConfigId));
         }

         SAMLIDPAuthHandler.downloadSPMetadata(urlConfigId, accessURL, response, spMetadata);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in downloadSPMetadata :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public void downloadX509Certificate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String shaMethod = request.getParameter("SHA_METHOD");
         SAMLIDPAuthHandler.downloadSPX509Cert(shaMethod, response);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in downloadX509Certificate :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void downloadEncSelfSignedCert(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         SAMLIDPAuthHandler.downloadEncSelfSignedCert(response);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in downloadEncSelfSignedCert :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void getMobileSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject mobileSettings = MobileUtil.getMobileAppSettings();
         MobileUtil.getMobCustomizedSettings(mobileSettings, request);
         responseObj.put("MOBILE_SETTINGS", mobileSettings);
         JSONObject prop = AccessURLHandler.getAccessURLProperties();
         responseObj.put("IS_HTTPS", "https".equalsIgnoreCase(prop.getString("PROTOCOL")));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in getMobileSettings :: " + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void resetMobileSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         MobileUtil.resetMobileSettings(responseObj);
         JSONObject mobileSettings = MobileUtil.getMobileAppSettings();
         MobileUtil.getMobCustomizedSettings(mobileSettings, request);
         responseObj.put("MOBILE_SETTINGS", mobileSettings);
         JSONObject prop = AccessURLHandler.getAccessURLProperties();
         responseObj.put("IS_HTTPS", "https".equalsIgnoreCase(prop.getString("PROTOCOL")));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in resetMobileSettings :: " + var6.getMessage(), (Throwable)var6);
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
   }

   public void setMobileSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject mobileSettings = new JSONObject(request.getParameter("MOBILE_SETTINGS"));
         JSONArray homeViewProps = new JSONArray(mobileSettings.optString("HOME_VIEW_PROPERTIES", null));
         PersonalizeHandler.validateMobileHomeViewProps(homeViewProps);
         JSONObject mobSettingsProp = new JSONObject();
         String mobLogoName = null;
         String mobLogoExt = null;
         String mobLogoPath = null;
         File mobLogoFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         if (mobLogoFile != null) {
            mobLogoName = ClientUtil.getUploadedFileName(request, "UPLOADED_FILE");
            mobLogoExt = FilenameUtils.getExtension(mobLogoName);
            mobLogoName = "customMobLogo." + mobLogoExt;
         }

         if (mobLogoName != null && !mobLogoName.equals("")) {
            if (!ClusterUtil.isFileUpdateAllowed()) {
               responseObj.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
               CommonUtil.setResponseJSON(response, responseObj.toString());
               return;
            }

            try {
               String serverHome = System.getProperty("user.dir");
               String directory = new String(
                  serverHome
                     + File.separator
                     + ".."
                     + File.separator
                     + "webapps"
                     + File.separator
                     + "adssp"
                     + File.separator
                     + "images"
                     + File.separator
                     + "logos"
                     + File.separator
                     + "mobile"
                     + File.separator
               );
               mobLogoPath = FileUtil.storeFile(mobLogoFile, directory, mobLogoName, WHITE_LISTED_FILE_PATHS.LOGON_SETTINGS);
               mobSettingsProp.put("MOBILE_LOGO", "images/logos/mobile/" + mobLogoName);
            } catch (Exception var16) {
               throw new Exception();
            }
         }

         for (int i = 0; i < homeViewProps.length(); i++) {
            JSONObject homeViewProp = (JSONObject)homeViewProps.get(i);
            homeViewProp.put("ENABLED_STATUS", homeViewProp.optString("IS_ENABLED", null));
         }

         mobSettingsProp.put("HOME_VIEW_PROPERTIES", homeViewProps.toString());

         for (int i = 0; i < MobileUtil.mobFormElements.length; i++) {
            String formId = MobileUtil.mobFormElements[i];
            Boolean formValue = mobileSettings.getBoolean(formId);
            if (formValue == null) {
               formValue = false;
            }

            mobSettingsProp.put(formId, formValue);
         }

         Integer mobileAccessibility = 0;
         mobileAccessibility = mobileAccessibility + (mobileSettings.getBoolean("IS_MOB_BRWSE_RESTRICTED") ? 1 : 0);
         mobileAccessibility = mobileAccessibility + (mobileSettings.getBoolean("IS_MOB_APP_RESTRICTED") ? 2 : 0);
         mobSettingsProp.put("RESTRICT_MOBILE_ACCESS", mobileAccessibility);
         JSONObject prop = AccessURLHandler.getAccessURLProperties();
         if ("https".equalsIgnoreCase(prop.getString("PROTOCOL"))) {
            Boolean forceSSLPinning = mobileSettings.getBoolean("FORCE_SSL_PINNING");
            mobSettingsProp.put("FORCE_SSL_PINNING", forceSSLPinning);
         }

         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         Locale locale = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
         ADSResourceBundle mobI18N = com.manageengine.ads.fw.i18n.I18N.getInstance().getBundle(locale, "MOBILE");
         MobileUtil.updateMobileAppSettings(mobSettingsProp, mobI18N);
         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var17) {
         responseObj.put("eSTATUS", "adssp.common.text.update_failed");
         LOGGER.log(Level.SEVERE, ":: Exception in setMobileSettings :: " + var17.getMessage(), (Throwable)var17);
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
   }

   public void previewMobLogo(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String messageType = "success";

      try {
         String mobLogoName = "tempMobPreview.jpeg";
         String mobLogoPath = null;
         File mobLogoFile = ClientUtil.getFileFromRequest(request, "UPLOADED_FILE");
         if (mobLogoFile != null) {
            String allowedFiles = "jpg,jpeg,bmp,png,gif";
            String previewImgName = ClientUtil.getUploadedFileName(request, "UPLOADED_FILE");
            if (previewImgName != null && !previewImgName.isEmpty() && previewImgName.lastIndexOf(".") > 0) {
               String ext = previewImgName.substring(previewImgName.lastIndexOf(".") + 1, previewImgName.length());
               if (!ext.isEmpty() && !allowedFiles.contains(ext.toLowerCase())) {
                  messageType = "error";
               }
            }

            long allowedSize = 1048576L;
            int allowedMBSize = 2;
            int logoHeight = 400;
            int logoWidth = 1000;
            JSONObject imageProps = ImageUtil.getImageDimension(mobLogoFile);
            int imageWidth = imageProps.getInt("ImageWidth");
            int imageHeight = imageProps.getInt("ImageHeight");
            if (imageHeight > logoHeight || imageWidth > logoWidth || mobLogoFile.length() / allowedSize > allowedMBSize) {
               messageType = "error";
               throw new Exception("invalid logo file");
            }

            String directory = FileUtil.WEBAPP_HOME + File.separator + "temp" + File.separator;
            mobLogoPath = FileUtil.storeFile(mobLogoFile, directory, mobLogoName, WHITE_LISTED_FILE_PATHS.LOGON_SETTINGS);
         }

         String contextPath = "";
         if (request.getContextPath() != null) {
            contextPath = request.getContextPath();
         }

         String uuid = UUID.randomUUID().toString();
         responseObj.put("MOB_LOGO_PATH", contextPath + "/temp/tempMobPreview.jpeg?id=" + uuid);
         responseObj.put("sSTATUS", messageType);
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, ":: Exception in previewMobLogo :: " + var19.getMessage(), (Throwable)var19);
         responseObj.put("eSTATUS", messageType);
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponsePlainText(request, response, responseObj);
   }

   public void setIPRestrictionSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject ipDetails = new JSONObject(!StringUtil.isEmpty(request.getParameter("ipDetails")) ? request.getParameter("ipDetails") : "{}");
      if (ADSSPRoleHandler.isDefaultAdmin()) {
         String saveSettingsResponse = "";
         ipDetails.put("IS_ENABLED", false);
         JSONObject saveSettingsStatus = IPRestrictionHandler.saveSettings(ipDetails);
         if (!StringUtil.isEmpty(saveSettingsStatus.optString("eSTATUS"))) {
            saveSettingsResponse = saveSettingsStatus.toString();
         } else {
            JSONObject responseJson = new JSONObject();
            responseJson.put("eSTATUS", "");
            responseJson.put("sSTATUS", "ads.admin.logonsettings.message.success");
            saveSettingsResponse = responseJson.toString();
         }

         JSONObject ipRestrictionDetail = IPRestrictionHandler.getSettings();
         String addressStr = ipRestrictionDetail.optString("IP_ADDRESS", null);
         if ("".equals(addressStr) || "{\"ipRange\":[],\"uniqueAddress\":[]}".equals(addressStr)) {
            ADSSPPersUtil.updateSyMParameter("IP_RESTRICT_CHECKED", "false");
         }

         CommonUtil.setResponseJSON(response, saveSettingsResponse);
      } else {
         JSONObject errorMsg = new JSONObject();
         errorMsg.put("eSTATUS", "ads.admin.privilege.restriction_err_msg");
         CommonUtil.setResponseJSON(response, errorMsg.toString());
      }
   }

   public void setUserDisclaimerSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject userDisclaimerDetails = new JSONObject(request.getParameter("USER_DISCLAIMER_DETAILS"));
         JSONObject keyData = new JSONObject(
            "{'USER_DISCLAIMER_TITLE':'adssp.admin.general.disclaimer.customize.disclaimer_title','USER_DISCLAIMER_CONTENT':'adssp.admin.general.disclaimer.customize.disclaimer_content','USER_DISCLAIMER_CHKBOX_CONTENT':'adssp.admin.general.disclaimer.customize.agree_checkbox_content'}"
         );
         Iterator it = keyData.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            if (rb.getString(keyData.optString(key, null)).equals(userDisclaimerDetails.optString(key, null))) {
               userDisclaimerDetails.put(key, keyData.optString(key, null));
            }
         }

         ADSSPPersUtil.updateUserDisclaimerSettings(userDisclaimerDetails);
         responseObj.put("sSTATUS", "adssp.admin.userDisclaimer.successfully_saved_UD_settings");
      } catch (Exception var9) {
         responseObj.put("eSTATUS", "adssp.admin.userDisclaimer.cannot_save_UD_settings");
         LOGGER.log(Level.SEVERE, ":: Exception in setUserDisclaimerSettings :: " + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void resetAllDisclaimerStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         UserUtil.resetAllUserDisclaimerStatus();
         responseObj.put("sSTATUS", "adssp.admin.userDisclaimer.successfully_reseted_UD_status");
      } catch (Exception var5) {
         responseObj.put("eSTATUS", "adssp.admin.userDisclaimer.cannot_reset_UD_status");
         LOGGER.log(Level.SEVERE, ":: Exception in resetAllDisclaimerStatus :: " + var5.getMessage(), (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void enableDisableHtmlCustomize(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         String htmlCustomizationEnabled = request.getParameter("HTML_CUSTOMIZATION_ENABLED");
         ADSSPPersUtil.updateSyMParameter("CUSTOMIZED_HTML_LOGIN_ENABLED", htmlCustomizationEnabled);
         statusJSON.put("sSTATUS", "adssp.admin.logon_settgs.general.customize_login.html_customize_status_changed");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in enableDisableHtmlCustomize :: " + var5.getMessage(), (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, statusJSON.toString());
   }

   public void regenerateSAMLSPCert(HttpServletRequest request, HttpServletResponse response) throws Exception {
      SAMLIDPAuthHandler.regenerateSAMLSPCert(request, response);
   }

   public void saveUserEnumerationSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJSON = new JSONObject();

      try {
         boolean isSqaEnabled = Boolean.parseBoolean(request.getParameter("IS_SQA_CONFIGURED_FOR_ENUMERATION"));
         boolean isMailAuthEnabled = Boolean.parseBoolean(request.getParameter("IS_MAIL_CONFIGURED_FOR_ENUMERATION"));
         boolean isUserEnumerationEnabled = false;
         boolean isUserEnumerationParamPresent = false;
         if (request.getParameter("PREVENT_USERNAME_ENUMERATION") != null) {
            isUserEnumerationParamPresent = true;
            isUserEnumerationEnabled = Boolean.parseBoolean(request.getParameter("PREVENT_USERNAME_ENUMERATION"));
         }

         if (!isMailAuthEnabled && !isSqaEnabled && (isUserEnumerationParamPresent ? isUserEnumerationEnabled : ADSSPPersUtil.isUserEnumerationEnabled())) {
            throw new Exception("adssp.admin.prevent_user_enumeration.configuration.sqa.update_failed");
         }

         ADSSPPersUtil.updateSyMParameter("IS_SQA_CONFIGURED_FOR_ENUMERATION", String.valueOf(isSqaEnabled));
         ADSSPPersUtil.updateSyMParameter("IS_MAIL_CONFIGURED_FOR_ENUMERATION", String.valueOf(isMailAuthEnabled));
         if (isUserEnumerationParamPresent) {
            ADSSPPersUtil.updateSyMParameter("PREVENT_USERNAME_ENUMERATION", String.valueOf(isUserEnumerationEnabled));
         }

         String delQId = request.getParameter("DELETED_QID");
         String modQList = request.getParameter("MODIFIED_QLIST");
         JSONArray deletedQIds = delQId != null ? new JSONArray(StringUtil.decodeURIComponent(delQId)) : new JSONArray();
         JSONArray modifiedQList = modQList != null ? new JSONArray(StringUtil.decodeURIComponent(modQList)) : new JSONArray();
         deletedQIds = modifiedQList.length() == 0 ? new JSONArray() : deletedQIds;
         List<Integer> deleteQnIdList = new ArrayList<>();

         for (int i = 0; i < deletedQIds.length(); i++) {
            deleteQnIdList.add((Integer)deletedQIds.get(i));
         }

         for (int i = 0; i < modifiedQList.length(); i++) {
            JSONObject obj = modifiedQList.getJSONObject(i);
            Integer qId = obj.optInt("QID");
            String qText = obj.optString("QTEXT", null);
            if (deleteQnIdList.contains(qId) || StringUtil.isEmpty(qText)) {
               throw new Exception("adssp.request.invalid.param.error");
            }
         }

         if (modifiedQList.length() < 2 && SQAAuthenticator.getQuestionsCount() - deletedQIds.length() < 2L) {
            ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);
            String errorMsg = rb.getString("adssp_config.sqa.minimum_text1") + " 2 " + rb.getString("adssp_config.sqa.minimum_text2");
            throw new Exception(errorMsg);
         }

         for (int ix = 0; ix < modifiedQList.length(); ix++) {
            JSONObject obj = modifiedQList.getJSONObject(ix);
            String qId = obj.optString("QID", null);
            String qText = obj.optString("QTEXT", null);
            if (qText != null) {
               SQAAuthenticator.updateSecurityQuestion(qId, qText);
            }
         }

         for (int ixx = 0; ixx < deletedQIds.length(); ixx++) {
            SQAAuthenticator.deleteQuestion(String.valueOf(deletedQIds.get(ixx)));
         }

         statusJSON.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var21) {
         statusJSON.put("eSTATUS", var21.getMessage());
         LOGGER.log(Level.SEVERE, ":: Exception in saveUserEnumerationSettings ::" + var21.getMessage());
      } finally {
         JSONObject requestObject = new JSONObject();
         requestObject.put("LOCALE", ResourceBundleMgr.getInstance().getUserLocale(request));
         statusJSON.put("SQA_DETAILS", SQAAuthenticator.getConfiguredSQADetails(requestObject, false));
      }

      CommonUtil.setResponseJSON(response, statusJSON.toString());
   }
}
