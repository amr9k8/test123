package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.VerifyUserImpl;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class EnterUser extends Action {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         boolean isGina = "yes".equalsIgnoreCase(request.getParameter("isGina"));
         String moduleName = isGina ? "WinLogonExtension" : "PasswordSelfService";
         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            return mapping.findForward("LicenseError");
         }

         HttpSession session = request.getSession();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
         String requestURI = request.getRequestURI();
         String operation = "reset";
         if (requestURI.contains("/UnLock")) {
            operation = "unlock";
         }

         VerifyUserImpl vuIpml = new VerifyUserImpl();
         new JSONObject();
         JSONObject responseObj = vuIpml.excute(request, operation);
         ADSSPAPIUtil.setResponseObjet(request, responseObj);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return mapping.findForward("success");
   }
}
