package com.manageengine.ads.fw.metrack;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class METrackAction extends DispatchAction {
   public ActionForward getIntegratedProductData(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      METrackAPI servletAPI = METrackAPI.getInstance();
      return mapping.findForward(servletAPI.getIntegratedProductData(request, response));
   }
}
