package com.manageengine.ads.fw.mail;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class MailSettingsAction extends DispatchAction {
   public ActionForward getMailSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      MailSettingsAPI servletAPI = MailSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.getMailSettings(request, response));
   }

   public static JSONObject getSettings() throws Exception {
      return MailHandler.getSettings();
   }

   public ActionForward sendTestMail(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      MailSettingsAPI servletAPI = MailSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.sendTestMail(request, response));
   }

   public ActionForward saveMailSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      MailSettingsAPI servletAPI = MailSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.saveMailSettings(request, response));
   }

   public static JSONObject parseRequest(HttpServletRequest request) throws Exception {
      JSONObject queryParams = new JSONObject(request.getParameter("MAIL_PROPERTIES"));
      return MailHandler.parseRequest(queryParams, request);
   }
}
