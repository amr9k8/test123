package com.manageengine.ads.fw.dashboard;

import com.manageengine.ads.fw.authentication.ADSDefaultAuthenticator;
import com.manageengine.ads.fw.authentication.AuthObject;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import com.manageengine.ads.fw.common.layout.ContainerOptions;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutAPI;
import com.manageengine.ads.fw.common.layout.LayoutUtil;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.dashboard.constants.ChartConstants;
import com.manageengine.ads.fw.dashboard.errorhandling.ADSLayoutErrorHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.layout.Container;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.HashMap;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FwDashboardAPI extends DashboardAPI {
   private static volatile FwDashboardAPI instance = null;
   private static final Logger LOGGER = Logger.getLogger(FwDashboardAPI.class.getName());
   private static LayoutAPI layoutAPI = new LayoutAPI();
   public static HashMap<Long, HashMap<Long, String>> tabIdVsDefaultDomain = new HashMap<>();

   public static FwDashboardAPI getInstance() {
      if (instance == null) {
         synchronized (FwDashboardAPI.class) {
            if (instance == null) {
               instance = new FwDashboardAPI();
            }
         }
      }

      return instance;
   }

   @Override
   public String loadLayout(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         boolean isDashboardRequest = DashboardHandler.isDashboardRequest(params);
         if (isDashboardRequest) {
            boolean isFullScreen = params.getJSONObject("rhsTab").getJSONObject("fullScreen").optBoolean("show", false);
            if (isFullScreen && !params.has("TAB_ID")) {
               params.put("TAB_ID", params.getJSONObject("rhsTab").getJSONObject("fullScreen").getJSONObject("currentTab").optLong("TAB_ID"));
            }

            AuthObject authObject = (AuthObject)request.getSession().getAttribute("AUTH_OBJECT");
            String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
               ? ADSDomainHandler.getDefaultDomainName()
               : authObject.getDomainName();
            params.put("layoutDomainName", domainName);
            FwDashboardHandler.addTabToDashboard(params);
            JSONArray domainData = new JSONArray();
            Long layoutId = DashboardHandler.getLayoutId(params.getLong("userId"));
            Long tabID = params.optLong("TAB_ID", TabsHandler.getTabIdWithLowestPriority(layoutId));
            if (FwDashboardHandler.showDomainComponent(tabID)) {
               domainData = FwDashboardHandler.getHeaderDetailsBasedOnTab(request, tabID);
               if (domainData.isEmpty() && tabIdVsDefaultDomain.containsKey(tabID)) {
                  tabIdVsDefaultDomain.remove(tabID);
               }
            }

            JSONObject promotionalComponent = FwDashboardHandler.getPromotionalContent(tabID);
            if (!promotionalComponent.isEmpty() && promotionalComponent.optBoolean("IS_VALID_PROMOTION", false)) {
               request.setAttribute("promotionContent", promotionalComponent);
               request.setAttribute("isPromotionAvailable", true);
            }

            if (!promotionalComponent.isEmpty() && promotionalComponent.optBoolean("IS_ERROR_BANNER")) {
               request.setAttribute("isErrorBannerRequired", true);
               request.setAttribute("errorBannerDetails", promotionalComponent);
            } else {
               request.setAttribute("isErrorBannerRequired", false);
            }

            request.setAttribute("isFwDashboardRequest", true);
            request.setAttribute("parentAppName", CommonUtil.getParentAppName());
            request.setAttribute("setHeaderFromRequest", true);
            request.setAttribute("component", "domain-selection");
            request.setAttribute("headerData", domainData);
            request.setAttribute("layoutDomainName", domainName);
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            return layoutAPI.loadLayout(request, response);
         }

         super.loadLayout(request, response);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Unable to Load Layout", (Throwable)var14);
      }

      return null;
   }

   @Override
   public String loadContainers(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         boolean isDashboardRequest = DashboardHandler.isDashboardRequest(params);
         if (isDashboardRequest) {
            String layoutId = params.optString("LAYOUT_ID");
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
            if (Long.parseLong(layoutId) != loginLayoutId) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            } else {
               Long tabId = params.optLong("tabId");
               JSONObject promotionalComponent = FwDashboardHandler.getPromotionalContent(tabId);
               if (!promotionalComponent.isEmpty() && promotionalComponent.optBoolean("IS_PROMOTION_NEEDED", false)) {
                  if (!promotionalComponent.optBoolean("IS_ERROR_BANNER")) {
                     promotionalComponent.getJSONObject("DATA").put("TAB_ID", tabId);
                     com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, promotionalComponent.toString());
                     return null;
                  }

                  request.setAttribute("errorBannerDetails", promotionalComponent);
                  request.setAttribute("isErrorBannerRequired", true);
               }

               JSONArray domainData = new JSONArray();
               if (FwDashboardHandler.showDomainComponent(tabId)) {
                  domainData = FwDashboardHandler.getHeaderDetailsBasedOnTab(request, tabId);
                  if (domainData.isEmpty() && tabIdVsDefaultDomain.containsKey(tabId)) {
                     tabIdVsDefaultDomain.remove(tabId);
                  }
               }

               request.setAttribute("isFwDashboardRequest", true);
               request.setAttribute("setHeaderFromRequest", true);
               request.setAttribute("component", "domain-selection");
               request.setAttribute("headerData", domainData);
               return layoutAPI.loadContainers(request, response);
            }
         } else {
            return super.loadContainers(request, response);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Unable to Load Containers", (Throwable)var11);
         return null;
      }
   }

   @Override
   public String loadComponent(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject layoutParams = new JSONObject(request.getParameter("params"));
         boolean isDashboardRequest = DashboardHandler.isDashboardRequest(layoutParams);
         if (!isDashboardRequest || layoutParams.optBoolean("IS_RHS", false)) {
            return super.loadComponent(request, response);
         }

         String layoutId = layoutParams.optString("LAYOUT_ID");
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         layoutParams.put("isFwDashboardRequest", true);
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         Long containerID = layoutParams.optLong("containerId");
         JSONObject containerParams = FwDashboardHandler.getPointProductContainerDetails(containerID);
         JSONObject errorParams = new JSONObject();
         Long tabID = layoutParams.optLong("tabId", 0L);
         tabID = tabID == 0L ? layoutParams.optLong("TAB_ID") : tabID;
         if (!containerParams.isEmpty()) {
            layoutParams.put("isFwDashboardRequest", false);
            Properties properties = new Properties();
            if (layoutParams.has("isEmbedDashboard")) {
               DashboardAPI.setEmbedDashboardParams(properties, layoutParams.getLong("userId"));
            }

            if (tabID > 0L && tabIdVsDefaultDomain.containsKey(tabID) && tabIdVsDefaultDomain.get(tabID).size() > 0) {
               layoutParams.put("domainName", tabIdVsDefaultDomain.get(tabID).get(containerParams.optLong("PRODUCT_ID")));
            } else {
               AuthObject authObject = (AuthObject)request.getSession().getAttribute("AUTH_OBJECT");
               String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
                  ? ADSDomainHandler.getDefaultDomainName()
                  : authObject.getDomainName();
               layoutParams.put("domainName", domainName);
            }

            Long pointProductId = containerParams.optLong("PRODUCT_ID");
            String productTagName = com.manageengine.ads.fw.common.util.CommonUtil.getProductTagName(pointProductId, true);
            layoutParams.put("containerId", containerParams.optString("POINT_PRODUCT_CONTAINER_ID"));
            String productType = LayoutUtil.productsMap.get(pointProductId).getString("PRODUCT_TYPE");
            boolean isTimeBasedProduct = FwDashboardHandler.isTimeBasedProduct(productType);
            if (isTimeBasedProduct) {
               FwDashboardHandler.setDateInRequest(layoutParams);
            }

            if (FwDashboardHandler.requiresDisplayDateFormat(pointProductId)) {
               FwDashboardHandler.setDateInRequest(layoutParams);
               JSONObject dateObject = layoutParams.optJSONObject("DATE");
               layoutParams.put("startDate", dateObject.optString("startDate"));
               layoutParams.put("endDate", dateObject.optString("endDate"));
            }

            FwDashboardHandler.setTabProperties(layoutParams, pointProductId, tabID);
            properties.put("params", layoutParams);
            layoutParams.put("PRODUCT_TYPE", productType);
            layoutParams.put("DEFAULT_DOMAIN", containerParams.optString("DEFAULT_DOMAIN"));
            layoutParams.put("WIDGET_PRODUCT_ID", pointProductId);
            FwDashboardHandler.fwDashboardAdapter.customizeWidgetLoadRequest(layoutParams, properties);
            layoutParams.remove("WIDGET_PRODUCT_ID");
            errorParams.put("PRODUCT_ID", pointProductId);
            errorParams.put("RESOURCE_BUNDLE", rb);
            errorParams.put("IS_FW_DASHBOARD_REQUEST", layoutParams.getBoolean("isFwDashboardRequest"));
            FwDashboardHandler.getProductStatus(errorParams);
            if (errorParams.has("ERROR_CODE")) {
               JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
               JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
               return null;
            }

            JSONObject apiResponse = FwDashboardHandler.getAPIResponse(containerParams.optLong("PRODUCT_ID"), "LOAD_DASHBOARD_COMPONENT", properties);
            new JSONObject();
            if (apiResponse.has("ERROR_MESSAGE")) {
               JSONObject var51 = FwDashboardHandler.getHTMLComponentForFwDashboard(apiResponse);
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, var51.toString());
               return null;
            }

            if (apiResponse.has("ERROR_CODE")) {
               JSONObject var50 = FwDashboardHandler.createHTMLComponentForFwDashboard(rb.getString(apiResponse.optString("STATUS_MESSAGE")));
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, var50.toString());
               return null;
            }

            if (apiResponse.isEmpty()) {
               JSONObject var49 = FwDashboardHandler.getHTMLComponentForFwDashboard(new JSONObject());
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, var49.toString());
               return null;
            }

            if (apiResponse.has("responseString")) {
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, apiResponse.optString("responseString"));
               return null;
            }

            com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, apiResponse.toString());
            return null;
         }

         HttpSession session = request.getSession();
         if (!layoutParams.has("isRefreshed")) {
            String domainName = session.getAttribute("domainName") != null ? session.getAttribute("domainName").toString() : null;
            layoutParams.put("domainName", domainName);
         }

         JSONObject componentDetails = WidgetOptions.getComponentProductData(layoutParams.getLong("containerId"));
         Long productId = componentDetails.getLong("PRODUCT_ID");
         String productTagNamex = com.manageengine.ads.fw.common.util.CommonUtil.getProductTagName(productId, true);
         errorParams = new JSONObject();
         errorParams.put("PRODUCT_ID", productId);
         errorParams.put("RESOURCE_BUNDLE", rb);
         errorParams.put("IS_FW_DASHBOARD_REQUEST", layoutParams.getBoolean("isFwDashboardRequest"));
         FwDashboardHandler.getProductStatus(errorParams);
         if (errorParams.has("ERROR_CODE")) {
            JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
            JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
            return null;
         }

         Properties params = new Properties();
         if (layoutParams.has("isEmbedDashboard")) {
            DashboardAPI.setEmbedDashboardParams(params, layoutParams.getLong("userId"));
         }

         JSONObject containerOptions = new ContainerOptions().getDataModel(layoutParams.getLong("containerId"));
         JSONObject containerType = containerOptions.getJSONObject("TYPE");
         String type = null;
         String color = null;
         if (containerType.length() != 0) {
            type = containerType.getJSONObject(((String)containerType.keys().next()).toString()).optString("TYPE");
            color = containerType.getJSONObject(((String)containerType.keys().next()).toString()).optString("CHART_COLOR");
            layoutParams.put("type", type);
         }

         layoutParams.put("containerOptions", containerOptions);
         layoutParams.put("MAPPING_KEY", componentDetails.get("MAPPING_KEY"));
         layoutParams.put("WIDGET_PRODUCT_ID", componentDetails.optLong("PRODUCT_ID"));
         Long containerId = layoutParams.getLong("containerId");
         if (layoutParams.has("duration")) {
            layoutParams.put("duration", layoutParams.optString("duration"));
         }

         layoutParams.put("containerDataModel", new Container().getDataModel(containerId));
         layoutParams.getJSONObject("containerDataModel").remove("CONTAINER_NAME");
         layoutParams.remove("containerId");
         Long tabId = layoutParams.optLong("tabId", 0L);
         tabId = tabId == 0L ? layoutParams.optLong("TAB_ID") : tabId;
         if (tabId > 0L
            && tabIdVsDefaultDomain.containsKey(tabId)
            && tabIdVsDefaultDomain.get(tabId).size() > 0
            && tabIdVsDefaultDomain.get(tabId).containsKey(productId)) {
            layoutParams.put("domainName", tabIdVsDefaultDomain.get(tabId).get(productId));
         } else {
            AuthObject authObject = (AuthObject)session.getAttribute("AUTH_OBJECT");
            String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
               ? ADSDomainHandler.getDefaultDomainName()
               : authObject.getDomainName();
            layoutParams.put("domainName", domainName);
         }

         params.put("params", layoutParams);
         layoutParams.remove("rhsTab");
         layoutParams.remove("containerOptions");
         layoutParams.remove("TAB_ID");
         FwDashboardHandler.fwDashboardAdapter.customizeWidgetLoadRequest(layoutParams, params);
         layoutParams.remove("WIDGET_PRODUCT_ID");
         JSONObject responseAPIJSON = new JSONObject();

         try {
            try {
               responseAPIJSON = FwDashboardHandler.getAPIResponse(productId, "LOAD_DASHBOARD_COMPONENT", params);
               if (responseAPIJSON == null || responseAPIJSON.isEmpty()) {
                  if (FwDashboardHandler.isIncompatibleWidget(productId)) {
                     errorParams.put("ERROR_CODE", "00000012");
                  }

                  if (!errorParams.has("ERROR_CODE")) {
                     errorParams = new JSONObject();
                     errorParams.put("ERROR_CODE", "00000016");
                     errorParams.put("PRODUCT_ID", productId);
                  }

                  JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
                  JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
                  return null;
               }

               if (responseAPIJSON.has("ERROR_MESSAGE")) {
                  JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(responseAPIJSON);
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
                  return null;
               }

               if (responseAPIJSON.has("ERROR_CODE")) {
                  String errorCode = responseAPIJSON.optString("ERROR_CODE");
                  errorParams = new JSONObject();
                  errorParams.put("PRODUCT_ID", productId);
                  if (responseAPIJSON.has("domainName")) {
                     errorParams.put("DOMAIN_NAME", responseAPIJSON.optString("domainName"));
                  } else if (tabIdVsDefaultDomain.get(tabID) != null && tabIdVsDefaultDomain.get(tabID).get(productId) != null) {
                     errorParams.put("DOMAIN_NAME", tabIdVsDefaultDomain.get(tabId).get(productId));
                  } else if (!errorParams.has("domainName")) {
                     errorParams.put("DOMAIN_NAME", errorParams.optString("domainName"));
                  }

                  errorParams.put("RESOURCE_BUNDLE", rb);
                  errorParams.put("ERROR_CODE", errorCode);
                  JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
                  JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
                  return null;
               }

               boolean isDataAvailable = responseAPIJSON.has("RAW_DATA")
                  ? responseAPIJSON.getJSONObject("RAW_DATA").optBoolean("MULTI_CHART")
                     || responseAPIJSON.getJSONObject("RAW_DATA").optJSONArray("ROWS", new JSONArray()).length() > 0
                  : false;
               if (isDataAvailable) {
                  responseAPIJSON.put("CONTAINER_ID", containerId);
                  responseAPIJSON.getJSONObject("RAW_DATA").put("type", type);
                  responseAPIJSON.getJSONObject("RAW_DATA").put("color", color);
                  type = ChartConstants.CHART_TYPES.contains(type) ? DashboardWidgetTypes.getChartModuleName() : type;
                  String generatorClass = DashboardWidgetTypes.valueOf(type).getGeneratorClass();
                  WhitelistedReflectionHandler whitelistedReflectionHandler = new WhitelistedReflectionHandler();
                  Class classToInvoke = whitelistedReflectionHandler.forName(generatorClass, "", "com.manageengine.ads.fw.common.layout.ComponentGenerator");
                  ComponentGenerator componentGenerator = (ComponentGenerator)classToInvoke.newInstance();
                  JSONObject componentModel = componentGenerator.generate(responseAPIJSON.getJSONObject("RAW_DATA"), rb);
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, componentModel.toString());
               } else {
                  if (FwDashboardHandler.isIncompatibleWidget(productId)) {
                     errorParams.put("ERROR_CODE", "00000012");
                  }

                  if (errorParams.has("ERROR_CODE")) {
                     JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
                     JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
                     com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
                  } else {
                     JSONObject data = new JSONObject();
                     data.put("MESSAGE", rb.getString("ads.home.layout.container.component_no_data_avail"));
                     JSONObject htmlComponent = FwDashboardHandler.getHTMLComponentForFwDashboard(data);
                     com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, htmlComponent.toString());
                  }
               }
            } catch (Exception var31) {
               if (FwDashboardHandler.isIncompatibleWidget(productId)) {
                  errorParams.put("ERROR_CODE", "00000012");
               }

               if (errorParams.has("ERROR_CODE")) {
                  JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
                  JSONObject responseData = FwDashboardHandler.getHTMLComponentForFwDashboard(errorComponentDetails);
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseData.toString());
               } else {
                  com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseAPIJSON.toString());
                  LOGGER.log(Level.SEVERE, "Invalid API Response Data", (Throwable)var31);
               }
            }
         } catch (Exception var32) {
            AtomicBoolean isI18NResolved = new AtomicBoolean(false);
            String errorMessage = DashboardAPI.getInstance().constructErrorMessage(var32, isI18NResolved, productId);
            JSONObject componentErrorMessage = DashboardAPI.getComponentErrorMessage(errorMessage, rb);
            JSONObject data = new JSONObject();
            data.put("MESSAGE", componentErrorMessage.getJSONObject("DATA").getString("COMPONENT_ERROR_MESSAGE"));
            JSONObject htmlComponent = FwDashboardHandler.getHTMLComponentForFwDashboard(data);
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, htmlComponent.toString());
            LOGGER.log(Level.SEVERE, "Unable to receive component response", (Throwable)var32);
         }
      } catch (Exception var33) {
         LOGGER.log(Level.SEVERE, "Unable to load Component", (Throwable)var33);
      }

      return null;
   }

   public String getAllWidgets(HttpServletRequest request, HttpServletResponse response) throws JSONException, BaseStatusCode {
      try {
         Properties apiProperties = new Properties();
         JSONObject params = new JSONObject();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         AuthObject authObject = (AuthObject)request.getSession().getAttribute("AUTH_OBJECT");
         String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
            ? ADSDomainHandler.getDefaultDomainName()
            : authObject.getDomainName();
         params.put("domainName", domainName);
         JSONObject requestParams = new JSONObject(request.getParameter("request"));
         Long productId = requestParams.optLong("POINT_PRODUCT_ID");
         String productTagName = com.manageengine.ads.fw.common.util.CommonUtil.getProductTagName(productId, true);
         JSONObject responseObject = new JSONObject();
         if (!CommonUtil.isProductIntegrated(productId)) {
            responseObject.put("COMPONENT_UNAVAILABLE", true);
            responseObject.put("COMPONENT_ERROR_MESSAGE", rb.getString("ads.restapi.error.product_not_integrated"));
         } else if (!Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))) {
            responseObject.put("COMPONENT_UNAVAILABLE", true);
            responseObject.put("COMPONENT_ERROR_MESSAGE", "Component Down");
         } else {
            params.put("REQUIRED_MODULES", FwDashboardHandler.getModulesForPointProduct(productId));
            params.put("isFwDashboardRequest", true);
            params.put("request", requestParams);
            apiProperties.setProperty("isFwDashboardRequest", String.valueOf(true));
            apiProperties.setProperty("params", String.valueOf(params));
            FwDashboardHandler.fwDashboardAdapter.customizeWidgetAdditionRequest(params, apiProperties);

            try {
               responseObject = FwDashboardHandler.getAPIResponse(productId, "GET_ALL_WIDGETS", apiProperties);
            } catch (Exception var13) {
               LOGGER.log(Level.INFO, "Exception While getting available widgets", (Throwable)var13);
            }

            if (responseObject.isEmpty() || !responseObject.optString("ERROR_CODE").isEmpty()) {
               responseObject.put("COMPONENT_UNAVAILABLE", true);
               responseObject.put(
                  "COMPONENT_ERROR_MESSAGE",
                  rb.getString(responseObject.optString("STATUS_MESSAGE", rb.getString("ads.home.layout.dashboard.widget_unavailable")))
               );
            }
         }

         com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseObject.toString());
         return null;
      } catch (Exception var14) {
         throw BaseStatusCode.getBaseStatusCode(4000);
      }
   }

   public String getComponentsList(HttpServletRequest request, HttpServletResponse response) {
      JSONArray componentsList = DashboardHandler.getProductsList("GET_ALL_WIDGETS");
      if (componentsList.isEmpty()) {
         JSONObject responseObject = new JSONObject();
         responseObject.put("NO_CHILD_PRODUCTS", true);
         responseObject.put("COMPONENT_ERROR_MESSAGE", "No components available");
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      } else {
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, componentsList.toString());
      }

      return null;
   }

   public String addWidget(HttpServletRequest request, HttpServletResponse response) throws BaseStatusCode {
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject reqJsonObject = new JSONObject(request.getParameter("request"));
         String layoutId = reqJsonObject.optString("LAYOUT_ID");
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         FwDashboardHandler.addContainerForPointProduct(reqJsonObject);
         FwDashboardHandler.setDurationsForPointProductContainer(reqJsonObject);
      } catch (Exception var8) {
         throw BaseStatusCode.getBaseStatusCode(4001);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseBuilder.getResponse());
      return null;
   }

   public String getWidgetOptions(HttpServletRequest request, HttpServletResponse response) throws BaseStatusCode {
      try {
         Long containerID = Long.valueOf(request.getParameter("CONTAINER_ID"));
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONObject containerOptions = WidgetOptions.getWidgetOptionsForComponentProduct(containerID);
         Long productId = containerOptions.optLong("POINT_PRODUCT_ID");
         String productTagName = com.manageengine.ads.fw.common.util.CommonUtil.getProductTagName(productId, true);
         if (!CommonUtil.isProductIntegrated(productId)) {
            containerOptions.put("COMPONENT_UNAVAILABLE", true);
            containerOptions.put("COMPONENT_ERROR_MESSAGE", rb.getString("ads.restapi.error.product_not_integrated"));
         } else if (!Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))) {
            containerOptions.put("COMPONENT_UNAVAILABLE", true);
            containerOptions.put("COMPONENT_ERROR_MESSAGE", "Component Down");
         }

         String graphType = containerOptions.optString("GRAPH_TYPE");
         containerOptions.put("IS_GRAPH", DashboardWidgetTypes.isChartModule(graphType));
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, containerOptions.toString());
         return null;
      } catch (Exception var9) {
         throw BaseStatusCode.getBaseStatusCode(4002);
      }
   }

   public String updateEditedWidget(HttpServletRequest request, HttpServletResponse response) throws BaseStatusCode {
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject widgetParams = new JSONObject(request.getParameter("request"));
         String layoutId = widgetParams.optString("LAYOUT_ID");
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         FwDashboardHandler.updateEditedWidgetForPointProduct(widgetParams);
         if (widgetParams.has("durations")) {
            FwDashboardHandler.updateDurationsForPointProductContainer(widgetParams);
         }
      } catch (Exception var8) {
         throw BaseStatusCode.getBaseStatusCode(4003);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseBuilder.getResponse());
      return null;
   }

   public String deleteAllWidgetsRelatedToPointProduct(HttpServletRequest request, HttpServletResponse response) {
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         JSONObject params = new JSONObject(request.getParameter("request"));
         String layoutId = params.optString("LAYOUT_ID");
         Long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         Long pointProductId = params.optLong("POINT_PRODUCT_ID");
         FwDashboardHandler.deleteAllWidgetsRelatedToPointProduct(pointProductId);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Unable to delete all the widgets", (Throwable)var8);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseBuilder.getResponse());
      return null;
   }

   @Override
   public String loadHeaderContainers(HttpServletRequest request, HttpServletResponse response) {
      try {
         return layoutAPI.loadHeaderContainers(request, response);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while loading header containers", (Throwable)var4);
         return null;
      }
   }

   public String addInCompatibleTabToDashboard(HttpServletRequest request, HttpServletResponse response) {
      try {
         AuthObject authObject = (AuthObject)request.getSession().getAttribute("AUTH_OBJECT");
         String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
            ? ADSDomainHandler.getDefaultDomainName()
            : authObject.getDomainName();
         JSONObject layoutParams = new JSONObject(request.getParameter("params"));
         layoutParams.put("layoutDomainName", domainName);
         JSONObject responseObject = FwDashboardHandler.addInCompatibleTab(layoutParams);
         if (responseObject != null) {
            com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseObject.toString());
         } else {
            LOGGER.log(Level.INFO, "No response obtained from Child Product");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while adding backward tab", (Throwable)var7);
      }

      return null;
   }

   public String addOrUpdateTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         String responseType = request.getParameter("RESPONSE_TYPE");
         if (CommonUtil.isDemo()) {
            if (responseType != null && responseType.equalsIgnoreCase("JSON")) {
               JSONObject responseObject = new JSONObject();
               responseObject.put("OPERATION_NOT_ALLOWED_DEMO", true);
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseObject.toString());
            } else {
               CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
            }
         } else {
            String tabId = request.getParameter("TAB_ID");
            String tabName = request.getParameter("TAB_NAME");
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            String isCustomTab = request.getParameter("IS_CUSTOM");
            if (isCustomTab == null) {
               isCustomTab = "true";
            }

            if (tabId != null) {
               TabsHandler.updateTab(layoutId, Long.parseLong(tabId), tabName);
            } else if (Boolean.parseBoolean(isCustomTab)) {
               tabId = String.valueOf(TabsHandler.addTab(layoutId, tabName));
            } else {
               tabId = String.valueOf(TabsHandler.addTemplateToTab(layoutId, tabName, Long.valueOf(request.getParameter("DASHBOARD_ID")), null, true));
            }

            if (responseType != null && responseType.equalsIgnoreCase("JSON")) {
               JSONObject responseObject = new JSONObject();
               responseObject.put("TAB_ID", tabId);
               com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, responseObject.toString());
            } else {
               CommonUtil.setResponseText(response, tabId);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at FWDashboardAPI : ", (Throwable)var12);
      }

      return null;
   }

   public String handleDashboardAction(HttpServletRequest request, HttpServletResponse response) {
      try {
         Properties apiProperties = new Properties();
         JSONObject params = new JSONObject(request.getParameter("request"));
         JSONObject apiParam = FwDashboardHandler.getDashboardActionApiParam(params);
         apiProperties.setProperty("params", apiParam.toString());
         JSONObject apiResponse = FwDashboardHandler.getAPIResponse(params.getLong("productID"), "DASHBOARD_OPERATION_HANDLER", apiProperties);
         com.manageengine.ads.fw.common.util.CommonUtil.setResponseJSON(response, apiResponse.toString());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurs at handleDashboardAction", (Throwable)var7);
      }

      return null;
   }
}
