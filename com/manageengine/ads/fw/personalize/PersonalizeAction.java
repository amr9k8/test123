package com.manageengine.ads.fw.personalize;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.FileActionHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class PersonalizeAction extends DispatchAction {
   public ActionForward unspecified(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
      return actionmapping.findForward(servletAPI.unspecified(request, response));
   }

   public ActionForward getPersonalizeSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
      return actionmapping.findForward(servletAPI.getPersonalizeSettings(request, response));
   }

   public ActionForward personalize(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
      return actionmapping.findForward(this.personalize(request, response, actionform));
   }

   private String personalize(HttpServletRequest request, HttpServletResponse response, ActionForm actionform) {
      try {
         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         JSONObject uploadedFiles = this.getRequestData(request, actionform);
         PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
         return servletAPI.personalize(request, response, requestParams, uploadedFiles);
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public ActionForward updatePersonalizeSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
      return actionmapping.findForward(this.updatePersonalizeSettings(request, response, actionform));
   }

   public String updatePersonalizeSettings(HttpServletRequest request, HttpServletResponse response, ActionForm actionform) throws Exception {
      try {
         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         JSONObject uploadedFiles = this.getRequestData(request, actionform);
         PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
         return servletAPI.updatePersonalizeSettings(request, response, requestParams, uploadedFiles);
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   private JSONObject getRequestData(HttpServletRequest request, ActionForm actionform) {
      JSONObject uploadedFiles = new JSONObject();

      try {
         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         JSONObject logoPath = FileActionHandler.getFileFromRequest(request, actionform, "LOGO_PATH");
         JSONObject faviconPath = FileActionHandler.getFileFromRequest(request, actionform, "FAVICON_PATH");
         uploadedFiles.put("LOGO_PATH", logoPath);
         uploadedFiles.put("FAVICON_PATH", faviconPath);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return uploadedFiles;
   }

   public ActionForward restoreDefaults(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      PersonalizeAPI servletAPI = PersonalizeAPI.getInstance();
      return actionmapping.findForward(servletAPI.restoreDefaults(request, response));
   }
}
