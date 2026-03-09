package com.manageengine.ads.fw.ha;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class HAAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward restart(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.restart(request, response));
   }

   public ActionForward save(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.save(request, response));
   }

   public ActionForward getHADetails(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.getHADetails(request, response));
   }

   public ActionForward getHASettings(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.getHASettings(request, response));
   }

   public ActionForward restartServer(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.restartServer(request, response));
   }

   public ActionForward installService(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.installService(request, response));
   }

   public ActionForward updateServiceCredentials(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.updateServiceCredentials(request, response));
   }

   public ActionForward updateCredentials(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.updateCredentials(request, response));
   }

   public ActionForward updateHAProductDetails(ActionMapping mapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      HAAPI servletAPI = HAAPI.getInstance();
      return mapping.findForward(servletAPI.updateHAProductDetails(request, response));
   }
}
