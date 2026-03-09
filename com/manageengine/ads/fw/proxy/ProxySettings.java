package com.manageengine.ads.fw.proxy;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class ProxySettings extends DispatchAction {
   public ActionForward proxySettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ProxySettingsAPI servletAPI = ProxySettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.proxySettings(request, response));
   }

   public ActionForward testConnection(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ProxySettingsAPI servletAPI = ProxySettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.testConnection(request, response));
   }

   public ActionForward getProxySettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ProxySettingsAPI servletAPI = ProxySettingsAPI.getInstance();
      return actionmapping.findForward(servletAPI.getProxySettings(request, response));
   }

   public static JSONObject getSettings() {
      return ProxySettingsAPI.getSettings();
   }
}
