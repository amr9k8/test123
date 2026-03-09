package com.adventnet.sym.adsm.common.webclient.mobile.mapp.passwordselfservice;

import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.enrollment.EnrollmentConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.EnrollmentImpl;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeAPI;
import java.util.ArrayList;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class Enrollment extends DispatchAction implements EnrollmentConstants {
   private static Logger logger = Logger.getLogger(Enrollment.class.getName());

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      JSONObject permit = LoginUtil.getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"), true);
      if (permit == null) {
         response.sendRedirect("mErrorPage");
      }

      EnrollmentImpl eImpl = new EnrollmentImpl();
      JSONObject jObject = eImpl.excute(request);
      String forward = (String)jObject.get("FORWARD");
      ADSSPAPIUtil.setResponseObjet(request, jObject);
      if (session.getAttribute("STATUS") != null) {
         jObject.put("STATUS", session.getAttribute("STATUS"));
      }

      String photoPath = CommonUtil.getProfilePhotoPath(request);
      Boolean photoExist = !StringUtil.isEmpty(photoPath);
      jObject.put("PHOTO_EXIST", photoExist);
      if (photoExist) {
         jObject.put("PHOTO_PATH", photoPath);
      }

      session.setAttribute("RESPONSE", jObject);
      return mapping.findForward(forward);
   }

   public ActionForward register(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      EnrollmentImpl eImpl = new EnrollmentImpl();
      JSONObject jObject = new JSONObject();
      HttpSession session = request.getSession();
      String forward = new String();

      try {
         jObject = eImpl.register(request);
         forward = (String)jObject.get("FORWARD");
      } catch (ADSSPException var11) {
         if (var11.getMessage().equalsIgnoreCase("adssp.domain_user.enrollment.status_msg.failure_update_duov4")
            || var11.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
            String url = request.getContextPath() + "/m/mAuthorization.do?isMobile=true";
            jObject.put("LOAD", "N/A");
            jObject.put("REPLACE_LOCATION", url);
            session.invalidate();
            request.getSession().setAttribute("ENROLLMENT_ERROR", var11.getMessage());
            response.sendRedirect(url);
            return null;
         }
      }

      if (!jObject.has("DO_NOT_SET_STATUS_DATA") || !jObject.optBoolean("DO_NOT_SET_STATUS_DATA", false)) {
         session.setAttribute("STATUS", jObject.get("STATUS"));
      }

      if (jObject.has("SEND_RESPONSE_AS_JSON") && jObject.optBoolean("SEND_RESPONSE_AS_JSON", false)) {
         JSONObject responseObject = new JSONObject();
         responseObject.put("MESSAGE_TYPE", jObject.getString("MESSAGE_TYPE"));
         responseObject.put("MESSAGE", jObject.getString("MESSAGE"));
         if (jObject.has("SOURCE") && jObject.getString("SOURCE").equalsIgnoreCase("FIDO_AUTH")) {
            if (jObject.has("CREDENTIAL_ID")) {
               responseObject.put("CREDENTIAL_ID", jObject.getString("CREDENTIAL_ID"));
            }

            if (jObject.has("CREDENTIAL_NAME")) {
               responseObject.put("CREDENTIAL_NAME", jObject.getString("CREDENTIAL_NAME"));
            }
         }

         ClientUtil.setJSONElement(response, responseObject);
         return mapping.findForward(null);
      } else {
         ADSSPAPIUtil.setResponseObjet(request, jObject);
         return mapping.findForward(forward);
      }
   }

   public ActionForward generateBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      JSONObject jObject = new JSONObject();
      JSONObject inputObject = new JSONObject();
      JSONObject backupCodeObject = new JSONObject();
      if ("true".equals(request.getParameter("generateNew"))) {
         inputObject.put("generateNew", true);
      }

      if (!EnrollmentHandler.getForceEnrollStatus((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"), request)) {
         backupCodeObject = BackupVerificationCodeAPI.getInstance().getBackupVerificationCode(inputObject);
      }

      jObject = backupCodeObject != null && backupCodeObject.has("data") ? backupCodeObject.getJSONObject("data").getJSONObject("attributes") : jObject;
      String photoPath = CommonUtil.getProfilePhotoPath(request);
      Boolean photoExist = !StringUtil.isEmpty(photoPath);
      jObject.put("PHOTO_EXIST", photoExist);
      if (photoExist) {
         jObject.put("PHOTO_PATH", photoPath);
      }

      session.setAttribute("RESPONSE", jObject);
      return mapping.findForward("backupCode");
   }

   public ActionForward exportBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      BackupVerificationCodeAPI.getInstance().exportBackupVerificationCode(request, response);
      return mapping.findForward(null);
   }

   public ActionForward emailBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObj = new JSONObject();
      requestObj.put("TO_MAILID", request.getParameter("TO_MAILID"));
      JSONObject responseObj = BackupVerificationCodeAPI.getInstance().emailBackupVerificationCode(requestObj);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      if (responseObj.has("ERROR_MESSAGE")) {
         responseObj.put("STATUS_MESSAGE", rb.getString(responseObj.optString("ERROR_MESSAGE", null)));
         responseObj.put("STATUS_TYPE", 0);
      } else {
         responseObj.put("STATUS_MESSAGE", rb.getString(responseObj.optString("SUCCESS_MESSAGE", null)));
         responseObj.put("STATUS_TYPE", 1);
      }

      ClientUtil.setJSONElement(response, responseObj);
      return mapping.findForward(null);
   }
}
