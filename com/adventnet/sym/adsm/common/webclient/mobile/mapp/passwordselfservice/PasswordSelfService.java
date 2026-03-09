package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.TFAHandler;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.accounts.SAMLMFAVerification;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.PasswordSelfServiceImpl;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class PasswordSelfService extends Action implements PSSConstants {
   private static Logger logger = Logger.getLogger(PasswordSelfService.class.getName());

   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/mobile/ApplicationResources", request);
      String forward = "EnterUserRP";

      try {
         HttpSession session = request.getSession();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
         String operation = (String)bean.get("OPERATION");
         Long policyId = (Long)bean.get("POLICY_ID");
         String moduleName = "PasswordSelfService";
         String DisclaimerStatus = request.getParameter("Disclaimer");
         if ("update".equalsIgnoreCase(DisclaimerStatus)) {
            Long loginId = (Long)bean.get("LOGIN_ID");
            UserUtil.updateUserDislaimerStatus(loginId, true);
            new ArrayList();
            ArrayList responseObj = (ArrayList)bean.get("FORWARDLIST");
            responseObj.remove(0);
            bean.set("FORWARDLIST", responseObj);
         }

         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            return mapping.findForward("LicenseError");
         }

         PasswordSelfServiceImpl pssIpml = new PasswordSelfServiceImpl();
         new JSONObject();
         JSONObject var23 = pssIpml.excute(request);
         ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");
         String token = request.getParameter("Token");
         if (token != null) {
            String userAgent = request.getHeader("User-Agent").toLowerCase();
            if (MobileUtil.isUserAgentMobile(userAgent)) {
               boolean isMobile = true;
               if (forwardList.contains("PUSH_NOTIFICATION_AUTH")
                  || forwardList.contains("FINGER_PRINT_AUTH")
                  || forwardList.contains("QR_CODE_AUTH")
                  || forwardList.contains("TOTP_AUTH")) {
                  response.sendRedirect("../m/mErrorPage");
               }
            }
         }

         ADSSPAPIUtil.setResponseObjet(request, var23);
         if (request.isRequestedSessionIdValid()) {
            session.setAttribute("RESPONSE", var23);
         }

         forward = (String)var23.get("FORWARD");
         if (forward.equalsIgnoreCase("DuoWeb") || forward.equalsIgnoreCase("RSA") || forward.equalsIgnoreCase("RADIUS")) {
            String providerName = forward + "Authenticator";
            String modeName = forward.toUpperCase();
            TFAHandler.setPropsinRequest(request, policyId, providerName, modeName);
         }

         if (forward.equalsIgnoreCase("SAML_IDP_AUTH")) {
            SAMLMFAVerification.sendSAMLRequest(request, response);
            return null;
         }

         request.setAttribute("LOGIN_NAME", (String)bean.get("USERNAME"));
         request.setAttribute("DOMAIN_NAME", (String)bean.get("DOMAIN_NAME"));
         String status = (String)request.getAttribute("status");
         var23 = ADSSPAPIUtil.getResponseObject(request);
         String isRetryEnabled = (String)var23.get("IS_RETRY_ENABLED");
         if (forward.equalsIgnoreCase("Result")
            && isRetryEnabled.equalsIgnoreCase("1")
            && !status.equalsIgnoreCase("success")
            && operation.equalsIgnoreCase("reset")) {
            bean.set("OPERATION_FAILED", "true");
            var23.put("OPERATION_FAILED", "true");
            ADSSPAPIUtil.setResponseObjet(request, var23);
            Boolean isWFEnabled = Boolean.parseBoolean((String)bean.get("IS_WF_ENABLED"));
            forward = isWFEnabled ? forward : "ResetPassword";
         }

         logger.log(Level.INFO, "PasswordSelfService :: " + forward);
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return mapping.findForward(forward);
   }
}
