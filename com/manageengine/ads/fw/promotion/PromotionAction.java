package com.manageengine.ads.fw.promotion;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class PromotionAction extends DispatchAction implements PromotionConstants {
   public ActionForward getFooterPromotion(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      PromotionAPI servletAPI = PromotionAPI.getInstance();
      return mapping.findForward(servletAPI.getFooterPromotion(request, response));
   }

   public ActionForward updatePromotionViewStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      PromotionAPI servletAPI = PromotionAPI.getInstance();
      return mapping.findForward(servletAPI.updatePromotionViewStatus(request, response));
   }

   public ActionForward getPromotionImage(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      PromotionAPI servletAPI = PromotionAPI.getInstance();
      return mapping.findForward(servletAPI.getPromotionImage(request, response));
   }
}
