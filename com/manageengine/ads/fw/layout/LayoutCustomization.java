package com.manageengine.ads.fw.layout;

import com.manageengine.ads.fw.common.layout.LayoutCustomizationAPI;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class LayoutCustomization extends DispatchAction {
   public ActionForward addOrUpdateView(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addOrUpdateView(request, response));
   }

   public ActionForward addOrUpdateTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addOrUpdateTab(request, response));
   }

   public ActionForward getAvailableTabs(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getAvailableTabs(request, response));
   }

   public ActionForward addTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addTab(request, response));
   }

   public ActionForward updateTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.updateTab(request, response));
   }

   public ActionForward changeContainerName(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.changeContainerName(request, response));
   }

   public ActionForward getWidgetName(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getWidgetName(request, response));
   }

   public ActionForward getTabName(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getTabName(request, response));
   }

   public ActionForward getComponentsList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getComponentsList(request, response));
   }

   public ActionForward removeTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.removeTab(request, response));
   }

   public ActionForward addOrUpdateComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addOrUpdateComponent(request, response));
   }

   public ActionForward updateWidget(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.updateWidget(request, response));
   }

   public ActionForward addContainer(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addContainer(request, response));
   }

   public ActionForward removeComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.removeComponent(request, response));
   }

   public ActionForward setTabsOrder(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.setTabsOrder(request, response));
   }

   public ActionForward setComponentsOrder(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.setComponentsOrder(request, response));
   }

   public ActionForward getEmptyTabs(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getEmptyTabs(request, response));
   }

   public ActionForward getWidgets(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getWidgets(request, response));
   }

   public ActionForward getAvailableWidgets(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getAvailableWidgets(request, response));
   }

   public ActionForward getWidgetOptions(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getWidgetOptions(request, response));
   }

   public ActionForward updateRefreshInterval(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.updateRefreshInterval(request, response));
   }

   public ActionForward getQuickLinksList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.getQuickLinksList(request, response));
   }

   public ActionForward addOrUpdateQuickLinksComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.addOrUpdateQuickLinksComponent(request, response));
   }

   public ActionForward copyLayout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LayoutCustomizationAPI servletAPI = LayoutCustomizationAPI.getInstance();
      return mapping.findForward(servletAPI.copyLayout(request, response));
   }
}
