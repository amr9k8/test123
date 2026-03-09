package com.manageengine.ads.fw.license.promotion;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class LicensePromotionAction extends DispatchAction {
   public ActionForward setStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LicensePromotionAPI servletAPI = LicensePromotionAPI.getInstance();
      return mapping.findForward(servletAPI.setStatus(request, response));
   }

   public ActionForward getLicensePromotionDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      LicensePromotionAPI servletAPI = LicensePromotionAPI.getInstance();
      return mapping.findForward(servletAPI.getLicensePromotionDetails(request, response));
   }

   public ActionForward applyComplementaryLicForUnAppliedComponents(
      ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response
   ) {
      LicensePromotionAPI servletAPI = LicensePromotionAPI.getInstance();
      return mapping.findForward(servletAPI.applyComplementaryLicForUnAppliedComponents(request, response));
   }
}
