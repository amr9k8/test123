package com.manageengine.ads.fw.captcha;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class CaptchaAction extends DispatchAction {
   public ActionForward getCaptchaSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      CaptchaAPI servletAPI = CaptchaAPI.getInstance();
      return mapping.findForward(servletAPI.getCaptchaSettings(request, response));
   }

   public static ActionForward updateCaptchaSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      CaptchaAPI servletAPI = CaptchaAPI.getInstance();
      return mapping.findForward(servletAPI.updateCaptchaSettings(request, response));
   }
}
