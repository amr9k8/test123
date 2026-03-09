package com.adventnet.sym.adsm.common.webclient.api;

import com.manageengine.ads.fw.layout.LayoutAction;
import com.manageengine.ads.fw.layout.LayoutBean;
import com.manageengine.ads.fw.layout.customization.TabsHandler;
import com.manageengine.ads.fw.taglib.LayoutTag;
import com.manageengine.adssp.server.dashboard.DashboardHandler;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.json.JSONObject;

public class GetDashboard extends LayoutAction {
   Logger out = Logger.getLogger("ADSLogger");

   public ActionForward loadContainers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         LayoutBean layout = new LayoutBean();
         JSONObject layoutDataModel = layout.getLayout(params.getLong("userId"), null);
         Long layoutId = layoutDataModel.getLong("LAYOUT_ID");
         Long tabId = TabsHandler.getDefaultTabId(layoutId);
         if (params.has("isEmber") && params.getBoolean("isEmber")) {
            JSONObject adsLHSContainers = DashboardHandler.getContainerData(layout, request, params, tabId, true);
            response.getWriter().write(adsLHSContainers.toString());
            return null;
         }

         LayoutTag layoutTag = new LayoutTag();
         layoutTag.loadConfiguration(new boolean[0]);
         layoutTag.setResourceBundleBaseName("adssp/ApplicationResources");
         params.put("tabId", tabId);
         params.put("layoutTagId", layoutTag.getUniqueLayoutTagId());
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return mapping.findForward("lhsContainers");
   }

   public ActionForward loadComponent(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) {
      return mapping.findForward(DashboardHandler.loadDashboardComponent(request, response));
   }
}
