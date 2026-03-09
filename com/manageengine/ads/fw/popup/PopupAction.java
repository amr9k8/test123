package com.manageengine.ads.fw.popup;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.popup.datamodel.DataModel;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class PopupAction extends DispatchAction {
   private static Logger out = Logger.getLogger("ADSLogger");

   public ActionForward getConfigData(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         Long popupId = request.getParameter("popupId") != null ? new Long(request.getParameter("popupId")) : 1L;
         PopupSelection popupSelection = PopupSingleton.getInstance().getPopupSelection(popupId);
         JSONObject msgObj = new JSONObject();
         msgObj.put("module", "PopupSelection");
         msgObj.put("objType", "jsonstring");
         msgObj.put("objString", popupSelection.toJSONObject());
         String configData = "[ " + msgObj.toString() + " ]";
         response.setContentType("application/json");
         response.getOutputStream().print(configData);
      } catch (Exception var9) {
         out.log(Level.WARNING, "Exception occured at PopupAction.getConfigData " + var9.getMessage());
      }

      return null;
   }

   public ActionForward getPopupHeader(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      boolean isFlatTheme = Boolean.parseBoolean(request.getParameter("isFlatTheme"));
      String forward = isFlatTheme ? "headerDesignFT" : "headerDesign";
      return mapping.findForward(forward);
   }

   public ActionForward getDataModelUIDesign(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      boolean isFlatTheme = Boolean.parseBoolean(request.getParameter("isFlatTheme"));
      String paramString = request.getParameter("params");
      Integer objViewModelId = null;

      try {
         JSONObject json = new JSONObject(paramString);
         String searchString = (String)json.opt("searchText");
         String domainName = (String)json.opt("domainName");
         if (searchString != null) {
            json.put("searchText", StrUtil.scriptEscapeUtil(StrUtil.decodeURIComponent(searchString)));
         }

         if (domainName != null) {
            json.put("domainName", StrUtil.scriptEscapeUtil(StrUtil.decodeURIComponent(domainName)));
         }

         PopupReqParams popupReqParams = new PopupReqParams(json);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         popupReqParams.setLoginId(loginId);
         objViewModelId = popupReqParams.getViewModelId();
         DataModel iDataModel = PopupManager.getDataModel(popupReqParams);
         request.setAttribute("IDataModel", iDataModel);
      } catch (Exception var14) {
         out.log(Level.WARNING, "Exception occured at PopupAction.getDataModelUIDesign " + var14.getMessage());
      }

      Hashtable hash = PopupSingleton.getInstance().getObjectViewModelInfo(objViewModelId);
      String view = (String)hash.get("TILE_NAME");
      String forward = isFlatTheme ? view + "FT" : view;
      return mapping.findForward(forward);
   }

   public ActionForward getSummaryView(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      boolean isFlatTheme = Boolean.parseBoolean(request.getParameter("isFlatTheme"));
      String forward = isFlatTheme ? "summaryViewFT" : "summaryView";
      String selectedObjects = request.getParameter("selectedObjects");
      selectedObjects = StrUtil.decodeURIComponent(selectedObjects);

      try {
         JSONObject selectedObjectsJSON = new JSONObject(selectedObjects);
         request.setAttribute("selectedObjects", selectedObjectsJSON);
      } catch (Exception var9) {
         out.log(Level.WARNING, "Exception occured at PopupAction.getSummaryView " + var9.getMessage());
      }

      return mapping.findForward(forward);
   }
}
