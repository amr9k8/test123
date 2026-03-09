package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.accounts.implementation.VerifyUserImpl;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.json.JSONObject;

public class VerifyUser extends Action implements PSSConstants {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      String forward = "success";

      try {
         boolean isGina = "yes".equalsIgnoreCase(request.getParameter("isGina"));
         String moduleName = isGina ? "WinLogonExtension" : "PasswordSelfService";
         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            return mapping.findForward("LicenseError");
         }

         String requestURI = request.getRequestURI();
         String operation = "reset";
         if (requestURI.contains("/mUnlock")) {
            operation = "unlock";
         }

         VerifyUserImpl vuIpml = new VerifyUserImpl();
         JSONObject responseObj = new JSONObject();
         Boolean hideUnlock = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("HIDE_UA_MOBILE"));
         if (operation.equalsIgnoreCase("unlock") && hideUnlock) {
            forward = "Unauthorized";
         } else {
            responseObj = vuIpml.excute(request, operation);
         }

         request.setAttribute("RESPONSE", responseObj);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return mapping.findForward(forward);
   }
}
