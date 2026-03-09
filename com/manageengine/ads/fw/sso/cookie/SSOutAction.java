package com.manageengine.ads.fw.sso.cookie;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class SSOutAction extends DispatchAction {
   public ActionForward logout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSOutAPI servletAPI = SSOutAPI.getInstance();
      return mapping.findForward(servletAPI.logout(request, response));
   }

   public ActionForward logoutAll(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSOutAPI servletAPI = SSOutAPI.getInstance();
      return mapping.findForward(servletAPI.logoutAll(request, response));
   }

   public ActionForward isSSOutEnabled(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SSOutAPI servletAPI = SSOutAPI.getInstance();
      return mapping.findForward(servletAPI.isSSOutEnabled(request, response));
   }
}
