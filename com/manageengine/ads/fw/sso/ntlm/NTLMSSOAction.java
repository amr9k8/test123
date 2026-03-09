package com.manageengine.ads.fw.sso.ntlm;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class NTLMSSOAction extends DispatchAction {
   public ActionForward saveSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.saveSettings(request, response));
   }

   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return actionmapping.findForward("NTLMSSOSettings");
   }

   public ActionForward enableSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.enableSettings(request, response));
   }

   public ActionForward disableSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.disableSettings(request, response));
   }

   public ActionForward getSSOInputs(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSSOInputs(request, response));
   }

   public ActionForward getSSOSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSSOSettings(request, response));
   }

   public ActionForward ssoConfiguration(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      NTLMSSOAPI servletAPI = NTLMSSOAPI.getInstance();
      return actionmapping.findForward(servletAPI.ssoConfiguration(request, response));
   }
}
