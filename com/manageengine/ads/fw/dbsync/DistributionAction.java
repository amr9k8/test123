package com.manageengine.ads.fw.dbsync;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class DistributionAction extends DispatchAction {
   public ActionForward fetchEvents(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DistributionAPI servletAPI = DistributionAPI.getInstance();
      return mapping.findForward(servletAPI.fetchEvents(request, response));
   }

   public ActionForward synchronizeNow(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      DistributionAPI servletAPI = DistributionAPI.getInstance();
      return mapping.findForward(servletAPI.synchronizeNow(request, response));
   }
}
