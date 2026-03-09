package com.adventnet.sym.adsm.common.webclient.api.passwordselfservice;

import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.PasswordSelfServiceImpl;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.VerifyUserImpl;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthAction;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.mfa.MFAServlet;
import com.manageengine.adssp.client.selfservice.pss.PasswordSelfServiceServlet;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.action.DynaActionFormClass;
import org.apache.struts.actions.DispatchAction;
import org.apache.struts.config.FormBeanConfig;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class PSSAction extends DispatchAction {
   private static Logger logger = Logger.getLogger(PSSAction.class.getName());

   public static ActionForward doAction(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:doAction calling View");

      try {
         PasswordSelfServiceServlet passwordSelfServiceServlet = new PasswordSelfServiceServlet();
         passwordSelfServiceServlet.doAction(request, response);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "doAction : Exception - " + var6.getMessage(), (Throwable)var6);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public static ActionForward initApplication(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:initApplication calling View");

      try {
         PasswordSelfServiceServlet passwordSelfServiceServlet = new PasswordSelfServiceServlet();
         passwordSelfServiceServlet.initApplication(request, response);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "initApplication : Exception - " + var6.getMessage(), (Throwable)var6);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public static ActionForward doAuthenticate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:doAuthenticate calling View");

      try {
         MFAServlet mfaServlet = new MFAServlet();
         mfaServlet.doAuthenticate(request, response);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "doAuthenticate : Exception - " + var6.getMessage(), (Throwable)var6);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public static ActionForward verifyUser(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String deviceID = MobileUtil.getDeviceID(request);
         String operation = request.getParameter("PSS_OPERATION");
         initBean(mapping, request);
         if (com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("NEWLY_INSTALLED")) {
            AuthAction.cleanOlderAppDetails(deviceID, responseObj);
         }

         VerifyUserImpl vuIpml = new VerifyUserImpl();
         responseObj = vuIpml.excute(request, operation);
         if (MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
            responseObj.put("FORCE_SSL_PINNING", "true");
         }

         if (MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
            responseObj.put("FORCE_TLS_VALIDATION", "true");
         }

         responseObj.put("BUILD_NO", CommonUtil.getBuildNumber());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "verifyUser : Exception - " + var8.getMessage(), (Throwable)var8);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY"))
         );
      }

      ADSSPAPIUtil.setResponseObjet(request, responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward validatePwd(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
            response.sendError(403);
            return mapping.findForward(null);
         }

         if (!LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT)) {
            ADSSPAPIUtil.setLicenseError(request);
            return mapping.findForward("success");
         }

         PrintWriter out = response.getWriter();
         JSONObject result = SelfServiceHandler.preValidateAgent(request);
         String password = "";
         String checkResult = "";
         String domainName = result.optString("DOMAIN_NAME", null);
         String loginName = result.optString("LOGIN_NAME", null);
         logger.log(Level.INFO, domainName + " " + domainName);
         logger.log(Level.INFO, loginName + " " + loginName);
         if (!result.optBoolean("DC_STATUS")) {
            out.println("dc_not_available");
            return mapping.findForward(null);
         }

         if (result.optBoolean("IS_USER_RESTRICTED")) {
            out.println("0");
            return mapping.findForward(null);
         }

         Long policyId = result.getLong("POLICY_ID");
         logger.log(Level.INFO, String.valueOf(policyId));
         if (SSLHandler.isSSLEnabled() && request.getParameter("isSSLEnabled") != null) {
            password = request.getParameter("password");
            JSONObject ppeResult = PPEHandler.getPwdPolicyResultForAgent(password, "", policyId, loginName, request);
            checkResult = "HIBPCheckResult="
               + ppeResult.optString("isHIBPSatified", null)
               + "||PPECheckResult="
               + ppeResult.optString("isPPESatisfied", null)
               + "||PWDCheckResult="
               + ppeResult.optString("pwdCheckResult", null)
               + "||";
            out.println(checkResult);
         } else if (request.getParameter("hData") != null) {
            password = SecurityHandler.decryptSecureHashes(request.getParameter("uniqueID"), request.getParameter("hSecKey"), request.getParameter("hData"));
            if (password != "") {
               JSONObject ppeResult = PPEHandler.getPwdPolicyResultForAgent(password, "", policyId, loginName, request);
               checkResult = "HIBPCheckResult="
                  + ppeResult.optString("isHIBPSatified", null)
                  + "||PPECheckResult="
                  + ppeResult.optString("isPPESatisfied", null)
                  + "||PWDCheckResult="
                  + ppeResult.optString("pwdCheckResult", null)
                  + "||";
               out.println(checkResult + "REQUEST_TIME_OUT=" + false + "||");
            } else {
               out.println("REQUEST_TIME_OUT=true||");
            }
         } else {
            out.println("INTERNAL_ERROR=true||");
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "validatePwd : Exception - " + var12.getMessage(), (Throwable)var12);
      }

      return mapping.findForward(null);
   }

   public static ActionForward passwordSelfService(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         initBean(mapping, request);
         PSSUtil.excludeCaptcha(request);
         request.setAttribute("MOBILE_API_ACCESS", true);
         PasswordSelfServiceImpl PSSImpl = new PasswordSelfServiceImpl();
         String oneAuthResult = request.getParameter("ONE_AUTH_RESULT");
         if (oneAuthResult != null && oneAuthResult.equalsIgnoreCase("true")) {
            MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
            MobileOneAuthHandler.handleOneAuthResult(request);
            if (!com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isNativeApp(request)
               || !com.adventnet.sym.adsm.common.server.mobile.MobileUtil.getMobileProvider(request).equalsIgnoreCase("NApp_Android")
                  && !com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(request, 173L, 167L)) {
               return mapping.findForward(null);
            }

            ADSResourceBundle rb = I18N.getInstance().getBundle(request, "MOBILE");
            responseObj.put("sSTATUS", rb.getString("adssp.mobile.reset_unlock.mobile_one_auth.req_submitted"));
            ADSSPAPIUtil.setResponseObjet(request, responseObj);
            return mapping.findForward("success");
         }

         String userAgent = request.getHeader("User-Agent");
         if (request.getParameter("dict") != null) {
            if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
               response.sendError(403);
               return mapping.findForward(null);
            }

            if (!LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT)) {
               ADSSPAPIUtil.setLicenseError(request);
               return mapping.findForward("success");
            }

            logger.log(Level.INFO, userAgent + " is requesting for dictionary");
            PrintWriter out1 = response.getWriter();
            String domainName = request.getParameter("domainName");
            String dictNeeded = request.getParameter("dictNeeded");
            domainName = domainName.replaceAll(" ", "+");
            dictNeeded = dictNeeded.replaceAll(" ", "+");
            byte[] decodedDomain = Base64.decodeBase64(domainName);
            String decodedDomainStr = new String(decodedDomain);
            byte[] decodedDictNeeded = Base64.decodeBase64(dictNeeded);
            String decodedDictNeededStr = new String(decodedDictNeeded);
            out1.println(PPEHandler.getDictFilesForSyncAgent(decodedDomainStr, decodedDictNeededStr));
            return mapping.findForward(null);
         }

         if (userAgent.equalsIgnoreCase("ADSSPClientSoftware")) {
            if (LogonAgentUtils.isDeprecatedAPIsRestricted()) {
               response.sendError(403);
               return mapping.findForward(null);
            }

            response.setContentType("application/json");
            logger.log(Level.INFO, userAgent + " is requesting for password policy");
            PrintWriter out = response.getWriter();
            String password = "";
            String checkResult = "";
            JSONObject result = SelfServiceHandler.preValidateAgent(request);
            String domainName = result.optString("DOMAIN_NAME", null);
            String loginName = result.optString("LOGIN_NAME", null);
            logger.log(Level.INFO, "DomainName :: " + domainName + "  LoginName :: " + loginName);
            if (!result.optBoolean("DC_STATUS")) {
               out.println("dc_not_available");
               return mapping.findForward(null);
            }

            if (result.optBoolean("IS_USER_RESTRICTED")) {
               out.println("0");
               return mapping.findForward(null);
            }

            if (result.has("POLICY_ID")) {
               Long policyId = result.getLong("POLICY_ID");
               logger.log(Level.INFO, String.valueOf(policyId));
               if (!LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT)) {
                  logger.log(Level.INFO, "PSSAction :: Restricting PPE at Gina Endpoint due to insufficient license permissions");
                  out.println("0||isHIBPEnabled=false||");
               } else if (PPEHandler.getPwdPolicyForAgent(policyId) != null) {
                  String pwdPolicyForAgent = PPEHandler.getPwdPolicyForAgent(policyId);
                  String ppeCustomTextForGina = LogonAgentAPIHandler.getCustomTextForPPE(pwdPolicyForAgent, policyId, request);
                  out.println(ppeCustomTextForGina + "||isHIBPEnabled=" + PPEHandler.isHIBPEnabled() + "||");
               } else {
                  out.println("0||isHIBPEnabled=" + PPEHandler.isHIBPEnabled() + "||");
               }

               return mapping.findForward(null);
            }

            logger.log(Level.INFO, "User not fall under any Policy in the product");
            out.println("0");
            return mapping.findForward(null);
         }

         responseObj = PSSImpl.excute(request);
         if (request.getAttribute("MFASTATUS") != null && request.getAttribute("MFASTATUS").equals("none")) {
            responseObj.put(
               "STATUS",
               ADSSPAPIUtil.getStatusArray(
                  ADSSPAPIUtil.getStatusObject("adssp.reset_unlock.accounts.not_reg_mobile_one_auth.native_app", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY")
               )
            );
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "passwordSelfService : Exception - " + var17.getMessage(), (Throwable)var17);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY"))
         );
      }

      ADSSPAPIUtil.setResponseObjet(request, responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward syncAgentPasswordSelfService(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String moduleName = "PasswordSelfService";
      PrintWriter out = response.getWriter();

      try {
         if (!LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORD_POLICY_ENFORCER_VIA_AGENT)) {
            ADSSPAPIUtil.setLicenseError(request);
            return mapping.findForward("success");
         } else {
            String userAgent = request.getHeader("User-Agent");
            CAPUtil.clearThreadLocal();
            IDMThreadLocal.clean();
            response.setContentType("application/json");
            logger.log(Level.INFO, userAgent + " is requesting for password policy");
            String password = "";
            String checkResult = "";
            JSONObject result = SelfServiceHandler.preValidateAgent(request);
            String domainName = result.optString("DOMAIN_NAME", null);
            String loginName = result.optString("LOGIN_NAME", null);
            logger.log(Level.INFO, "DomainName :: " + domainName + "  LoginName :: " + StringUtil.getMaskedString(loginName, 2, 2));
            if (!result.optBoolean("DC_STATUS")) {
               out.println("dc_not_available");
               return mapping.findForward(null);
            } else if (result.optBoolean("IS_USER_RESTRICTED")) {
               out.println("0");
               return mapping.findForward(null);
            } else if (result.has("POLICY_ID")) {
               Long policyId = result.getLong("POLICY_ID");
               logger.log(Level.INFO, String.valueOf(policyId));
               password = PPEHandler.decryptSyncAgentEncryptedPassword(request.getParameter("password"), request.getParameter("machineName"), domainName);
               if (password == null) {
                  out.println("!!!can't check the password policy result;password can't be decrypt!!!");
               } else {
                  JSONObject ppeResult = PPEHandler.getPwdPolicyResultForAgent(password, "", policyId, loginName, request);
                  checkResult = "HIBPCheckResult="
                     + ppeResult.optString("isHIBPSatified", null)
                     + "||PPECheckResult="
                     + ppeResult.optString("isPPESatisfied", null)
                     + "||PWDCheckResult="
                     + ppeResult.optString("pwdCheckResult", null)
                     + "||";
               }

               out.println(checkResult + PPEHandler.getPwdPolicyForAgent(policyId));
               return mapping.findForward(null);
            } else {
               logger.log(Level.INFO, "User not fall under any Policy in the product");
               out.println("0");
               return mapping.findForward(null);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in syncAgentPasswordSelfService " + var14.getMessage(), (Throwable)var14);
         out.println("!!!Exception occured at ADSSP server!!!");
         return mapping.findForward(null);
      }
   }

   public static ActionForward selfServiceApproval(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PasswordSelfServiceServlet.getInstance().selfServiceApproval(request, response);
      return mapping.findForward(null);
   }

   public static ActionForward verifiedUserSelfService(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = Long.valueOf(session.getAttribute("ADMP_SESSION_LOGIN_ID") + "");
      initBean(mapping, request);
      JSONObject userAccountDetails = new JSONObject();
      userAccountDetails = UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"DOMAINNAME", "NAME"}, userAccountDetails);
      String domainName = userAccountDetails.optString("DOMAINNAME", null);
      String name = userAccountDetails.optString("NAME", null);
      name = URLEncoder.encode(name, "UTF-8");
      domainName = URLEncoder.encode(domainName, "UTF-8");
      VerifyUserImpl userImpl = new VerifyUserImpl();
      userImpl.excute(request, "reset");
      String apiToCall = "PasswordSelfServiceAPI?operation=passwordSelfService&PRODUCT_NAME=ADSSP&userName=" + name + "&domainName=" + domainName;
      RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
      disp.forward(request, response);
      return mapping.findForward("success");
   }

   public static ActionForward checkMobileAppAuthenticatorRequests(
      ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response
   ) throws Exception {
      JSONObject responseObj = new JSONObject();
      String isUserLoggedIn = request.getParameter("USER_LOGGED_IN");
      if (isUserLoggedIn != null && isUserLoggedIn.equalsIgnoreCase("true") && !ADSSPAPIUtil.isValidUserSession(request)) {
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY"))
         );
         return mapping.findForward("success");
      } else {
         try {
            MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
         } catch (Exception var14) {
            logger.log(Level.INFO, "Exception occurred :: " + var14.getMessage(), (Throwable)var14);
         }

         String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
         String modeName = request.getParameter("MODE_NAME");
         new JSONObject();
         boolean hasPendingReq = false;
         if (!StringUtil.isEmpty(oneAuthUniqueToken)) {
            Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
            if (policyId == null) {
               policyId = MobileOneAuthHandler.getPolicyId(oneAuthUniqueToken);
            }

            JSONObject result = MobileOneAuthHandler.getModeFromBuffer(oneAuthUniqueToken, modeName);
            if (result != null) {
               hasPendingReq = true;
               String requestID = result.optString("REQUEST_ID", null);
               Long rowCount = MobileOneAuthHandler.getRowNumber(requestID);
               responseObj.put("REQUEST_ROW_COUNT", rowCount);
               responseObj.put("TOTP_CODE_LENGTH", MobileOneAuthHandler.getTOTPCodeLength(policyId));
               responseObj.put("MOBILE_ONE_AUTH", result);
               Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
               if (loginId == null && oneAuthUniqueToken != null) {
                  loginId = MobileOneAuthHandler.getLoginId(oneAuthUniqueToken);
               } else if (loginId == null) {
                  loginId = 1L;
               }

               responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginId, request));
            }
         }

         responseObj.put("MOBILE_ONE_AUTH_REQ", String.valueOf(hasPendingReq));
         ADSSPAPIUtil.setResponseObjet(request, responseObj);
         return mapping.findForward("success");
      }
   }

   public static ActionForward checkOneAuthStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      String requestID = request.getParameter("REQUEST_ID");
      String status = MobileOneAuthHandler.getStatusForRequest(requestID);
      if (status == null) {
         status = "";
      }

      responseObj.put("REQUEST_ID", requestID);
      responseObj.put("ONE_AUTH_STATUS", status);

      try {
         MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception occurred :: " + var9.getMessage(), (Throwable)var9);
      }

      String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
      Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
      if (loginId == null && oneAuthUniqueToken != null && !oneAuthUniqueToken.equals("")) {
         loginId = MobileOneAuthHandler.getLoginId(oneAuthUniqueToken);
      } else if (loginId == null) {
         loginId = 1L;
      }

      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginId, request));
      ADSSPAPIUtil.setResponseObjet(request, responseObj);
      return mapping.findForward("success");
   }

   private static void initBean(ActionMapping mapping, HttpServletRequest request) throws Exception {
      try {
         HttpSession session = request.getSession();
         if (session.getAttribute("LoginBean") == null) {
            FormBeanConfig formBean = mapping.getModuleConfig().findFormBeanConfig("LoginBean");
            DynaValidatorForm bean = (DynaValidatorForm)DynaActionFormClass.createDynaActionFormClass(formBean).newInstance();
            session.setAttribute("LoginBean", bean);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "initBean : Exception - " + var5.getMessage(), (Throwable)var5);
      }
   }
}
