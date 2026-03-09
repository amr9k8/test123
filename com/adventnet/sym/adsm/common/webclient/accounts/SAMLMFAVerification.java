package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.mfa.authenticators.SAMLAuthenticator;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class SAMLMFAVerification {
   private static final Logger LOGGER = Logger.getLogger(SAMLMFAVerification.class.getName());

   public static ArrayList verifySamlSubject(HttpServletRequest request, DynaValidatorForm bean) throws Exception {
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         String statusMessage = "adssp.security.saml.rp.ua.account.incorrect";
         Boolean invalidLoginFlow = Boolean.parseBoolean((String)request.getAttribute("invalidLoginFlow"));
         if (invalidLoginFlow || bean == null) {
            String ua = request.getHeader("User-Agent").toLowerCase();
            String forward = invalidLoginFlow
               ? "EnterUserRP"
               : (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("") ? "mSessionExpiry" : "SessionExpire");
            forwardList.clear();
            forwardList.add(forward);
            return forwardList;
         }

         String loginName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         String samlDomainName = "";
         String samlUserName = session.getAttribute("SAML_USER_NAME") != null ? (String)session.getAttribute("SAML_USER_NAME") : "";
         JSONObject userDetails = null;

         try {
            userDetails = getLoginNameDomainName(samlUserName);
         } catch (Exception var15) {
            LOGGER.log(Level.INFO, "User not found : " + var15.getMessage());
         }

         samlUserName = userDetails.optString("userName", "");
         samlDomainName = userDetails.optString("domainName", "");
         LOGGER.log(Level.INFO, "LoginName : " + StringUtil.maskValue(loginName));
         LOGGER.log(Level.INFO, "SAML USER NAME : " + StringUtil.maskValue(samlUserName));
         LOGGER.log(Level.INFO, "DomainName : " + domainName);
         LOGGER.log(Level.INFO, "SAML DOMAIN NAME : " + samlDomainName);
         statusMessage = (String)request.getAttribute("statusMessage");
         if ("".equals(samlUserName) || "".equals(samlDomainName)) {
            statusMessage = statusMessage != null ? statusMessage : "adssp.security.saml.rp.ua.account.no_subject_received";
         } else if (!loginName.equalsIgnoreCase(samlUserName) || !domainName.equalsIgnoreCase(samlDomainName)) {
            statusMessage = statusMessage != null ? statusMessage : "adssp.security.saml.rp.ua.account.invalid_saml_subject_recieved";
         }

         if (statusMessage == null) {
            String sessionUrlConfigId = (String)session.getAttribute("SAML_URL_CONFIG_ID");
            Long policyId = (Long)bean.get("POLICY_ID");
            Long authConfigId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, policyId);
            String urlConfigId = SAMLAuthenticator.getUrlConfigId(MFAConfigurationHandler.MFA_AUTH_MODE_BIT, authConfigId);
            if (!sessionUrlConfigId.equals(urlConfigId)) {
               LOGGER.log(Level.SEVERE, "Session url config id mismatch");
               LOGGER.log(Level.FINE, "sessionUrlConfigId:" + sessionUrlConfigId);
               LOGGER.log(Level.FINE, "required urlConfigId for factor auth flow:" + urlConfigId);
               statusMessage = "adssp.security.saml.rp.ua.account.session_url_config_id_mismatch";
            }
         }

         if (statusMessage != null) {
            Long loginId = ADMPUserHandler.getLoginId(loginName, domainName);
            Long policyId = (Long)bean.get("POLICY_ID");
            if (statusMessage.equalsIgnoreCase("adssp.security.saml.rp.ua.account.domain_mismatch")) {
               statusMessage = "adssp.login.common.error.saml_auth_failed";
            } else {
               ValidationUtil.addAudit(request, loginId, "audit.action.saml_idp_authentication", new Integer(0), statusMessage);
               Properties prop = APCUtil.enrollBlocking(loginId, policyId, false, "audit.action.saml_idp_authentication", request);
               String errorMsg = (String)prop.get("statusMsg");
               if (errorMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  statusMessage = errorMsg;
               } else {
                  statusMessage = "adssp.login.common.error.saml_auth_failed";
               }
            }

            session.removeAttribute("SAML_USER_NAME");
            session.removeAttribute("SAML_DOMAIN_NAME");
         }

         request.setAttribute("statusMessage", statusMessage);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in verifySamlSubject :: " + var16.getMessage(), (Throwable)var16);
      }

      return forwardList;
   }

   public static void sendSAMLRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         Properties prop = new Properties();
         AgentSchedulerUtil.getAccessURLProperties(prop);
         String portNumber = String.valueOf(prop.get("PORT_NO"));
         if (!portNumber.equals("80") && !portNumber.equals("443")) {
            portNumber = ":" + portNumber;
         } else {
            portNumber = "";
         }

         String context = (String)prop.get("CONTEXT");
         if (context.length() != 0) {
            context = context.startsWith("/") ? context : "/" + context;
         }

         String accessUrl = request.getScheme() + "://" + (String)prop.get("SERVER_NAME") + portNumber + context;
         String relayState = accessUrl + "/factorAuth";
         String ua = request.getHeader("User-Agent").toLowerCase();
         String requestUri = request.getRequestURI();
         if (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("") && requestUri.contains("/m")) {
            relayState = relayState + "/mSite";
         }

         relayState = relayState + "/MFA_AUTH";
         IdentityVerifyHandler.setSAMLIDPPropsinRequest(request, accessUrl, relayState);
         JSONObject samlReqProps = (JSONObject)request.getAttribute("IDP_SAML_REQUEST_PROPS");
         String samlRedirectUrl = samlReqProps.optString("SAML_REDIRECT_URL", null);
         if (samlRedirectUrl.indexOf("http") != -1 || samlRedirectUrl.indexOf("https") != -1) {
            PrintWriter pw = response.getWriter();
            pw.append("<script>window.top.location.replace('" + IAMEncoder.encodeJavaScript(samlRedirectUrl) + "')</script>");
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in sendSAMLRequest :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   public static JSONObject getLoginNameDomainName(String samlUserName) throws Exception {
      JSONObject userDetails = new JSONObject();

      try {
         String domainName = null;
         String loginName = null;
         boolean isMultipleAccountsMatched = false;
         Hashtable names = UserUtil.getUserNameAndDomainName(samlUserName, "");
         loginName = (String)names.get("userName");
         domainName = (String)names.get("domainName");
         userDetails.put("userName", loginName);
         userDetails.put("domainName", domainName);
         Properties userProp = (Properties)names.get("userProp");
         if (userProp != null) {
            isMultipleAccountsMatched = (Boolean)userProp.get("multipleAccountsMatched");
         }

         if (domainName == null || domainName.length() == 0) {
            throw new Exception("adssp.login.common.error.no_such_account_for_choosen_domain");
         }

         if (isMultipleAccountsMatched) {
            throw new Exception("adssp.login.common.error.multiple_accounts_matched");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getLoginNameDomainName :: " + var7.getMessage(), (Throwable)var7);
      }

      return userDetails;
   }
}
