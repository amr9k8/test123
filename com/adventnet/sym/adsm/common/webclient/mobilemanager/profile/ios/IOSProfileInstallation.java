package com.adventnet.sym.adsm.common.webclient.mobilemanager.profile.ios;

import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.APIAuthenticator;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.DeviceEnrollHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.MDMConstants;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileInstallationHandler;
import com.manageengine.ads.fw.util.FileUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.login.util.LoginUtil.ALLOWED_ALERT_MSGS;
import com.manageengine.adssp.server.login.util.LoginUtil.RESTRICTED_ALERT_MSGS;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.rmi.server.UID;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class IOSProfileInstallation extends DispatchAction {
   private static Logger logger = Logger.getLogger(IOSProfileInstallation.class.getName());

   public ActionForward isEnrolled(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
      String userName = request.getParameter("userName");
      domainName = StrUtil.htmlUnescape(domainName);
      userName = StrUtil.htmlUnescape(userName);
      Boolean isOtherLoginAttrEnabled = false;
      if (ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
         isOtherLoginAttrEnabled = true;
      }

      if (domainName == null || "".equals(domainName) || isOtherLoginAttrEnabled) {
         Hashtable names = UserUtil.getUserNameAndDomainName(userName, domainName);
         userName = (String)names.get("userName");
         domainName = (String)names.get("domainName");
      }

      if (userName.indexOf("\\") != -1 || userName.indexOf("@") != -1) {
         Hashtable names = UserUtil.getLogonNameFromUPN(userName);
         if (names.get("userName") != "" && names.get("domainName") != "") {
            userName = (String)names.get("userName");
            domainName = (String)names.get("domainName");
         }
      }

      String status = "unenrolled";
      String installationId = (String)request.getSession().getAttribute("INSTALLATION_ID");
      if (installationId != null && DeviceHandler.isEnrolledDevice(installationId)) {
         status = "enrolled";
      }

      ClientUtil.setJSONElement(response, new JSONObject().put("status", status));
      return actionmapping.findForward(null);
   }

   public ActionForward isEnrolledExternalMDM(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
      String userName = request.getParameter("userName");
      domainName = StrUtil.htmlUnescape(domainName);
      userName = StrUtil.htmlUnescape(userName);
      Boolean isOtherLoginAttrEnabled = false;
      if (ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
         isOtherLoginAttrEnabled = true;
      }

      if (domainName == null || "".equals(domainName) || isOtherLoginAttrEnabled) {
         Hashtable names = UserUtil.getUserNameAndDomainName(userName, domainName);
         userName = (String)names.get("userName");
         domainName = (String)names.get("domainName");
      }

      if (userName.indexOf("\\") != -1 || userName.indexOf("@") != -1) {
         Hashtable names = UserUtil.getLogonNameFromUPN(userName);
         if (names.get("userName") != "" && names.get("domainName") != "") {
            userName = (String)names.get("userName");
            domainName = (String)names.get("domainName");
         }
      }

      String status = "unenrolled";
      String installationId = (String)request.getSession().getAttribute("INSTALLATION_ID");
      if (DeviceEnrollHandler.isEnrolledExternalMDM(installationId)) {
         status = "enrolled";
      }

      ClientUtil.setJSONElement(response, new JSONObject().put("status", status));
      return actionmapping.findForward(null);
   }

   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         logger.log(Level.INFO, "MobilePage was accessed");
         ArrayList domainList = DomainUtil.getDropDownDomains(true);
         ArrayList dNList = new ArrayList();

         for (int i = 0; i < domainList.size(); i++) {
            Properties domainProps = new Properties();
            Properties domainDetails = (Properties)domainList.get(i);
            domainProps.put("DOMAIN_NAME", domainDetails.getProperty("DOMAIN_NAME"));
            domainProps.put("IS_DEFAULT_DOMAIN", domainDetails.getProperty("SELECT_DOMAIN"));
            domainProps.put("DOMAIN_DISPLAY_NAME", domainDetails.getProperty("DOMAIN_DISPLAY_NAME"));
            dNList.add(domainProps);
         }

         request.setAttribute("domainList", dNList);
         request.setAttribute("showDomainList", MobileUtil.showDomainList());
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var10);
      }

      logger.log(Level.INFO, "Going out");
      return actionmapping.findForward("authenticate");
   }

   public ActionForward authenticate(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String loginName = null;
      String domainName = null;

      try {
         APIAuthenticator mADAuth = new APIAuthenticator();
         domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
         loginName = request.getParameter("userName");
         String password = request.getParameter("password");
         domainName = StrUtil.htmlUnescape(domainName);
         loginName = StrUtil.htmlUnescape(loginName);
         password = StrUtil.htmlUnescape(password);
         Boolean isOtherLoginAttrEnabled = false;
         if (ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
            isOtherLoginAttrEnabled = true;
         }

         if (domainName == null || "".equals(domainName) || isOtherLoginAttrEnabled) {
            Hashtable names = UserUtil.getUserNameAndDomainName(loginName, domainName);
            loginName = (String)names.get("userName");
            domainName = (String)names.get("domainName");
         }

         if (loginName.indexOf("\\") != -1 || loginName.indexOf("@") != -1) {
            Hashtable names = UserUtil.getLogonNameFromUPN(loginName);
            if (names.get("userName") != "" && names.get("domainName") != "") {
               loginName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
            }
         }

         boolean isExternalMDM = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         boolean isUserNotified = true;
         if (isExternalMDM) {
            isUserNotified = DeviceHandler.isUserNotified(loginName, domainName, request);
         }

         request.getSession().setAttribute("AUTH_MODE", "MDM");
         mADAuth.init(loginName, password, domainName, request);
         if (mADAuth.authenticate()) {
            if (isUserNotified) {
               boolean otpAuth = false;
               if (isExternalMDM) {
                  otpAuth = true;
               }

               request.getSession().setAttribute("LOGIN_NAME", loginName);
               JSONObject requestObject = new JSONObject();
               CommonUtil.parseRequest(request, requestObject);
               MFAUtil.parseRequestForMFA(request, requestObject);
               Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
               Long policyId = PolicyHandler.getPolicyId(domainName, loginName);
               MFAAudit.addMFAAccessLog(requestObject, loginName, domainName, policyId, "LOGIN", 4, "adssp.report.audit.mfa_initiated");
               JSONObject responseObject = new JSONObject().put("status", "success").put("otpAuth", otpAuth);
               if (loginId != null && policyId != null && MFAUtil.isModuleEnabled(policyId, BlockingModule.PORTAL_LOGIN_MFA.getBitValue())) {
                  JSONObject userBlockedDetails = MFAUtil.getUserBlockedDetails(policyId, loginId);
                  if (userBlockedDetails.has("attemptsRemaining")) {
                     responseObject.put("ATTEMPTS_REMAINING", userBlockedDetails.optLong("attemptsRemaining"));
                  }
               }

               ClientUtil.setJSONElement(response, responseObject);
            } else {
               ClientUtil.setJSONElement(
                  response, new JSONObject().put("status", "failed").put("reason", rb.getString("ads.installation.mdm.pushmanager_settings.not_notified_user"))
               );
            }
         } else {
            ClientUtil.setJSONElement(response, new JSONObject().put("status", "failed"));
         }
      } catch (Exception var19) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var19);
         String errMsg = var19.getMessage();
         if (var19.getMessage().equals("adssp.login.common.error.incorrect_password")) {
            errMsg = LoginUtil.enrollPrimaryFailure(loginName, domainName, request);
         }

         if (errMsg.equalsIgnoreCase("USER_NOT_FOUND")
            || !ALLOWED_ALERT_MSGS.has(errMsg)
               && RESTRICTED_ALERT_MSGS.has(errMsg)
               && ADSSPPersUtil.isUserEnumerationEnabled()
               && ADSSPPersUtil.isUserEnumerationForced()) {
            errMsg = "adssp.login.common.error.invalid_login";
         }

         ClientUtil.setJSONElement(response, new JSONObject().put("status", "failed").put("reason", rb.getString(errMsg)));
      }

      return actionmapping.findForward(null);
   }

   public ActionForward enrollExternalMDM(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      FileInputStream fis = null;
      BufferedOutputStream bos = null;

      try {
         String loginName = request.getParameter("loginName");
         String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
         loginName = StrUtil.decodeURIComponent(loginName);
         domainName = StrUtil.decodeURIComponent(domainName);
         if (this.checkSessionAttributes(request, loginName, domainName)) {
            String mdmUserToken = DeviceHandler.getExternalMDMToken(loginName, domainName);
            String mobileConfigFilePath = ".." + File.separator + "MPM" + File.separator + "Certificates" + File.separator + mdmUserToken + ".mobileconfig";
            File mobileConfigFile = new File(mobileConfigFilePath);
            response.setContentType("application/x-apple-aspen-config;charset=utf-8");
            response.setContentLength((int)mobileConfigFile.length());
            response.setHeader("Content-Disposition", "attachment;filename=\"EnrollUserMDM.mobileconfig\"");
            fis = new FileInputStream(mobileConfigFile);
            byte[] mobileConfigData = new byte[(int)mobileConfigFile.length()];
            fis.read(mobileConfigData);
            fis.close();
            bos = new BufferedOutputStream(response.getOutputStream());
            bos.write(mobileConfigData, 0, mobileConfigData.length);
            FileUtil.deleteFile(mobileConfigFilePath);
         } else {
            logger.log(Level.INFO, "API Exception :: Modified Request");
            request.getSession().setAttribute("statusMessage", ResourceBundleMgr.getInstance().getBundle().getString("ads.restapi.error.user_not_authorized"));
            response.sendRedirect("/m/mDeviceEnrollment");
         }
      } catch (Exception var23) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var23);

         try {
            ClientUtil.setJSONElement(
               response,
               new JSONObject()
                  .put("status", "failed")
                  .put("reason", ResourceBundleMgr.getInstance().getBundle().getString("ads.installation.mdm.pushmanager_settings.profile_inst.error"))
            );
         } catch (Exception var22) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var22);
         }
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }

            if (bos != null) {
               bos.close();
            }
         } catch (Exception var21) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var21);
         }
      }

      return actionmapping.findForward(null);
   }

   public ActionForward authenticateExternalMDM(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         String loginName = request.getParameter("loginName");
         String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
         String verificationCode = request.getParameter("verifyCode");
         loginName = StrUtil.decodeURIComponent(loginName);
         domainName = StrUtil.decodeURIComponent(domainName);
         Boolean isOtherLoginAttrEnabled = false;
         if (ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
            isOtherLoginAttrEnabled = true;
         }

         if (domainName == null || "".equals(domainName) || isOtherLoginAttrEnabled) {
            Hashtable names = UserUtil.getUserNameAndDomainName(loginName, domainName);
            loginName = (String)names.get("userName");
            domainName = (String)names.get("domainName");
         }

         if (loginName.indexOf("\\") != -1 || loginName.indexOf("@") != -1) {
            Hashtable names = UserUtil.getLogonNameFromUPN(loginName);
            if (names.get("userName") != "" && names.get("domainName") != "") {
               loginName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
            }
         }

         if (this.checkSessionAttributes(request, loginName, domainName)) {
            Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
            Long policyId = PolicyHandler.getPolicyId(loginId);
            HttpSession session = request.getSession();
            Integer moduleBitValue = BlockingModule.PORTAL_LOGIN_MFA.getBitValue();
            Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, moduleBitValue);
            session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
            session.setAttribute("BLOCKING_MODULE_TYPE", moduleBitValue);
            String mdmUserToken = DeviceHandler.getExternalMDMToken(loginName, domainName);
            JSONObject mobileConfigRespone = DeviceEnrollHandler.getExternalMDMProfile(mdmUserToken, verificationCode);
            if (mobileConfigRespone.has("status") && ((String)mobileConfigRespone.get("status")).equalsIgnoreCase("success")) {
               String mobileConfigContent = (String)mobileConfigRespone.get("MDM_MOBILE_CONFIG");
               String installationId = (String)mobileConfigRespone.get("INSTALLATION_ID");
               byte[] mobileConfigData = Base64.decodeBase64(mobileConfigContent);
               request.getSession().setAttribute("INSTALLATION_ID", installationId);
               File directory = new File(MDMConstants.MDM_CERTS_DIR);
               String currentUserFileName = MDMConstants.MDM_CERTS_DIR + mdmUserToken + ".mobileconfig";
               File currentUserFile = new File(currentUserFileName);
               if (!directory.isDirectory()) {
                  directory.mkdirs();
               }

               FileUtil.deleteFile(currentUserFileName);
               currentUserFile.createNewFile();
               FileOutputStream fos = null;

               try {
                  fos = new FileOutputStream(currentUserFile);
                  fos.write(mobileConfigData);
                  fos.close();
                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID, "adssp.configuration.mfa.email_heading", 1, "adssp.common.text.success"
                  );
                  MFAAudit.updateMFAAuditIdStatus(
                     (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 1, "adssp.common.text.success"
                  );
               } catch (Exception var35) {
                  throw var35;
               } finally {
                  try {
                     if (fos != null) {
                        fos.close();
                     }
                  } catch (Exception var34) {
                     logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var34);
                  }
               }

               ClientUtil.setJSONElement(response, new JSONObject().put("status", "success").put("loginName", loginName).put("domainName", domainName));
            } else {
               DeviceEnrollHandler.addNotificationAudit(mobileConfigRespone, mdmUserToken);
               JSONObject responseObject = new JSONObject()
                  .put("status", "failed")
                  .put("reason", rb.getString(mobileConfigRespone.optString("reason", "ads.installation.mdm.pushmanager_settings.otp_auth.error")));
               if (mobileConfigRespone.has("reason")
                  && mobileConfigRespone.optString("reason").equals("ads.installation.mdm.pushmanager_settings.otp_auth.incorrect")) {
                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                     "adssp.configuration.mfa.email_heading",
                     isModuleEnabled ? 2 : 6,
                     "ads.installation.mdm.pushmanager_settings.otp_auth.incorrect"
                  );
                  MFAAudit.updateMFAAuditIdStatus(
                     (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 0, "adssp.report.audit.mfa_failed"
                  );
                  if (loginId != null && policyId != null && isModuleEnabled) {
                     JSONObject requestObject = new JSONObject();
                     CommonUtil.parseRequest(request, requestObject);
                     MFAUtil.parseRequestForMFA(request, requestObject);
                     JSONObject blockDetails = MFAUtil.enrollBlocking(loginId, policyId, false, requestObject);
                     if (blockDetails.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                        ClientUtil.setJSONElement(
                           response,
                           new JSONObject().put("status", "redirect_home").put("reason", rb.getString("adssp.security.que.rp.ua.page.account.blocked"))
                        );
                        session.invalidate();
                        return actionmapping.findForward(null);
                     }

                     if (blockDetails.has("attemptsRemaining")) {
                        responseObject.put("ATTEMPTS_REMAINING", blockDetails.optString("attemptsRemaining"));
                     }
                  }
               }

               ClientUtil.setJSONElement(response, responseObject);
            }
         } else {
            logger.log(Level.INFO, "API Exception :: Modified Request");
            ClientUtil.setJSONElement(
               response, new JSONObject().put("status", "redirect_home").put("reason", rb.getString("ads.restapi.error.user_not_authorized"))
            );
         }
      } catch (Exception var37) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var37);

         try {
            ClientUtil.setJSONElement(
               response, new JSONObject().put("status", "failed").put("reason", rb.getString("ads.installation.mdm.pushmanager_settings.otp_auth.error"))
            );
         } catch (Exception var33) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var33);
         }
      }

      return actionmapping.findForward(null);
   }

   public ActionForward enroll(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      try {
         String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
         String loginName = request.getParameter("userName");
         domainName = StrUtil.htmlUnescape(domainName);
         loginName = StrUtil.htmlUnescape(loginName);
         Boolean isOtherLoginAttrEnabled = false;
         if (ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
            isOtherLoginAttrEnabled = true;
         }

         if (domainName == null || "".equals(domainName) || isOtherLoginAttrEnabled) {
            Hashtable names = UserUtil.getUserNameAndDomainName(loginName, domainName);
            loginName = (String)names.get("userName");
            domainName = (String)names.get("domainName");
         }

         if (loginName.indexOf("\\") != -1 || loginName.indexOf("@") != -1) {
            Hashtable names = UserUtil.getLogonNameFromUPN(loginName);
            if (names.get("userName") != "" && names.get("domainName") != "") {
               loginName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
            }
         }

         if (this.checkSessionAttributes(request, loginName, domainName)) {
            UID IID = new UID();
            String installationId = IID.toString();
            installationId = installationId.replace(":", "");
            request.getSession().setAttribute("INSTALLATION_ID", installationId);
            response = IOSProfileInstallationHandler.installProfile(response, loginName, domainName, installationId);
            ArrayList domainList = DomainUtil.getDropDownDomains(true);
            ArrayList dNList = new ArrayList();

            for (int i = 0; i < domainList.size(); i++) {
               Properties domainProps = new Properties();
               Properties domainDetails = (Properties)domainList.get(i);
               domainProps.put("DOMAIN_NAME", domainDetails.getProperty("DOMAIN_NAME"));
               domainProps.put("IS_DEFAULT_DOMAIN", domainDetails.getProperty("SELECT_DOMAIN"));
               domainProps.put("DOMAIN_DISPLAY_NAME", domainDetails.getProperty("DOMAIN_DISPLAY_NAME"));
               dNList.add(domainProps);
            }

            request.setAttribute("showDomainList", MobileUtil.showDomainList());
            request.setAttribute("domainList", dNList);
         } else {
            logger.log(Level.INFO, "API Exception :: Modified Request");
            request.getSession().setAttribute("statusMessage", ResourceBundleMgr.getInstance().getBundle().getString("ads.restapi.error.user_not_authorized"));
            response.sendRedirect("/m/mDeviceEnrollment");
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var16);

         try {
            ClientUtil.setJSONElement(
               response,
               new JSONObject()
                  .put("status", "failed")
                  .put("reason", ResourceBundleMgr.getInstance().getBundle().getString("ads.installation.mdm.pushmanager_settings.profile_inst.error"))
            );
         } catch (Exception var15) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var15);
         }
      }

      return actionmapping.findForward(null);
   }

   private boolean checkSessionAttributes(HttpServletRequest request, String loginName, String domainName) {
      HttpSession session = request.getSession();
      return loginName.equals(session.getAttribute("LOGIN_NAME")) && domainName.equals(session.getAttribute("DOMAIN_NAME"));
   }
}
