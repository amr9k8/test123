package com.manageengine.ads.fw.authentication.smartcard;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONException;
import org.json.JSONObject;

public class SmartCardAction extends DispatchAction implements SmartCardConstants {
   public ActionForward addSmartCardConfiguration(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(this.addSmartCardConfiguration(request, response, form));
   }

   public String addSmartCardConfiguration(HttpServletRequest request, HttpServletResponse response, ActionForm form) throws Exception {
      JSONObject requestParams = null;
      JSONObject certFileJson = null;

      try {
         requestParams = ServletRequestHandler.getRequestParameters(request);
         certFileJson = FileActionHandler.getFileFromRequest(request, form, "cretFileUpload");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return servletAPI.addSmartCardConfiguration(request, response, requestParams, certFileJson);
   }

   public ActionForward updateSmartCardConfiguration(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.updateSmartCardConfiguration(request, response));
   }

   public ActionForward getSmartCardConfiguration(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.getSmartCardConfiguration(request, response));
   }

   public ActionForward showSmartCardConfigured(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.showSmartCardConfigured(request, response));
   }

   public ActionForward showSmartCardConfiguredRows(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.showSmartCardConfiguredRows(request, response));
   }

   public ActionForward deleteSmartCardDetails(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.deleteSmartCardDetails(request, response));
   }

   public ActionForward updateSmartCardStatus(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.updateSmartCardStatus(request, response));
   }

   public ActionForward getSmartCardConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.getSmartCardConfig(request, response));
   }

   public ActionForward getSmartCardTableConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.getSmartCardTableConfig(request, response));
   }

   public ActionForward addSmartCardConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(this.addSmartCardConfig(request, response, form));
   }

   public String addSmartCardConfig(HttpServletRequest request, HttpServletResponse response, ActionForm form) throws JSONException {
      JSONObject requestParams = null;
      JSONObject certFileJson = null;

      try {
         requestParams = ServletRequestHandler.getRequestParameters(request);
         certFileJson = FileActionHandler.getFileFromRequest(request, form, "CERTIFICATE_PATH");
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return servletAPI.addSmartCardConfig(request, response, requestParams, certFileJson);
   }

   public ActionForward updateSmartCardConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.updateSmartCardConfig(request, response));
   }

   public ActionForward deleteSmartCardConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.deleteSmartCardConfig(request, response));
   }

   public ActionForward enableDisableSmartCardConfig(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.enableDisableSmartCardConfig(request, response));
   }

   public ActionForward enableDisableSmartCard(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      SmartCardAPI servletAPI = SmartCardAPI.getInstance();
      return mapping.findForward(servletAPI.enableDisableSmartCard(request, response));
   }
}
