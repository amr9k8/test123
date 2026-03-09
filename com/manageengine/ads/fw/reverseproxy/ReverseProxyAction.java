package com.manageengine.ads.fw.reverseproxy;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class ReverseProxyAction extends DispatchAction {
   public ActionForward getContextBasedConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.getContextBasedConfig(request, response));
   }

   public ActionForward getPortBasedConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.getPortBasedConfig(request, response));
   }

   public ActionForward saveConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.saveConfig(request, response));
   }

   public ActionForward setEnabled(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.setEnabled(request, response));
   }

   public ActionForward startServer(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.startServer(request, response));
   }

   public ActionForward stopServer(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ReverseProxyAPI servletAPI = ReverseProxyAPI.getInstance();
      return mapping.findForward(servletAPI.stopServer(request, response));
   }
}
