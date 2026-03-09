package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.layout.LayoutAction;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class DashboardAction extends LayoutAction {
   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   @Override
   public ActionForward loadLayout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.loadLayout(request, response));
   }

   public ActionForward updateContainers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.updateContainers(request, response));
   }

   @Override
   public ActionForward loadContainers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.loadContainers(request, response));
   }

   @Override
   public ActionForward loadComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.loadComponent(request, response));
   }

   public ActionForward updateSessionAttributes(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.updateSessionAttributes(request, response));
   }

   public ActionForward checkRefreshCompletion(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardAPI servletAPI = DashboardAPI.getInstance();
      return mapping.findForward(servletAPI.checkRefreshCompletion(request, response));
   }
}
