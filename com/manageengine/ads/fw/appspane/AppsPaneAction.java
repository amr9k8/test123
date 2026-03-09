package com.manageengine.ads.fw.appspane;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class AppsPaneAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AppsPaneAPI servletAPI = AppsPaneAPI.getInstance();
      return mapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward getSecurityToken(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AppsPaneAPI servletAPI = AppsPaneAPI.getInstance();
      return mapping.findForward(servletAPI.getSecurityToken(request, response));
   }

   public ActionForward securityTokenValidator(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AppsPaneAPI servletAPI = AppsPaneAPI.getInstance();
      return mapping.findForward(servletAPI.securityTokenValidator(request, response));
   }
}
