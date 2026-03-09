package com.manageengine.ads.fw.authentication.twofactor;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSTwoFactorAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward getTwoFactorAuthConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getTwoFactorAuthConfig(request, response));
   }

   public ActionForward getTwoFactorModeConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getTwoFactorModeConfig(request, response));
   }

   public ActionForward getUserEnrollmentConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getUserEnrollmentConfig(request, response));
   }

   public ActionForward deleteEnrolledUsers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.deleteEnrolledUsers(request, response));
   }

   public ActionForward saveTwoFactorModeConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return mapping.findForward(this.saveTwoFactorModeConfig(request, response, form));
   }

   private String saveTwoFactorModeConfig(HttpServletRequest request, HttpServletResponse response, ActionForm form) throws JSONException {
      JSONObject requestParams = null;
      JSONObject fileJson = null;

      try {
         requestParams = ServletRequestHandler.getRequestParameters(request);
         fileJson = FileActionHandler.getFileFromRequest(request, form, "RSA_SD_CONF_PATH");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return servletAPI.saveTwoFactorModeConfig(request, response, requestParams, fileJson);
   }

   public ActionForward setTwoFactorIntegratedProducts(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.setTwoFactorIntegratedProducts(request, response));
   }

   public ActionForward enableDisableTwoFactorAuthConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.enableDisableTwoFactorAuthConfig(request, response));
   }

   public ActionForward getEnrollmentDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getEnrollmentDetails(request, response));
   }

   public ActionForward sendSecretCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.sendSecretCode(request, response));
   }

   public ActionForward verifySecretCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.verifySecretCode(request, response));
   }

   public ActionForward sessionInvalidate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.sessionInvalidate(request, response));
   }

   public ActionForward getSelfEnrollmentConfiguration(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getSelfEnrollmentConfiguration(request, response));
   }

   public ActionForward getSelfEnrollmentDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getSelfEnrollmentDetails(request, response));
   }

   public ActionForward verifySelfEnrollmentSecretCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.verifySelfEnrollmentSecretCode(request, response));
   }

   public ActionForward verifySelfEnrollmentDUOAuth(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.verifySelfEnrollmentDUOAuth(request, response));
   }

   public ActionForward sendSelfEnrollmentSecretCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.sendSelfEnrollmentSecretCode(request, response));
   }

   public ActionForward getUserTrustedBrowsers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getUserTrustedBrowsers(request, response));
   }

   public ActionForward deleteUserTrustedBrowser(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.deleteUserTrustedBrowser(request, response));
   }

   public ActionForward getBackupVerificationCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getBackupVerificationCode(request, response));
   }

   public ActionForward generateBackupVerificationCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.generateBackupVerificationCode(request, response));
   }

   public ActionForward exportBackupVerificationCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.exportBackupVerificationCode(request, response));
   }

   public ActionForward emailBackupVerificationCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.emailBackupVerificationCode(request, response));
   }

   public ActionForward printBackupVerificationCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.printBackupVerificationCode(request, response));
   }

   public ActionForward getTwoFactorAdvancedConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.getTwoFactorAdvancedConfig(request, response));
   }

   public ActionForward saveTwoFactorAdvancedConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSTwoFactorAPI servletAPI = ADSTwoFactorAPI.getInstance();
      return mapping.findForward(servletAPI.saveTwoFactorAdvancedConfig(request, response));
   }
}
