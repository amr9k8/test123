package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class VerificationCode implements PSSConstants {
   public static ArrayList verify(HttpServletRequest request, DynaValidatorForm bean) {
      String forward = "";
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_UV"));
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            return forwardList;
         }

         String operation = (String)bean.get("OPERATION");
         String userName = (String)bean.get("USERNAME");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         String isGina = (String)bean.get("isGina");
         String verificationCode = (String)bean.get("VERIFICATION_CODE");
         String sendVia = (String)bean.get("SEND_VIA");
         String action = sendVia.equalsIgnoreCase("MAIL") ? "audit.action.verification_code" : "audit.action.sms_verification_code";
         String confirmationCode = request.getParameter("CONFIRMATION_CODE");
         Boolean isUserAllowed = false;
         Boolean isValidCode = verificationCode.equals(confirmationCode);
         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isValidCode, "audit.action.verification_code", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            ValidationUtil.addAudit(request, loginId, "audit.action.verification_code", new Integer(0), "adssp.audit_rep.failed_attempt.status");
            request.setAttribute("statusMessage", statusMsg);
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         forward = "VerifyCode";
         if (isValidCode) {
            isUserAllowed = (Boolean)prop.get("STATUS");
         } else {
            String statusMessage = !prop.get("STATUS") ? (String)prop.get("statusMsg") : "adssp.reset_unlock.accounts.status_msg.enter_valid_ver_code";
            request.setAttribute("statusMessage", statusMessage);
         }

         if (isUserAllowed) {
            forward = "SecurityQA";
            bean.set("IS_CODE_VERIFIED", true);
            ArrayList colNames = new ArrayList();
            colNames.add("SEND_AUTO_GEN_PWD");
            Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "ID_VERIFICATIONS");
            String isSQAEnabled = (String)json.get("SECURITY_QA_AUTH");
            String isMobAuthEnabled = (String)json.get("ENABLE_MOBILE_AUTH");
            String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
            ArrayList verifyId = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
            String isIdentityForced = verifyId.size() == 0 ? "0" : "1";
            if (operation.equals("reset") && sendAutoGenPwd.equals("1") && forwardList.get(1) == "ResetPassword") {
               String status = ValidationUtil.sendAutoGenPwd(request, bean);
               MFAUtil.resetBlockCount(policyId, loginId);
               if (status.equalsIgnoreCase("success")) {
                  forwardList.remove("ResetPassword");
                  ValidationUtil.resetBean(bean, operation);
               }
            }

            if (forward.equals("SecurityQA")) {
               ValidateAnswers.setQueList(request, bean);
            }

            forwardList.remove(0);
         }
      } catch (Exception var29) {
         var29.printStackTrace();
      }

      return forwardList;
   }
}
