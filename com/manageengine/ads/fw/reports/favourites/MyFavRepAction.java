package com.manageengine.ads.fw.reports.favourites;

import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONObject;

public class MyFavRepAction extends DispatchAction {
   public ActionForward saveLayout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String paramString = request.getParameter("params");

      try {
         if (paramString != null) {
            JSONObject json = new JSONObject(paramString);
            MyFavRepHandler.saveLayout(json);
            request.setAttribute("RESPONSE", "SUCCESS");
         } else {
            request.setAttribute("RESPONSE", "FAILURE");
         }
      } catch (Exception var7) {
         request.setAttribute("RESPONSE", "FAILURE");
      }

      return mapping.findForward("result");
   }

   public ActionForward addCategory(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String paramString = request.getParameter("params");

      try {
         if (paramString != null) {
            JSONObject json = new JSONObject(paramString);
            MyFavRepHandler.addCategory(json);
            request.setAttribute("RESPONSE", "SUCCESS");
         } else {
            request.setAttribute("RESPONSE", "FAILURE");
         }
      } catch (Exception var7) {
         request.setAttribute("RESPONSE", "FAILURE");
      }

      return mapping.findForward("result");
   }

   public ActionForward addReport(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String paramString = request.getParameter("params");

      try {
         if (paramString != null) {
            JSONObject json = new JSONObject(paramString);
            MyFavRepHandler.addReport(json);
            request.setAttribute("RESPONSE", "SUCCESS");
         } else {
            request.setAttribute("RESPONSE", "FAILURE");
         }
      } catch (Exception var7) {
         request.setAttribute("RESPONSE", "FAILURE");
      }

      return mapping.findForward("result");
   }

   public ActionForward deleteReport(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String favRepID = request.getParameter("favRepId");
         if (favRepID != null) {
            MyFavRepHandler.deleteReport(Long.parseLong(favRepID));
         } else {
            String reportId = request.getParameter("reportId");
            MyFavRepHandler.deleteReport(reportId);
         }

         request.setAttribute("RESPONSE", "SUCCESS");
      } catch (Exception var7) {
         request.setAttribute("RESPONSE", "FAILURE");
      }

      return null;
   }

   public ActionForward getDataSource(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject reqParams = request.getParameter("params") != null ? new JSONObject(request.getParameter("params")) : null;
      JSONObject json = MyFavRepHandler.getDataSource();
      if (reqParams != null && reqParams.has("isEmber")) {
         ArrayList<JSONObject> catObj = (ArrayList<JSONObject>)json.get("catObj");
         ArrayList<JSONObject> repObj = (ArrayList<JSONObject>)json.get("repObj");
         JSONArray catObjJsonArray = new JSONArray(catObj);
         JSONArray repObjJsonArray = new JSONArray(repObj);
         json.put("catObj", catObjJsonArray);
         json.put("repObj", repObjJsonArray);
      }

      request.setAttribute("RESPONSE", json.toString());
      return mapping.findForward("result");
   }

   public ActionForward getCategoryList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONArray json = MyFavRepHandler.getAllCategoryList();
      request.setAttribute("RESPONSE", json.toString());
      return mapping.findForward("result");
   }
}
