package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.authentication.AuthObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.LayoutCustomizationAPI;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.layout.customization.TabsHandler;
import com.manageengine.ads.fw.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class DashboardCustomizationAPI extends LayoutCustomizationAPI {
   private static final Logger LOGGER = Logger.getLogger(DashboardCustomizationAPI.class.getName());
   private static volatile DashboardCustomizationAPI instance = null;

   public static DashboardCustomizationAPI getInstance() {
      if (instance == null) {
         synchronized (DashboardCustomizationAPI.class) {
            if (instance == null) {
               instance = new DashboardCustomizationAPI();
            }
         }
      }

      return instance;
   }

   public String getProductsList(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray productsList = DashboardHandler.getProductsList();
         CommonUtil.setResponseText(response, productsList.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting product list : ", (Throwable)var4);
      }

      return null;
   }

   @Override
   public String getComponentsList(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray productsList = DashboardHandler.getProductsList();
         CommonUtil.setResponseText(response, productsList.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting components list : ", (Throwable)var4);
      }

      return null;
   }

   @Override
   public String getWidgets(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject params = new JSONObject(request.getParameter("params"));
         long productId = params.getLong("COMPONENT_ID");
         long tabId = params.getLong("tabId");

         try {
            try {
               params.getLong("domainName");
               HttpSession session = request.getSession();
               AuthObject authObject = (AuthObject)session.getAttribute("AUTH_OBJECT");
               String domainName = authObject.getDomainName().equals(ADSAuthenticator.ADS_AUTHENTICATION)
                  ? ADSDomainHandler.getDefaultDomainName()
                  : authObject.getDomainName();
               params.put("domainName", domainName);
            } catch (Exception var20) {
               JSONObject domainNameList = new JSONObject(params.optString("domainName", new JSONObject().toString()));
               if (domainNameList.has(DashboardHandler.getProductType(productId))) {
                  params.put("domainName", domainNameList.optString(DashboardHandler.getProductType(productId), null));
               } else {
                  HttpSession sessionx = request.getSession();
                  AuthObject authObjectx = (AuthObject)sessionx.getAttribute("AUTH_OBJECT");
                  String domainNamex = authObjectx.getDomainName().equals(ADSAuthenticator.ADS_AUTHENTICATION)
                     ? ADSDomainHandler.getDefaultDomainName()
                     : authObjectx.getDomainName();
                  params.put("domainName", domainNamex);
               }
            }
         } catch (Exception var21) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting widgets : ", (Throwable)var21);
         }

         ArrayList<String> usedWidgetsList = DashboardHandler.getUsedWidgetsList(productId, tabId);
         params.putOpt("USED_WIDGETS", usedWidgetsList);
         params.put("MODULE_PLACEHOLDER", 1L);
         Properties apiParams = new Properties();
         apiParams.put("params", params.toString());

         try {
            RestAPI api = new RestAPI();
            api.execute(productId, "GET_WIDGET_DETAILS", apiParams);
            if (!api.isResponseAvailable()) {
               throw new Exception("00000010");
            }

            String responseText = api.getResponseText();
            new JSONObject();

            JSONObject var35;
            try {
               var35 = new JSONObject(responseText);
            } catch (Exception var18) {
               responseText = rb.getString(responseText);
               CommonUtil.setResponseText(response, responseText);
               return null;
            }

            Iterator<?> keys = var35.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (var35.get(key) instanceof JSONObject) {
                  JSONObject widgetObj = var35.getJSONObject(key);
                  widgetObj.put("WIDGET_ID", key);
                  widgetObj.put("WIDGET_NAME", widgetObj.getJSONObject("COMPONENTDETAILS").optString("COMPONENT_DISPLAY_NAME", null));
                  var35.put(key, widgetObj);
               }
            }

            responseText = var35.toString();
            CommonUtil.setResponseText(response, responseText);
         } catch (Exception var19) {
            Exception e = var19;
            JSONObject responseObj = null;
            String errorMessage = null;

            try {
               responseObj = new JSONObject(e.getMessage());
               if (responseObj.has("ERROR_CODE") && responseObj.has("STATUS_MESSAGE") && responseObj.has("SEVERITY")) {
                  errorMessage = responseObj.optString("STATUS_MESSAGE", null);
               }
            } catch (Exception var17) {
               errorMessage = "ads.restapi.error.service_unavailable";
               LOGGER.log(Level.SEVERE, "Exception in constructErrorMessage :", (Throwable)var17);
            }

            CommonUtil.setResponseText(response, rb.getString(errorMessage));
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting widgets : ", (Throwable)var22);
      }

      return null;
   }

   @Override
   public String addOrUpdateComponent(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject result = new JSONObject();
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long userId = UserHandler.getUserId();
         String layoutName = "LAYOUT_" + userId;
         Long layoutId = DashboardHandler.getLayoutId(userId, layoutName);
         if (params.has("CONTAINER_ID")) {
            long containerId = params.getLong("CONTAINER_ID");
            String containerName = params.optString("CONTAINER_NAME", null);
            long tabId = params.getLong("TAB_ID");
            WidgetsHandler.editContainerName(layoutId, containerId, containerName);
            DashboardHandler.updateEmbedWidgetName(tabId, containerId, containerName);
            result.put("sStatus", rb.getString("ads.common.text.updated_successfully"));
         } else {
            var data = (JSONObject & JSONObject)params.get("DATA");
            result = DashboardHandler.addComponent(layoutId, params.getLong("TAB_ID"), data);
         }

         CommonUtil.setResponseText(response, result.toString());
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred while doing operations in component : ", (Throwable)var14);
      }

      return null;
   }

   @Override
   public String removeComponent(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         long containerId = Long.valueOf(request.getParameter("CONTAINER_ID"));
         WidgetsHandler.removeComponent(containerId);
         result.put("sStatus", rb.getString("ads.admin.dashboard.customization.remove_success_message"));
         CommonUtil.setResponseText(response, result.toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while removing component : ", (Throwable)var7);
      }

      return null;
   }

   @Override
   public String addTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         String tabName = request.getParameter("TAB_NAME");
         Long userId = UserHandler.getUserId();
         String layoutName = "LAYOUT_" + userId;
         Long layoutId = DashboardHandler.addLayout(layoutName, userId);
         long tabId = TabsHandler.addTab(layoutId, tabName);
         JSONArray tabDetails = DashboardHandler.getTabList(Long.valueOf(request.getParameter("LAYOUT_ID")), userId);
         JSONArray customTabDetails = DashboardHandler.getTabList(layoutId);

         for (int i = 0; i < customTabDetails.length(); i++) {
            tabDetails.put(customTabDetails.getJSONObject(i));
         }

         CommonUtil.setResponseText(response, tabDetails.toString());
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while adding tab : ", (Throwable)var12);
      }

      return null;
   }

   @Override
   public String removeTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         long tabId = Long.valueOf(request.getParameter("TAB_ID"));
         JSONArray list = DashboardHandler.getContainerList(tabId);
         if (list.length() > 0) {
            for (int i = 0; i < list.length(); i++) {
               long containerId = list.getLong(i);
               WidgetsHandler.removeComponent(containerId);
            }
         }

         Long userId = UserHandler.getUserId();
         String layoutName = "LAYOUT_" + userId;
         long layoutId = DashboardHandler.getLayoutId(userId, layoutName);
         TabsHandler.removeTab(layoutId, tabId);
         JSONArray tabDetails = DashboardHandler.getTabList(Long.valueOf(request.getParameter("LAYOUT_ID")), userId);
         JSONArray customTabDetails = DashboardHandler.getTabList(layoutId);

         for (int i = 0; i < customTabDetails.length(); i++) {
            tabDetails.put(customTabDetails.getJSONObject(i));
         }

         CommonUtil.setResponseText(response, tabDetails.toString());
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occurred while removing tab : ", (Throwable)var13);
      }

      return null;
   }

   @Override
   public String updateTab(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         long tabId = Long.valueOf(request.getParameter("TAB_ID"));
         Long userId = UserHandler.getUserId();
         String layoutName = "LAYOUT_" + userId;
         long layoutId = DashboardHandler.getLayoutId(userId, layoutName);
         String tabName = request.getParameter("TAB_NAME");
         tabId = TabsHandler.updateTab(layoutId, tabId, tabName);
         result.put("sStatus", rb.getString("ads.common.text.updated_successfully"));
         CommonUtil.setResponseText(response, result.toString());
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating tab : ", (Throwable)var12);
      }

      return null;
   }
}
