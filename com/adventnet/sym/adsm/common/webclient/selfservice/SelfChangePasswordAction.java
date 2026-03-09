package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.ChangePasswordImpl;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.json.JSONObject;

public class SelfChangePasswordAction extends Action implements ChangePasswordConstants {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String forwardPage = "page";
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
      if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate")) {
         forwardPage = isDUAsTech ? "AdminLicenseError" : "DULicenseError";
         return mapping.findForward(forwardPage);
      } else {
         if (isDUAsTech) {
            forwardPage = "adminChangePwd";
         }

         String oldPassword = request.getParameter("oldPassword");
         ChangePasswordImpl cImpl = new ChangePasswordImpl();
         JSONObject jObject = cImpl.excute(request, response);
         forwardPage = (String)jObject.get("FORWARD");
         request.setAttribute("RESPONSE", jObject);
         request.setAttribute("OLD_PWD", oldPassword);
         return mapping.findForward(forwardPage);
      }
   }

   public static void postAction(HttpServletRequest request, Long policyId, String domainName, String loginName) throws Exception {
      ChangePasswordImpl.postAction(request, policyId, domainName, loginName);
   }

   public static String getPwdPolicy(HttpServletRequest request, String loginName, String domainName) {
      return ChangePasswordImpl.getPwdPolicy(request, loginName, domainName);
   }
}
