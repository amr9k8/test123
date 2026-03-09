package com.manageengine.ads.fw.iprestriction;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class IPRestrictionAction extends DispatchAction {
   public ActionForward getAllSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IPRestrictionAPI servletAPI = IPRestrictionAPI.getInstance();
      return actionmapping.findForward(servletAPI.getAllSettings(request, response));
   }

   public ActionForward getSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IPRestrictionAPI servletAPI = IPRestrictionAPI.getInstance();
      return actionmapping.findForward(servletAPI.getSettings(request, response));
   }

   public ActionForward saveSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      IPRestrictionAPI servletAPI = IPRestrictionAPI.getInstance();
      return actionmapping.findForward(servletAPI.saveSettings(request, response));
   }
}
