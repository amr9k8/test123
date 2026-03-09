package com.manageengine.ads.fw.logforward;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class LogForwardConfigAction extends DispatchAction {
   public ActionForward saveConfig(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.saveConfig(request, response));
   }

   public ActionForward saveProductConfig(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.saveProductConfig(request, response));
   }

   public ActionForward getAllProductEnabledConfig(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.getAllProductEnabledConfig(request, response));
   }

   public ActionForward fetchConfig(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.fetchConfig(request, response));
   }

   public ActionForward fetchProductConfig(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.fetchProductConfig(request, response));
   }

   public ActionForward doEnableDisable(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.doEnableDisable(request, response));
   }

   public ActionForward doProductEnableDisable(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.doProductEnableDisable(request, response));
   }

   public ActionForward canShowSIEM(ActionMapping map, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LogForwardConfigAPI servletAPI = LogForwardConfigAPI.getInstance();
      return map.findForward(servletAPI.canShowSIEM(request, response));
   }
}
