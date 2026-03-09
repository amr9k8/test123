package com.manageengine.ads.fw.productsettings;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class ConnectionAction extends DispatchAction {
   public ActionForward getSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ConnectionAPI servletAPI = ConnectionAPI.getInstance();
      return mapping.findForward(servletAPI.getSettings(request, response));
   }

   public ActionForward updateSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      ConnectionAPI servletAPI = ConnectionAPI.getInstance();
      return mapping.findForward(servletAPI.updateSettings(request, response));
   }

   public static void notifyConnectionSettings() throws Exception {
      ConnectionHandler.notifyConnectionSettings();
   }
}
