package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.layout.LayoutCustomization;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;

public class DashboardCustomization extends LayoutCustomization {
   public ActionForward getProductsList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getProductsList(request, response));
   }

   @Override
   public ActionForward getComponentsList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getComponentsList(request, response));
   }

   @Override
   public ActionForward getWidgets(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getWidgets(request, response));
   }

   @Override
   public ActionForward addOrUpdateComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addOrUpdateComponent(request, response));
   }

   @Override
   public ActionForward removeComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.removeComponent(request, response));
   }

   @Override
   public ActionForward addTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addTab(request, response));
   }

   @Override
   public ActionForward removeTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.removeTab(request, response));
   }

   @Override
   public ActionForward updateTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DashboardCustomizationAPI servletAPI = DashboardCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.updateTab(request, response));
   }
}
