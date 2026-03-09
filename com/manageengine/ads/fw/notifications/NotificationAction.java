package com.manageengine.ads.fw.notifications;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class NotificationAction extends DispatchAction {
   public ActionForward getAllNotifications(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      NotificationAPI servletAPI = NotificationAPI.getInstance();
      return mapping.findForward(servletAPI.getAllNotifications(request, response));
   }

   public ActionForward getCriticalNotifications(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      NotificationAPI servletAPI = NotificationAPI.getInstance();
      return mapping.findForward(servletAPI.getCriticalNotifications(request, response));
   }

   public ActionForward getNotification(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      NotificationAPI servletAPI = NotificationAPI.getInstance();
      return mapping.findForward(servletAPI.getNotification(request, response));
   }

   public ActionForward executeAction(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NotificationAPI servletAPI = NotificationAPI.getInstance();
      return mapping.findForward(servletAPI.executeAction(request, response));
   }

   public ActionForward remoteNotification(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NotificationAPI servletAPI = NotificationAPI.getInstance();
      return mapping.findForward(servletAPI.remoteNotification(request, response));
   }
}
