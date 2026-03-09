package com.manageengine.ads.fw.util.jumpto;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class JumpToAction extends DispatchAction {
   public ActionForward checkServerAvailability(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.checkServerAvailability(request, response));
   }

   public ActionForward getServerStatus(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.getServerStatus(request, response));
   }

   public ActionForward getIntegratedProducts(ActionMapping actionmapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.getIntegratedProducts(request, response));
   }

   public ActionForward pullConnectionResult(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.pullConnectionResult(request, response));
   }

   public ActionForward getIntegratedProductsStatus(ActionMapping actionmapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.getIntegratedProductsStatus(request, response));
   }

   public ActionForward securityTokenValidator(ActionMapping actionmapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JumpToAPI servletAPI = JumpToAPI.getInstance();
      return actionmapping.findForward(servletAPI.securityTokenValidator(request, response));
   }
}
