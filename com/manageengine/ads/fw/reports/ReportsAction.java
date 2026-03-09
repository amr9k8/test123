package com.manageengine.ads.fw.reports;

import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class ReportsAction extends DispatchAction {
   Logger logger = Logger.getLogger("ADSLogger");

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward getReportDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.getReportDetails(request, response));
   }

   public ActionForward getReportDetailsForModification(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.getReportDetailsForModification(request, response));
   }

   public ActionForward viewReport(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.viewReport(request, response));
   }

   public ActionForward saveReportsDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.saveReportsDetails(request, response));
   }

   public ActionForward updateCustomView(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.updateCustomView(request, response));
   }

   public ActionForward getProductsList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.getProductsList(request, response));
   }

   public ActionForward getCategoriesList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.getCategoriesList(request, response));
   }

   public ActionForward addReportsToCustomView(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.addReportsToCustomView(request, response));
   }

   public ActionForward addCategory(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.addCategory(request, response));
   }

   public ActionForward removeReport(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.removeReport(request, response));
   }

   public ActionForward removeCategory(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.removeCategory(request, response));
   }

   public ActionForward removeCustomTab(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.removeCustomTab(request, response));
   }

   public ActionForward getReportsForCustomization(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.getReportsForCustomization(request, response));
   }

   public ActionForward setTabsOrder(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReportsAPI servletAPI = ReportsAPI.getInstance();
      return mapping.findForward(servletAPI.setTabsOrder(request, response));
   }
}
