package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLAuthnRequestBuilder.AuthnContextClass;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.securelink.SecureLinkHandler;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SAMLAuthenticator implements MultiFactAuthenticatorInterface {
   static Logger logger = Logger.getLogger(SAMLAuthenticator.class.getName());
   public static final String SAML_CERT_DETAILS = "SAML_CERT_DETAILS";
   public static final String SIGNING_CERTIFICATE = "SIGNING_CERTIFICATE";
   public static final String ENCRYPTION_CERTIFICATE = "ENCRYPTION_CERTIFICATE";
   public static final String REQ_ACS_URL = "REQ_ACS_URL";

   public static JSONObject setSAMLIDPPropsinRequest(JSONObject requestObject, String accessUrl, Long authConfigId, String relayState) {
      try {
         JSONObject samlRequestProps = SAMLIDPAuthHandler.getIDPLoginUrl(MFAConfigurationHandler.MFA_AUTH_MODE_BIT, accessUrl, authConfigId, relayState);
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
         Long loginId = mfaProps.getLong("LOGIN_ID");
         String operation = mfaClientProps.optString("OPERATION", null);
         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("REQUEST_ID", samlRequestProps.optString("IDP_SAML_REQUEST_ID", null));
         data.put("OPERATION", operation);
         Long sessExpTime = mfaProps.getLong("SESSION_EXPIRY_TIME");
         requestObject.put("SESSION_EXPIRY_TIME", sessExpTime);
         data.put("PARAMS", requestObject);
         data.put("EXPIRY_TIME", System.currentTimeMillis() + sessExpTime * 60L * 1000L);
         SAMLIDPAuthHandler.setSAMLReqProps(data);
         session.setAttribute("REQ_ACS_URL", samlRequestProps.getString("ACS_URL"));
         session.setAttribute(samlRequestProps.optString("IDP_SAML_REQUEST_ID", null), samlRequestProps.optString("ISSUER_URL", null));
         return samlRequestProps;
      } catch (Exception var12) {
         logger.log(Level.SEVERE, ":: Exception in setSAMLIDPPropsinRequest :: " + var12.getMessage(), (Throwable)var12);
         return new JSONObject();
      }
   }

   public static Boolean saveSAMLIDPProviderSettings(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.get("LOCALE"));

      try {
         JSONObject samlIDPRequestDetail = requestObject;
         JSONObject samlIDPConfigDetails = new JSONObject();
         String[] samlIDPProps = new String[]{
            "ISSUER_URL",
            "LOGIN_URL",
            "LOGOUT_URL",
            "PUBLIC_KEY",
            "AUTH_MODE_NAME",
            "AUTH_CONFIG_ID",
            "URL_CONFIG_ID",
            "IDP_AUTHENTICATOR_ID",
            "IDP_PROVIDER_LOGO",
            "IDP_PROVIDER_LOGO_NAME",
            "IDP_PROVIDER_LOGO_PATH",
            "IDP_PROVIDER_NAME",
            "UPDATE_AUTH_CONFIG_ID",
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
         int samlDPPropsLength = samlIDPProps.length;

         for (int i = 0; i < samlDPPropsLength; i++) {
            if (samlIDPRequestDetail.optString(samlIDPProps[i]).length() > 0) {
               samlIDPConfigDetails.put(samlIDPProps[i], samlIDPRequestDetail.optString(samlIDPProps[i], null));
            }
         }

         samlIDPConfigDetails.put("SAML_AUTH_CLASS", "com.adventnet.sym.adsm.common.webclient.api.SSPSAMLApi");
         samlIDPConfigDetails.put("IS_RELAY_STATE_MAND", "true");
         samlIDPConfigDetails.put("SAML_REQ_BINDING", "GET");
         if (SAMLIDPAuthHandler.saveSAMLIDPSettings(samlIDPConfigDetails)) {
            String urlConfigId = samlIDPConfigDetails.optString("URL_CONFIG_ID", null);
            JSONObject savedIDPDetails = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
            if (savedIDPDetails.has("AUTH_CONFIG_ID")) {
               MFAConfigurationHandler.setAuthConfigVsPolicyMapping(
                  MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId, savedIDPDetails.getLong("AUTH_CONFIG_ID")
               );
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } catch (Exception var10) {
         responseObject.put("eSTATUS", rb.getString("adssp.mfa.saml.certificate.invalid_certificate"));
         return false;
      }
   }

   public static void sendSAMLRequest(Long policyId, JSONObject requestObject, JSONObject responseObject) {
      try {
         Long authConfigId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId);
         String accessUrl = AccessURLHandler.getCustomAccessUrl();
         String relayState = accessUrl + "/factorAuth";
         String ua = requestObject.optString("USER_AGENT", null).toLowerCase();
         String requestUri = requestObject.optString("REQUEST_URI", null);
         if (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("") && requestUri.contains("/m")) {
            relayState = relayState + "/mSite";
         } else if (requestObject.opt("isGina") != null && requestObject.optString("isGina", null).equalsIgnoreCase("true")) {
            relayState = relayState + "/GINA";
         }

         relayState = relayState + "/MFA_AUTH";
         JSONObject samlReqProps = setSAMLIDPPropsinRequest(requestObject, accessUrl, authConfigId, relayState);
         String samlRedirectUrl = samlReqProps.optString("SAML_REDIRECT_URL", null);
         if (samlRedirectUrl.contains("http") || samlRedirectUrl.contains("https")) {
            responseObject.put("REPLACE_LOCATION", samlRedirectUrl);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in sendSAMLRequest :: " + var10.getMessage(), (Throwable)var10);
      }
   }

   public static JSONObject getLoginNameDomainName(String samlUserName) throws Exception {
      JSONObject userDetails = new JSONObject();

      try {
         boolean isMultipleAccountsMatched = false;
         Hashtable names = UserUtil.getUserNameAndDomainName(samlUserName, "");
         String loginName = (String)names.get("userName");
         String domainName = (String)names.get("domainName");
         userDetails.put("userName", loginName);
         userDetails.put("domainName", domainName);
         Properties userProp = (Properties)names.get("userProp");
         if (userProp != null) {
            isMultipleAccountsMatched = (Boolean)userProp.get("multipleAccountsMatched");
         }

         if (StringUtil.isEmpty(domainName)) {
            throw new Exception("adssp.login.common.error.no_such_account_for_choosen_domain");
         } else if (isMultipleAccountsMatched) {
            throw new Exception("adssp.login.common.error.multiple_accounts_matched");
         } else {
            return userDetails;
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in getLoginNameDomainName :: " + var7.getMessage(), (Throwable)var7);
         throw new Exception(var7.getMessage());
      }
   }

   public static String getUrlConfigId(Long authModeBit, Long authConfigId) throws Exception {
      String urlConfigId = null;

      try {
         Criteria crit = null;
         if (authConfigId != null) {
            crit = new Criteria(Column.getColumn("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID"), authConfigId, 0);
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSIAMIDPAuthConfig", crit);
         if (!dO.isEmpty()) {
            Iterator it1 = dO.getRows("ADSIAMIDPAuthConfig");

            while (it1.hasNext()) {
               Row row1 = (Row)it1.next();
               if ((authModeBit & (Long)row1.get("AUTH_MODE_BIT")) == authModeBit) {
                  urlConfigId = (String)row1.get("URL_CONFIG_ID");
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in getUrlConfigId :: " + var7.getMessage(), (Throwable)var7);
      }

      return urlConfigId;
   }

   public static void samlMFADispatch(HttpServletRequest request, HttpServletResponse response, ServletContext context) throws Exception {
      try {
         HttpSession session = request.getSession();
         JSONObject prop = AccessURLHandler.getAccessURLProperties();
         String reqProtocol = request.getHeader("X-Forwarded-Proto") != null ? request.getHeader("X-Forwarded-Proto") : request.getScheme();
         String prodProtocol = prop.optString("PROTOCOL", null);
         JSONObject mfaProps = (JSONObject)request.getSession().getAttribute("MFA_PROPS");
         String operation = "Reset";
         String contextPath = request.getContextPath();
         String ua = request.getHeader("User-Agent").toLowerCase();
         String relayState = (String)request.getSession().getAttribute("SAML_RELAY_STATE");
         Boolean invalidLoginFlow = Boolean.parseBoolean((String)request.getAttribute("invalidLoginFlow"));
         boolean isNappRequest = relayState.contains("nappSaml");
         if (mfaProps == null && isNappRequest) {
            mfaProps = new JSONObject();
         }

         boolean isSAMLReqValid = checkSAMLReqValid(request);
         if ((!isSAMLReqValid && invalidLoginFlow || mfaProps == null) && !isNappRequest) {
            String forward = invalidLoginFlow
               ? "/accounts/Reset"
               : (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("") ? "/mSessionExpiry.do" : "/jsp/accounts/SessionExpire.jsp");
            request.getRequestDispatcher(request.getContextPath() + forward).forward(request, response);
            return;
         }

         if (mfaProps != null && mfaProps.optString("OPERATION").equalsIgnoreCase("UnLock")) {
            operation = "UnLock";
         }

         boolean isReqProtocolValid = reqProtocol.equalsIgnoreCase(prodProtocol);
         if (!isReqProtocolValid && !isNappRequest) {
            request.setAttribute("isPolicyUser", false);
            context.getRequestDispatcher("/errorPage.do").forward(request, response);
            return;
         }

         if (request.getAttribute("statusMessage") == null && !isNappRequest) {
            verifySamlSubject(request, response);
         }

         if (request.getAttribute("statusMessage") != null) {
            logger.log(Level.INFO, "Error while SAML MFA Authentication :: " + request.getAttribute("statusMessage"));
            String statusMessage = "adssp.login.common.error.saml_auth_failed";
            mfaProps.put("SAML_MFA_STATUS", statusMessage);
         } else {
            mfaProps.put("SAML_MFA_STATUS", "SUCCESS");
         }

         Boolean hideMobileSite = false;
         if (ADSSPPersUtil.getSyMParameter("HIDE_MOBILE_SITE") != null) {
            hideMobileSite = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("HIDE_MOBILE_SITE"));
         }

         if (mfaProps != null && "TWOFACTOR".equalsIgnoreCase(mfaProps.optString("OPERATION"))) {
            operation = "twoFactor";
         }

         String userAgentPath = "/accounts/authVerify?operation=" + operation;
         if (!MobileUtil.isUserAgentMobile(ua)
            || hideMobileSite
            || MobileUtil.isMobileSiteAccessRestricted(request.getRequestURI())
            || !relayState.contains("mSite")) {
            if ((request.getSession().getAttribute("IS_GINA") == null || !(Boolean)request.getSession().getAttribute("IS_GINA"))
               && !relayState.contains("GINA")) {
               if (isNappRequest && MobileUtil.isUserAgentMobile(ua)) {
                  if (!isSAMLReqValid || !isReqProtocolValid) {
                     String statusMessage = "adssp.login.common.error.saml_auth_failed";
                     mfaProps.put("SAML_MFA_STATUS", statusMessage);
                     logger.log(Level.INFO, "NAPP saml error. isSAMLReqValid:" + isSAMLReqValid + ";isReqProtocolValid:" + isReqProtocolValid);
                  }

                  String samlDomainName = "";
                  String samlUserName = session.getAttribute("SAML_USER_NAME") != null ? (String)session.getAttribute("SAML_USER_NAME") : "";
                  JSONObject userDetails = null;
                  Long loginId = 0L;

                  try {
                     userDetails = getLoginNameDomainName(samlUserName);
                     samlUserName = userDetails.optString("userName", "");
                     samlDomainName = userDetails.optString("domainName", "");
                     loginId = ADSSPUserHandler.getLoginId(samlUserName, samlDomainName);
                  } catch (Exception var26) {
                     logger.log(Level.INFO, "User not found ??: " + var26.getMessage());
                     String statusMessage = "adssp.login.common.error.saml_auth_failed";
                     mfaProps.put("SAML_MFA_STATUS", statusMessage);
                  }

                  String token = SendSecureLink.sha512Hex(
                     String.valueOf(loginId), String.valueOf(System.currentTimeMillis()), SendSecureLink.Generator.RandomCode.generate()
                  );
                  if (loginId != null) {
                     JSONObject secLinkParams = new JSONObject();
                     JSONObject secLinkExtras = new JSONObject();
                     secLinkExtras.put("SAML_USER_NAME", session.getAttribute("SAML_USER_NAME"));
                     secLinkExtras.put("SAML_URL_CONFIG_ID", session.getAttribute("SAML_URL_CONFIG_ID"));
                     String samlStatus = mfaProps.optString("SAML_MFA_STATUS", null);
                     secLinkExtras.put("STATUS_MESSAGE", samlStatus != null && !samlStatus.equalsIgnoreCase("SUCCESS") ? samlStatus : null);
                     secLinkExtras.put("SERVER_DOMAIN", request.getServerName());
                     secLinkParams.put("LOGIN_ID", loginId);
                     secLinkParams.put("KEY", token);
                     secLinkParams.put("OPERATION", "NAPP_SAML");
                     secLinkParams.put("PARAMS", secLinkExtras);
                     secLinkParams.put("EXPIRY", 30);
                     secLinkParams.put("EXPIRY_TIME", System.currentTimeMillis() + 300000L);
                     SecureLinkHandler.setSecureLinkParams(secLinkParams);
                  }

                  contextPath = "napp::/result?sec_response=" + token;
                  userAgentPath = "";
               }
            } else {
               userAgentPath = userAgentPath + "&isGina=true";
            }
         } else if ("TWOFACTOR".equalsIgnoreCase(mfaProps.optString("OPERATION"))) {
            userAgentPath = "/m/mMFA";
         } else {
            userAgentPath = "/m/mSelfService?operation=" + operation;
         }

         response.sendRedirect(contextPath + userAgentPath);
      } catch (Exception var27) {
         logger.log(Level.SEVERE, ":: Exception in samlMFADispatch :: " + var27.getMessage(), (Throwable)var27);
      }
   }

   public static boolean checkSAMLReqValid(HttpServletRequest request) {
      try {
         JSONObject data = new JSONObject();
         data.put("REQUEST_ID", request.getAttribute("REQUEST_ID"));
         SAMLIDPAuthHandler.getSAMLReqProps(data);
         if (!data.has("PARAMS")) {
            return false;
         } else {
            JSONObject params = new JSONObject(data.optString("PARAMS", null));
            return System.currentTimeMillis() <= Long.parseLong(data.optString("EXPIRY_TIME", null))
               || Long.parseLong(params.optString("SESSION_EXPIRY_TIME", null)) == -1L;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in checkSAMLReqValid :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static String verifySamlSubject(JSONObject userDetails, HttpSession session, JSONObject requestObject) throws Exception {
      String statusMessage = "adssp.security.saml.rp.ua.account.incorrect";

      try {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         String loginName = mfaProps.optString("DOMAIN_USER_NAME");
         String domainName = mfaProps.optString("DOMAIN_NAME");
         String samlDomainName = "";
         String samlUserName = "";
         if (userDetails != null) {
            samlUserName = userDetails.optString("userName", "");
            samlDomainName = userDetails.optString("domainName", "");
         }

         logger.log(Level.INFO, "LoginName : " + loginName);
         logger.log(Level.INFO, "SAML USER NAME : " + samlUserName);
         logger.log(Level.INFO, "DomainName : " + domainName);
         logger.log(Level.INFO, "SAML DOMAIN NAME : " + samlDomainName);
         statusMessage = (String)session.getAttribute("statusMessage");
         if ("".equals(samlUserName) || "".equals(samlDomainName)) {
            statusMessage = statusMessage != null ? statusMessage : "adssp.security.saml.rp.ua.account.no_subject_received";
         } else if (!loginName.equalsIgnoreCase(samlUserName) || !domainName.equalsIgnoreCase(samlDomainName)) {
            statusMessage = statusMessage != null ? statusMessage : "adssp.security.saml.rp.ua.account.invalid_saml_subject_recieved";
         }

         Long policyId = mfaProps.optLong("POLICY_ID");
         Long authConfigId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId);
         String authConfigName = SAMLIDPAuthHandler.getSAMLConfigurations(authConfigId)
            .optJSONObject(String.valueOf(authConfigId))
            .optString("IDP_AUTHENTICATOR");
         if (statusMessage == null) {
            String sessionUrlConfigId = (String)session.getAttribute("SAML_URL_CONFIG_ID");
            String urlConfigId = getUrlConfigId(MFAConfigurationHandler.MFA_AUTH_MODE_BIT, authConfigId);
            if (!sessionUrlConfigId.equals(urlConfigId)) {
               logger.log(Level.SEVERE, "Session url config id mismatch");
               logger.log(Level.FINE, "sessionUrlConfigId:" + sessionUrlConfigId);
               logger.log(Level.FINE, "required urlConfigId for factor auth flow:" + urlConfigId);
               statusMessage = "adssp.security.saml.rp.ua.account.session_url_config_id_mismatch";
            }
         }

         if (statusMessage != null) {
            Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID,
               authConfigName,
               statusMessage.equalsIgnoreCase("adssp.security.saml.rp.ua.account.domain_mismatch") ? 3 : (isModuleEnabled ? 2 : 6),
               statusMessage
            );
            if (statusMessage.equalsIgnoreCase("adssp.security.saml.rp.ua.account.domain_mismatch")) {
               statusMessage = "adssp.login.common.error.saml_auth_failed";
            } else if (isModuleEnabled) {
               JSONObject prop = MFAUtil.enrollBlocking(loginId, policyId, false, requestObject);
               String errorMsg = (String)prop.get("statusMsg");
               if (errorMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  statusMessage = errorMsg;
               } else {
                  statusMessage = "adssp.login.common.error.saml_auth_failed";
               }
            } else {
               statusMessage = "adssp.login.common.error.saml_auth_failed";
            }

            session.removeAttribute("SAML_USER_NAME");
            session.removeAttribute("SAML_DOMAIN_NAME");
         } else {
            MFAAudit.addMFAAccessAuthenticatorAudit(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, authConfigName, 1, "adssp.common.text.success");
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, " Exception " + var16);
      }

      return statusMessage;
   }

   public static void verifySamlSubject(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      String token = requestObject.optString("SAML_RESPONSE");
      JSONObject secureLinkParams = SecureLinkHandler.getSecureLinkParams(token, "NAPP_SAML");
      JSONObject userDetails = null;
      if (secureLinkParams.has("PARAMS")) {
         JSONObject secureLinkExtras = new JSONObject(secureLinkParams.getString("PARAMS"));
         if (secureLinkExtras.has("SAML_USER_NAME")) {
            userDetails = getLoginNameDomainName(secureLinkExtras.optString("SAML_USER_NAME", ""));
            session.setAttribute("SAML_USER_NAME", secureLinkExtras.getString("SAML_USER_NAME"));
         }

         if (secureLinkExtras.has("SAML_URL_CONFIG_ID")) {
            session.setAttribute("SAML_URL_CONFIG_ID", secureLinkExtras.getString("SAML_URL_CONFIG_ID"));
         }

         if (secureLinkExtras.has("STATUS_MESSAGE")) {
            session.setAttribute("statusMessage", secureLinkExtras.getString("STATUS_MESSAGE"));
         } else if (secureLinkExtras.has("SERVER_DOMAIN")) {
            String audienceServerDomain = secureLinkExtras.getString("SERVER_DOMAIN");
            String var9 = userDetails.optString("domainName", "");
         }
      } else {
         session.setAttribute("statusMessage", "adssp.login.common.error.saml_auth_failed");
      }

      String statusMessage = verifySamlSubject(userDetails, session, requestObject);
      session.setAttribute("statusMessage", statusMessage);
      if (session.getAttribute("statusMessage") != null) {
         logger.log(Level.INFO, "Error while SAML MFA Authentication :: " + session.getAttribute("statusMessage"));
         statusMessage = "adssp.login.common.error.saml_auth_failed";
         mfaProps.put("SAML_MFA_STATUS", statusMessage);
         responseObject.put("eSTATUS", statusMessage);
      } else {
         mfaProps.put("SAML_MFA_STATUS", "SUCCESS");
      }

      if (mfaProps.getString("SAML_MFA_STATUS").equalsIgnoreCase("SUCCESS")) {
         responseObject.put("sSTATUS", "SUCCESS");
         throw new ADSSPException("VERIFICATION_SUCCESS");
      } else {
         responseObject.put("LOAD", "N/A");
      }
   }

   public static void verifySamlSubject(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();

      try {
         String samlUserName = session.getAttribute("SAML_USER_NAME") != null ? (String)session.getAttribute("SAML_USER_NAME") : "";
         JSONObject userDetails = null;

         try {
            userDetails = getLoginNameDomainName(samlUserName);
         } catch (Exception var7) {
            logger.log(Level.INFO, "Invalid User : " + var7.getMessage());
         }

         String statusMessage = "adssp.security.saml.rp.ua.account.incorrect";
         JSONObject requestObject = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         parseRequest(request, requestObject);
         statusMessage = verifySamlSubject(userDetails, session, requestObject);
         request.setAttribute("statusMessage", statusMessage);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in verifySamlSubject :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static void setSAMLIDPPropsForNapps(Long policyId, Long loginId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject samlRequestProps = getSAMLRequestPropsForNapps(policyId, loginId, mfaProps);
      session.setAttribute(samlRequestProps.getString("IDP_SAML_REQUEST_ID"), samlRequestProps.getString("ISSUER_URL"));
      responseObject.put("NAPP_SAML_PROPS", samlRequestProps);
   }

   public static void setSAMLIDPPropsForNapps(HttpServletRequest request, JSONObject response, Long loginId, Long policyId) throws Exception {
      JSONObject samlRequestProps = getSAMLRequestPropsForNapps(policyId, loginId, response);
      request.getSession().setAttribute(samlRequestProps.optString("IDP_SAML_REQUEST_ID", null), samlRequestProps.optString("ISSUER_URL", null));
      response.put("NAPP_SAML_PROPS", samlRequestProps);
   }

   private static JSONObject getSAMLRequestPropsForNapps(Long policyId, Long loginId, JSONObject response) throws Exception {
      Long authConfigId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId);
      String accessUrl = AccessURLHandler.getCustomAccessUrl();
      String relayState = accessUrl + "/factorAuth";
      relayState = relayState + "/nappSaml";
      relayState = relayState + "/MFA_AUTH";
      JSONObject samlRequestProps = SAMLIDPAuthHandler.getIDPLoginUrl(MFAConfigurationHandler.MFA_AUTH_MODE_BIT, accessUrl, authConfigId, relayState);
      JSONObject data = new JSONObject();
      data.put("LOGIN_ID", loginId);
      data.put("REQUEST_ID", samlRequestProps.getString("IDP_SAML_REQUEST_ID"));
      data.put("OPERATION", "NAPP_SAML");
      Long sessExpTime = response.getLong("SESSION_EXPIRY_TIME");
      JSONObject requestObject = new JSONObject();
      requestObject.put("SESSION_EXPIRY_TIME", sessExpTime);
      data.put("PARAMS", requestObject);
      data.put("EXPIRY_TIME", System.currentTimeMillis() + sessExpTime * 60L * 1000L);
      SAMLIDPAuthHandler.setSAMLReqProps(data);
      return samlRequestProps;
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return "TRUE";
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      if (mfaProps.has("SAML_MFA_STATUS")) {
         if (mfaProps.optString("SAML_MFA_STATUS", null).equalsIgnoreCase("SUCCESS")) {
            responseObject.put("sSTATUS", "SUCCESS");
            throw new ADSSPException("VERIFICATION_SUCCESS");
         } else {
            throw new ADSSPException(mfaProps.optString("SAML_MFA_STATUS", null));
         }
      } else {
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            if (requestObject.has("SAML_RESPONSE")) {
               verifySamlSubject(requestObject, responseObject);
            } else {
               setSAMLIDPPropsForNapps(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId(), requestObject, responseObject);
               responseObject.put("LOAD", "verify-saml");
            }
         } else {
            sendSAMLRequest(enrollmentToken.getPolicyId(), requestObject, responseObject);
            responseObject.put("LOAD", "verify-saml");
         }
      }
   }

   public static void parseRequest(HttpServletRequest request, JSONObject requestObject) {
      try {
         requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
         requestObject.put("IS_MOBILE", MobileUtil.isMobile(request));
         requestObject.put("IS_MOBILE_ACCESS", MobileUtil.isMobileAccess(request));
         requestObject.put("MOBILE_PROVIDER", MobileUtil.getMobileProvider(request));
         requestObject.put("USER_AGENT", request.getHeader("User-Agent"));
         requestObject.put("IS_MFA_SUPPORTED", MobileUtil.isMFASupportedApp(request));
         requestObject.put("NON_SUPPORTED_LIST", MobileUtil.getNonSupportedList(request));
         requestObject.put("SESSION", request.getSession());
         requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
         requestObject.put("HOST", request.getRemoteHost());
         requestObject.put("REQUEST_URI", request.getRequestURI());
         requestObject.put("APP_VERSION", request.getHeader("App-Version"));
         requestObject.put("SERVER_PORT", request.getServerPort());
         requestObject.put("REQUEST_SCHEME", request.getScheme());
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in parseRequest :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      responseObject.put("SAML_IDP_LIST", SAMLIDPAuthHandler.getSAMLIdpAuthenticators());
      Long configId = MFAConfigurationHandler.getConfigId(authId, policyId);
      JSONObject samlConfigurations;
      if (configId != null) {
         responseObject.put("CONFIG_ID", configId);
         responseObject.put("CONFIGURED_POLICIES", MFAConfigurationHandler.getPoliciesForConfig(configId, authId));
         samlConfigurations = SAMLIDPAuthHandler.getSAMLConfigurations(configId);
      } else {
         samlConfigurations = SAMLIDPAuthHandler.getSAMLConfigurations("MFA_AUTH");
         responseObject.put("CONFIGURED_POLICIES", new JSONArray());
      }

      String caSignedCertificate = "";
      JSONObject samlIDPConfigDetails = new JSONObject();
      String[] samlIDPProps = new String[]{
         "ISSUER_URL",
         "LOGIN_URL",
         "LOGOUT_URL",
         "PUBLIC_KEY",
         "AUTH_MODE_NAME",
         "AUTH_CONFIG_ID",
         "URL_CONFIG_ID",
         "UPDATE_AUTH_CONFIG_ID",
         "AUTH_MODE_BIT",
         "IDP_AUTHENTICATOR_ID",
         "IDP_AUTHENTICATOR",
         "IDP_PROVIDER_NAME",
         "IDP_PROVIDER_LOGO_NAME",
         "IDP_PROVIDER_LOGO_PATH",
         "SAML_REQUEST_SIGNED",
         "SAML_RESPONSE_SIGNED",
         "SAML_ASSERTION_SIGNED",
         "ASSERTION_SIG_ALG",
         "SAML_ASSERTION_ENCRYPTED",
         "ENCRYPTION_CERT_SELECTED",
         "SAML_AUTHN_CONTEXT",
         "CA_SIGNED_PUBLIC_KEY_FILE_NAME",
         "CA_SIGNED_PRIVATE_KEY_FILE_NAME",
         "SAML_SLO_ENABLED",
         "SAML_LOGOUT_REQ_SIGNED",
         "SAML_LOGOUT_RES_SIGNED"
      };
      JSONObject samlIDPConfigDetail = new JSONObject();
      Iterator<String> keys = samlConfigurations.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         JSONObject samlIDPConfig = samlConfigurations.getJSONObject(key);
         samlIDPConfigDetail = new JSONObject();

         for (String samlIDPProp : samlIDPProps) {
            if (samlIDPConfig.has(samlIDPProp)) {
               samlIDPConfigDetail.put(samlIDPProp, samlIDPConfig.optString(samlIDPProp, null));
            }
         }

         samlIDPConfigDetail.put(
            "SAML_AUTHN_CONTEXT", new JSONArray(samlIDPConfigDetail.optString("SAML_AUTHN_CONTEXT", "[" + AuthnContextClass.PPT.name() + "]"))
         );
         if ((MFAConfigurationHandler.MFA_AUTH_MODE_BIT & samlIDPConfigDetail.getInt("AUTH_MODE_BIT")) == MFAConfigurationHandler.MFA_AUTH_MODE_BIT) {
            caSignedCertificate = samlIDPConfig.optString("CA_SIGNED_PUBLIC_KEY");
            samlIDPConfigDetails.put(key, samlIDPConfigDetail);
            break;
         }
      }

      String urlConfigId = samlIDPConfigDetail.optString("URL_CONFIG_ID", null);
      boolean isSamlMFAConfigured = samlIDPConfigDetail.has("URL_CONFIG_ID");
      String uniqueGenVal = ProductUniqueSeqGenerator.generateUniqueIdentifier();
      responseObject.put("SAML_IDP_CONFIG", SAMLIDPAuthHandler.parseSAMLIDPConfiguration(samlIDPConfigDetail, true));
      responseObject.put("URL_CONFIG_ID_GEN", uniqueGenVal);
      JSONObject certDetails = new JSONObject();
      JSONObject signingCertDetails = new JSONObject();
      SAMLIDPUtil.getDefaultCertificateDetails(signingCertDetails, "SIGNING");
      JSONObject encryptionCertDetails = new JSONObject();
      if (samlIDPConfigDetail.optString("ENCRYPTION_CERT_SELECTED").equals("CA_SIGNED")) {
         SAMLIDPUtil.getCertificateDetails(encryptionCertDetails, caSignedCertificate);
      } else {
         SAMLIDPUtil.getDefaultCertificateDetails(encryptionCertDetails, "ENCRYPTION");
      }

      certDetails.put("SIGNING_CERTIFICATE", signingCertDetails);
      certDetails.put("ENCRYPTION_CERTIFICATE", encryptionCertDetails);
      responseObject.put("SAML_CERT_DETAILS", certDetails);
      String samlLoginPath = SAMLIDPAuthHandler.getAuthParamValue("AUTH_LOGIN_URL");
      String accessUrl = AccessURLHandler.getCustomAccessUrl();
      responseObject.put("IS_SSL_ENABLED", AccessURLHandler.isHttpsEnabled());
      responseObject.put("IS_SAML_CONFIGURED", SAMLIDPAuthHandler.getSAMLConfigurations("MFA_AUTH").length() > 0);
      responseObject.put("IS_LOGON_SSO_CONFIGURED", SAMLIDPAuthHandler.getSAMLConfigurations("LOGIN_AUTH").length() > 0);
      JSONObject spConfigDetails = new JSONObject();
      spConfigDetails.put("SP_ACS_URL", accessUrl + samlLoginPath + "/" + (isSamlMFAConfigured ? urlConfigId : uniqueGenVal));
      spConfigDetails.put("URL_CONFIG_ID_GEN", uniqueGenVal);
      spConfigDetails.put("ACCESS_URL", accessUrl);
      responseObject.put("SAML_SP_CONFIG", spConfigDetails);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         responseObject.put("IDP_AUTH_NAME", this.getConfiguredIDPName(enrollmentToken.getPolicyId()));
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while fetching SAML IDP Name" + var5.getMessage(), (Throwable)var5);
      }
   }

   public String getConfiguredIDPName(Long policyId) {
      String idpAuthName = "";

      try {
         Long configId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId);
         if (configId != null) {
            JSONObject samlConfigurations = SAMLIDPAuthHandler.getSAMLConfigurations(configId);
            if (samlConfigurations.length() > 0) {
               Iterator it = samlConfigurations.keys();

               while (it.hasNext()) {
                  String samlConfigId = it.next().toString();
                  JSONObject samlConfiguration = samlConfigurations.optJSONObject(samlConfigId);
                  idpAuthName = !"Custom SAML".equals(samlConfiguration.optString("IDP_AUTHENTICATOR"))
                     ? samlConfiguration.optString("IDP_AUTHENTICATOR")
                     : samlConfiguration.optString("IDP_PROVIDER_NAME");
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in getConfiguredIDPName :: " + var8.getMessage(), (Throwable)var8);
      }

      return idpAuthName;
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      boolean var5;
      try {
         if (!AccessURLHandler.isHttpsEnabled()) {
            throw new Exception("adssp.configuration.mfa.saml_https_enabled");
         }

         Boolean isSAMLValuesChanged = requestObject.optBoolean("isSAMLValuesChanged");
         if (!isSAMLValuesChanged) {
            return true;
         }

         var5 = saveSAMLIDPProviderSettings(policyId, requestObject, responseObject);
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var5;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("ADSIAMIDPAuthConfig", "AUTH_CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }
}
