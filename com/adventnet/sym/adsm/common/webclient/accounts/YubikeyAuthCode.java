package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.adssp.server.mfa.authenticators.YubiKeyAuthenticator;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class YubikeyAuthCode implements PSSConstants {
   public static ArrayList validateOTP(HttpServletRequest request, DynaValidatorForm bean) {
      String forward = "YK_AUTH";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_UV"));
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            return forwardList;
         }

         String operation = (String)bean.get("OPERATION");
         String isGina = (String)bean.get("isGina");
         Long policyId = (Long)bean.get("POLICY_ID");
         Long loginId = (Long)bean.get("LOGIN_ID");
         Boolean isUserAllowed = false;
         String code = request.getParameter("CONFIRMATION_OTP");
         JSONObject requestObject = new JSONObject();
         requestObject.put("YK_AUTH_CODE", code);
         JSONObject responseObject = new JSONObject();
         YubiKeyAuthenticator authenticator = new YubiKeyAuthenticator();
         authenticator.validate(YubiKeyAuthenticator.getYubikeyDeviceId(loginId), policyId, requestObject, responseObject);
         Boolean isValidCode = responseObject.optString("STATUS").equalsIgnoreCase("SUCCESS");
         Properties prop = APCUtil.enrollBlocking(loginId, policyId, isValidCode, "audit.action.yk_authenticator_code", request);
         String statusMsg = (String)prop.get("statusMsg");
         if (statusMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("statusMessage", statusMsg);
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
            return ValidationUtil.getForwardPage(isGina, operation);
         }

         forward = "YK_AUTH";
         if (isValidCode) {
            isUserAllowed = (Boolean)prop.get("STATUS");
         } else {
            String statusMessage = !prop.get("STATUS") ? responseObject.optString("MESSAGE") : responseObject.optString("MESSAGE");
            request.setAttribute("statusMessage", statusMessage);
         }

         if (isUserAllowed) {
            forward = "SecurityQA";
            bean.set("IS_CODE_VERIFIED", true);
            ArrayList colNames = new ArrayList();
            colNames.add("SEND_AUTO_GEN_PWD");
            Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
            ArrayList verifyId = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
            String isIdentityForced = verifyId.size() == 0 ? "0" : "1";
            if (operation.equals("reset") && sendAutoGenPwd.equals("1") && forwardList.get(1).equals("ResetPassword")) {
               String status = ValidationUtil.sendAutoGenPwd(request, bean);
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
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      return forwardList;
   }
}
