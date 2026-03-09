package com.manageengine.ads.fw.i18n.translation;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;

public class TranslationAction extends DispatchAction {
   public ActionForward getResources(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.getResources(request, response));
   }

   public ActionForward modify(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.modify(request, response));
   }

   public ActionForward bulkModify(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.bulkModify(request, response));
   }

   public ActionForward reset(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.reset(request, response));
   }

   public ActionForward resetAll(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.resetAll(request, response));
   }

   public ActionForward getInitValues(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.getInitValues(request, response));
   }

   public ActionForward getModifiedText(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.getModifiedText(request, response));
   }

   public ActionForward getParentText(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.getParentText(request, response));
   }

   public ActionForward getParams(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.getParams(request, response));
   }

   public ActionForward disableNote(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      TranslationAPI servletAPI = TranslationAPI.getInstance();
      return actionmapping.findForward(servletAPI.disableNote(request, response));
   }
}
