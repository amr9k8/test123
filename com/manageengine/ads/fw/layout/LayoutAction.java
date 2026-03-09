package com.manageengine.ads.fw.layout;

import com.manageengine.ads.fw.common.layout.LayoutAPI;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class LayoutAction extends DispatchAction {
   public ActionForward getAllLayoutUnderGroup(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.getAllLayoutUnderGroup(request, response));
   }

   public ActionForward loadLayout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.loadLayout(request, response));
   }

   public ActionForward loadContainers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.loadContainers(request, response));
   }

   public ActionForward loadHeaderContainers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.loadHeaderContainers(request, response));
   }

   public ActionForward loadComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.loadComponent(request, response));
   }

   public ActionForward loadWidget(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.loadWidget(request, response));
   }

   public static String loadComponent(JSONObject params, HttpServletRequest request, HttpServletResponse response) {
      return LayoutAPI.loadComponent(params, request, response);
   }

   public ActionForward getUnusedWidgetDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.getUnusedWidgetDetails(request, response));
   }

   public ActionForward updateEmbedWidgetDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.updateEmbedWidgetDetails(request, response));
   }

   public ActionForward getEmbedWidgetDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.getEmbedWidgetDetails(request, response));
   }

   public ActionForward updateEmbedDashboardDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.updateEmbedDashboardDetails(request, response));
   }

   public ActionForward getEmbedDashboardDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutAPI servletAPI = LayoutAPI.getInstance();
      return mapping.findForward(servletAPI.getEmbedDashboardDetails(request, response));
   }
}
