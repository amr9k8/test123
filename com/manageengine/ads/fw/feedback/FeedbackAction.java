package com.manageengine.ads.fw.feedback;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class FeedbackAction extends DispatchAction {
   public ActionForward attachLogs(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.attachLogs(request, response));
   }

   public ActionForward getFeedbackStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.getFeedbackStatus(request, response));
   }

   public ActionForward updateFeedbackSettings(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.updateFeedbackSettings(request, response));
   }

   public ActionForward checkConnectivity(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.checkConnectivity(request, response));
   }

   public ActionForward getProductDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.getProductDetails(request, response));
   }

   public ActionForward submitForm(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.submitForm(request, response));
   }

   public ActionForward submitTalkBack(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.submitTalkBack(request, response));
   }

   public ActionForward loadTalkBack(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      FeedbackAPI servletAPI = FeedbackAPI.getInstance();
      return mapping.findForward(servletAPI.loadTalkBack(request, response));
   }
}
