package com.manageengine.ads.fw.db.changedb;

import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class ChangeDBAPI extends DispatchAction {
   public static ActionForward changeDB(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return mapping.findForward(servletAPI.changeDB(request, response));
   }

   public static ActionForward checkBCP(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return mapping.findForward(servletAPI.checkBCP(request, response));
   }

   public static ActionForward preValidate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return mapping.findForward(servletAPI.preValidate(request, response));
   }

   public static ActionForward postValidate(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return mapping.findForward(servletAPI.postValidate(request, response));
   }

   public static void changeDataBase(JSONObject params) throws Exception {
      ChangeDBHandler.changeDataBase(params);
   }

   public static String checkBCPFiles() {
      return ChangeDBHandler.checkBCPFiles();
   }

   public static void backupDB() {
      ChangeDBHandler.backupDB();
   }

   public ActionForward getDBSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return actionmapping.findForward(servletAPI.getDBSettings(request, response));
   }

   public ActionForward getMSSQLSettings(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return actionmapping.findForward(servletAPI.getMSSQLSettings(request, response));
   }

   public ActionForward testConnection(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return actionmapping.findForward(servletAPI.testConnection(request, response));
   }

   public ActionForward configurePreCheck(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      return actionmapping.findForward(this.configurePreCheck(request, response, actionform));
   }

   public String configurePreCheck(HttpServletRequest request, HttpServletResponse response, ActionForm actionform) throws Exception {
      try {
         JSONObject requestParams = ServletRequestHandler.getRequestParameters(request);
         JSONObject uploadedFiles = new JSONObject();
         ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
         return servletAPI.configurePreCheck(request, response, requestParams, uploadedFiles);
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public ActionForward configureDB(ActionMapping actionmapping, ActionForm actionform, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ChangeDBServletAPI servletAPI = ChangeDBServletAPI.getInstance();
      return actionmapping.findForward(servletAPI.configureDB(request, response));
   }
}
