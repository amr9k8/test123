package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.ChangePasswordImpl;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.Action;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangePasswordAction extends Action implements ChangePasswordConstants {
   public ActionForward execute(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String forwardPage = "page";
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      JSONObject permit = LoginUtil.getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"), true);
      if (permit == null || !permit.getBoolean("CHANGE_PASSWORD")) {
         response.sendRedirect("mErrorPage");
      }

      Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
      if (!LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate")) {
         forwardPage = isDUAsTech ? "AdminLicenseError" : "DULicenseError";
         return mapping.findForward(forwardPage);
      } else {
         if (isDUAsTech) {
            forwardPage = "adminChangePwd";
         }

         String oldPassword = ClientEncryptionHandler.getPlainText(request.getParameter("oldPassword"), false);
         String newPassword = ClientEncryptionHandler.getPlainText(request.getParameter("newPassword"), false);
         String confirmPassword = ClientEncryptionHandler.getPlainText(request.getParameter("confirmPassword"), false);
         ChangePasswordImpl cImpl = new ChangePasswordImpl();
         JSONObject jObject = cImpl.excute(request, response);
         forwardPage = (String)jObject.get("FORWARD");
         Long loginID = (Long)jObject.get("LOGIN_ID");
         jObject.put("FORCE_ENROLL", EnrollmentHandler.getForceEnrollStatus(loginID, request));
         JSONArray Status = (JSONArray)session.getAttribute("STATUS");
         if (Status != null && Status.length() > 0 && ((JSONObject)Status.get(0)).has("DISPLAY_MESSAGE")) {
            jObject.put("STATUS", Status);
         }

         String photoPath = CommonUtil.getProfilePhotoPath(request);
         Boolean photoExist = !StringUtil.isEmpty(photoPath);
         jObject.put("PHOTO_EXIST", photoExist);
         if (photoExist) {
            jObject.put("PHOTO_PATH", photoPath);
         }

         session.setAttribute("STATUS", (JSONArray)jObject.get("STATUS"));
         session.setAttribute("RESPONSE", jObject);
         JSONArray statusmsg = (JSONArray)jObject.opt("STATUS");
         if (statusmsg.length() != 0) {
            String msg = (String)statusmsg.optJSONObject(0).opt("DISPLAY_MESSAGE");
            if (msg.equals("adssp.custom.error.text.specified_network_password_not_correct")
               || msg.equals("adssp.domain_user.change_pwd.status_msg_success_changed")) {
               request.setAttribute("OLD_PWD", "");
               request.setAttribute("NEW_PWD", "");
               request.setAttribute("CONFIRM_PWD", "");
            } else if (msg.equals("adssp.reset_unlock.accounts.captcha.enter_img_text")) {
               request.setAttribute("OLD_PWD", oldPassword);
               request.setAttribute("NEW_PWD", newPassword);
               request.setAttribute("CONFIRM_PWD", confirmPassword);
            } else {
               request.setAttribute("OLD_PWD", oldPassword);
               request.setAttribute("NEW_PWD", "");
               request.setAttribute("CONFIRM_PWD", "");
            }
         }

         return mapping.findForward(forwardPage);
      }
   }
}
