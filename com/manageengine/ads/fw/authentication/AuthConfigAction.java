package com.manageengine.ads.fw.authentication;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class AuthConfigAction extends DispatchAction {
   public ActionForward getBlockUserSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AuthConfigAPI servletAPI = AuthConfigAPI.getInstance();
      return mapping.findForward(servletAPI.getBlockUserSettings(request, response));
   }

   public ActionForward updateBlockUserSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      AuthConfigAPI servletAPI = AuthConfigAPI.getInstance();
      return mapping.findForward(servletAPI.updateBlockUserSettings(request, response));
   }
}
