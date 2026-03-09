package com.manageengine.ads.fw.notificationsettings;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class NotificationSettings extends DispatchAction {
   public ActionForward getNotificationSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NotificationSettingsAPI servletAPI = NotificationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.getNotificationSettings(request, response));
   }

   public ActionForward updateNotificationSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NotificationSettingsAPI servletAPI = NotificationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.updateNotificationSettings(request, response));
   }
}
