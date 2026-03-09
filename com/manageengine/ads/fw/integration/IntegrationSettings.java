package com.manageengine.ads.fw.integration;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class IntegrationSettings extends DispatchAction implements IntegrationConstants {
   public ActionForward save(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.save(request, response));
   }

   public ActionForward remove(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.remove(request, response));
   }

   public ActionForward enableDisable(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.enableDisable(request, response));
   }

   public ActionForward synchronizeNow(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.synchronizeNow(request, response));
   }

   public ActionForward getIntegrationSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.getIntegrationSettings(request, response));
   }

   public ActionForward getIntegratedProducts(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return mapping.findForward(servletAPI.getIntegratedProducts(request, response));
   }

   public ActionForward getIntegratedProductsStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IntegrationSettingsAPI servletAPI = IntegrationSettingsAPI.getInstance();
      return mapping.findForward(servletAPI.getIntegratedProductsStatus(request, response));
   }
}
