package com.manageengine.ads.fw.roboupdate;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class RoboUpdateAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return actionmapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward checkVersion(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.checkVersion(request, response));
   }

   public ActionForward download(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.download(request, response));
   }

   public ActionForward saveSchedulerSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.saveSchedulerSettings(request, response));
   }

   public ActionForward saveUpdateScheduler(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.saveUpdateScheduler(request, response));
   }

   public ActionForward getUpdateDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      boolean mappingResult = mapping != null && mapping.findForward("result") != null;
      return mapping.findForward(servletAPI.getUpdateDetails(request, response, mappingResult));
   }

   public ActionForward getUpdateHistory(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.getUpdateHistory(request, response));
   }

   public ActionForward savePatchSession(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.savePatchSession(request, response));
   }

   public ActionForward checkPopupNotifier(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.checkPopupNotifier(request, response));
   }

   public ActionForward closePopupNotifier(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.closePopupNotifier(request, response));
   }

   public ActionForward upgradeNow(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.upgradeNow(request, response));
   }

   public ActionForward checkClientProxy(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.checkClientProxy(request, response));
   }

   public ActionForward getRoboupdateDetails(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.getRoboupdateDetails(request, response));
   }

   public ActionForward getPatchDetails(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.getPatchDetails(request, response));
   }

   public ActionForward getPopupNotifierDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      RoboUpdateAPI servletAPI = RoboUpdateAPI.getInstance();
      return mapping.findForward(servletAPI.getPopupNotifierDetails(request, response));
   }
}
