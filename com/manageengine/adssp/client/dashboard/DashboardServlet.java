package com.manageengine.adssp.client.dashboard;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.layout.Layout;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.dashboard.DashboardHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class DashboardServlet {
   private static final Logger LOGGER = Logger.getLogger(DashboardServlet.class.getName());
   private static volatile DashboardServlet instance = null;

   public static DashboardServlet getInstance() {
      if (instance == null) {
         synchronized (DashboardServlet.class) {
            if (instance == null) {
               instance = new DashboardServlet();
            }
         }
      }

      return instance;
   }

   public void initDashboard(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         JSONArray domainList = DomainHandler.getDomainListObject();
         Boolean isLocalUserPermitted = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"));
         if (isLocalUserPermitted) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            JSONObject domainProp = new JSONObject();
            domainProp.put("CLIENT_VALUE", rb.getString("adssp.common.text.adssp.local_user_authentication"));
            domainProp.put("SERVER_VALUE", "localusers.domain");
            domainProp.put("DOMAIN_NAME", "localusers.domain");
            domainProp.put("IS_DEFAULT_DOMAIN", "false");
            domainProp.put("DEFAULT_NAMING_CONTEXT", "localusers.domain");
            domainList.put(domainProp);
         }

         responseObject.put("DOMAIN_LIST", domainList);
         responseObject.put("IS_RHS_HIDDEN", false);
         String selectedDomain = request.getParameter("SELECTED_DOMAIN");
         if (selectedDomain != null && !selectedDomain.isEmpty()) {
            ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId());
            Boolean isLocalUserDomain = "localusers.domain".equalsIgnoreCase(selectedDomain);
            if (isLocalUserDomain && !isLocalUserPermitted || !isLocalUserDomain && !allowedDomainList.contains(selectedDomain)) {
               selectedDomain = "";
            }
         }

         if (selectedDomain == null || selectedDomain.isEmpty()) {
            selectedDomain = DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId());
         }

         Long loginId = UserUtil.getLoginId(request);
         Long userId = UserUtil.getUserId(loginId);
         JSONObject defaultLoading = new JSONObject(
            "{\"tabId\":1,\"ENABLE_MANAGE_DASHBOARD\":true,\"trackRequest\":true,\"ENABLE_EMBED_WIDGET\":true,\"locale\":\"en_US\",\"userId\":"
               + userId
               + ",\"layoutName\":\"ads.home.layout.name.default_layout\",\"ENABLE_MANAGE_RHS\":true,\"isEmber\":true,\"DISABLE_RHS\":true,\"domainName\":\""
               + selectedDomain
               + "\",\"ENABLE_EMBED_DASHBOARD\":true,\"LAYOUT_ID\":1}"
         );
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
         if (locale != null) {
            defaultLoading.put("locale", locale);
         }

         JSONObject containerData = DashboardHandler.getContainerData(request, defaultLoading, false);
         containerData.put("SELECTED_DOMAIN", selectedDomain);
         responseObject.put("CONTAINERS_DATA", containerData);
         responseObject.put("USER_ID", userId);
         JSONObject dashboardWidgetData = DashboardHandler.getDashboardWidgetData(loginId, selectedDomain);
         responseObject.put("DASHBOARD_WIDGET_DATA", dashboardWidgetData);
         responseObject.put("DASHBOARD_WIDGET_DATA_COUNT", dashboardWidgetData.length());
         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, ":: Exception in initDashboard ::" + var13.getMessage(), (Throwable)var13);
      }
   }

   public void loadAllDashboardContainers(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject defaultLoading = new JSONObject(request.getParameter("params"));
         JSONObject containerData = DashboardHandler.getContainerData(request, defaultLoading, true);
         CommonUtil.setResponseText(response, containerData.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in loadAllDashboardContainers ::" + var5.getMessage(), (Throwable)var5);
      }
   }

   public void loadDashboardContainer(HttpServletRequest request, HttpServletResponse response) {
      try {
         DashboardHandler.loadDashboardComponent(request, response);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in loadDashboardContainer ::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public void updateEmbedDashboardDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      ResourceBundleMgr resourceBundleMgr = ResourceBundleMgr.getInstance();

      try {
         Layout layout = new Layout();
         JSONObject params = new JSONObject(request.getParameter("params"));
         String domainName = "";
         if (params.has("UNIQUE_ID")) {
            JSONObject result = Layout.getEmbedDashboardDetails(params.optLong("UNIQUE_ID"));
            domainName = result.optString("DOMAIN_NAME");
         } else if (params.has("domainName")) {
            domainName = params.optString("domainName");
         }

         this.isAuthorizedDomain(domainName);
         params.put("locale", resourceBundleMgr.getLocale(resourceBundleMgr.getClientLocaleId(1L)).toString());
         responseObject = Layout.updateEmbedDashboardDetails(params);
         responseObject.put("ACCESS_URL", AccessURLHandler.getAccessURL());
      } catch (ADSSPException var9) {
         responseObject.put("eSTATUS", StringUtil.isEmpty(var9.getMessage()) ? "adssp.common.text.unexpected_error" : var9.getMessage());
         LOGGER.log(Level.SEVERE, ":: Exception in updateEmbedDashboardDetails ::" + var9.getMessage(), (Throwable)var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in updateEmbedDashboardDetails ::" + var10.getMessage(), (Throwable)var10);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void updateEmbedWidgetDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      ResourceBundleMgr resourceBundleMgr = ResourceBundleMgr.getInstance();

      try {
         Layout layout = new Layout();
         JSONObject params = new JSONObject(request.getParameter("params"));
         String domainName = "";
         if (params.has("UNIQUE_ID")) {
            JSONObject result = Layout.getEmbedWidgetDetails(params.optLong("UNIQUE_ID"));
            domainName = result.optString("DOMAIN_NAME");
         } else if (params.has("domainName")) {
            domainName = params.optString("domainName");
         }

         this.isAuthorizedDomain(domainName);
         params.put("locale", resourceBundleMgr.getLocale(resourceBundleMgr.getClientLocaleId(1L)).toString());
         responseObject = Layout.updateEmbedWidgetDetails(params);
         responseObject.put("ACCESS_URL", AccessURLHandler.getAccessURL());
      } catch (ADSSPException var9) {
         responseObject.put("eSTATUS", StringUtil.isEmpty(var9.getMessage()) ? "adssp.common.text.unexpected_error" : var9.getMessage());
         LOGGER.log(Level.SEVERE, ":: Exception in updateEmbedWidgetDetails ::" + var9.getMessage(), (Throwable)var9);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in updateEmbedWidgetDetails ::" + var10.getMessage(), (Throwable)var10);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void forceAdminPopup(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         responseObject = DashboardHandler.forceAdminAction(requestObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in forceAdminPopup ::" + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void isAuthorizedDomain(String domainName) {
      if (!StringUtil.isEmpty(domainName) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
         throw new ADSSPException("adssp.common.error.not_authorized.title");
      }
   }
}
