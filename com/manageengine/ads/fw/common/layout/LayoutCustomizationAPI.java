package com.manageengine.ads.fw.common.layout;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetOptions;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.layout.webTab.WebTabHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.response.ResponseType;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.IOException;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class LayoutCustomizationAPI {
   private static final Logger LOGGER = Logger.getLogger(LayoutCustomizationAPI.class.getName());
   private static volatile LayoutCustomizationAPI instance = null;

   public static LayoutCustomizationAPI getInstance() {
      if (instance == null) {
         synchronized (LayoutCustomizationAPI.class) {
            if (instance == null) {
               instance = new LayoutCustomizationAPI();
            }
         }
      }

      return instance;
   }

   public String addOrUpdateView(HttpServletRequest request, HttpServletResponse response) {
      try {
         String layoutId = request.getParameter("LAYOUT_ID");
         String layoutName = request.getParameter("LAYOUT_NAME");
         String layoutDesc = request.getParameter("LAYOUT_DESC");
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         if (layoutId != null) {
            CustomizationHandler.addOrUpdateLayout(layoutName, layoutDesc, Long.parseLong(layoutId));
         } else {
            CustomizationHandler.addOrUpdateLayout(layoutName, layoutDesc, null);
         }

         CommonUtil.setResponseText(response, "LAYOUT_UDPATED");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var8);
      }

      return null;
   }

   public String addOrUpdateTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         String responseType = request.getParameter("RESPONSE_TYPE");
         Boolean isWebTab = Boolean.FALSE;
         if (CommonUtil.isDemo()) {
            if (responseType != null && responseType.equalsIgnoreCase("JSON")) {
               response.getWriter().write(new JSONObject().put("OPERATION_NOT_ALLOWED_DEMO", true).toString());
            } else {
               CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
            }
         } else {
            String tabId = request.getParameter("TAB_ID");
            String tabName = StringUtil.decodeURIComponent(request.getParameter("TAB_NAME"));
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            if (request.getParameter("IS_WEB_TAB") != null) {
               isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(layoutId);
            }

            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId && !isWebTab) {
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
               LayoutAdapter layoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
               tabId = String.valueOf(
                  TabsHandler.addTemplateToTab(
                     layoutId, tabName, Long.valueOf(request.getParameter("DASHBOARD_ID")), null, layoutAdapter.isTabVsTemplateMappingNeeded()
                  )
               );
            }

            if (responseType != null && responseType.equalsIgnoreCase("JSON")) {
               responseBuilder.addKeyPair("TAB_ID", tabId);
               requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
            } else {
               CommonUtil.setResponseText(response, tabId);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var15);
      }

      return null;
   }

   public String getAvailableTabs(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray dashboards = TabsHandler.getAllDashboards(rb);
         responseBuilder.addKeyPair("DATA", dashboards);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var7);
      }

      return null;
   }

   public String addTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String tabName = request.getParameter("TAB_NAME");
         Long layoutId = Long.valueOf(request.getParameter("LAYOUT_ID"));
         if (!layoutId.equals(CustomizationHandler.getLoginUserLayoutId(layoutId))) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         long tabId = TabsHandler.addTab(layoutId, tabName);
         JSONArray tabDetails = TabsHandler.getLayoutTabsDetails(layoutId, tabId, rb);
         CommonUtil.setResponseJSON(response, tabDetails.toString());
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var9);
      }

      return null;
   }

   public String updateTab(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, new JSONObject().put("OPERATION_NOT_ALLOWED_DEMO", true).toString());
         } else {
            long tabId = Long.valueOf(request.getParameter("TAB_ID"));
            Long layoutId = Long.valueOf(request.getParameter("LAYOUT_ID"));
            boolean isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(layoutId);
            if (!layoutId.equals(CustomizationHandler.getLoginUserLayoutId(layoutId)) && !isWebTab) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            String tabName = StringUtil.decodeURIComponent(request.getParameter("TAB_NAME"));
            TabsHandler.updateTab(layoutId, tabId, tabName);
            result.put("sStatus", "Updated successfully");
            responseBuilder.setCustomResponse(result);
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var11);
      }

      return null;
   }

   public String changeContainerName(HttpServletRequest request, HttpServletResponse response) {
      try {
         String conId = request.getParameter("CONTAINER_ID");
         String conName = request.getParameter("CONTAINER_NAME");
         long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
         if (layoutId != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         WidgetsHandler.editContainerName(layoutId, Long.parseLong(conId), conName);
         CommonUtil.setResponseText(response, "CONTAINER_RENAMED");
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var9);
      }

      return null;
   }

   public String getWidgetName(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
         String conId = request.getParameter("CONTAINER_ID");
         String conName = WidgetsHandler.getContainerDetails(Long.parseLong(conId), "CONTAINER_NAME");
         boolean isTranslationNeeded = Boolean.parseBoolean(WidgetsHandler.getContainerDetails(Long.parseLong(conId), "IS_TRANSLATION_NEEDED"));
         conName = isTranslationNeeded ? i18n.getString(conName) : conName;
         CommonUtil.setResponseText(response, conName);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var7);
      }

      return null;
   }

   public String getTabName(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
         String tabId = request.getParameter("TAB_ID");
         String tabName = TabsHandler.getTabDetails(Long.parseLong(tabId), "TAB_NAME");
         boolean isTranslationNeeded = Boolean.parseBoolean(TabsHandler.getTabDetails(Long.parseLong(tabId), "IS_TRANSLATION_NEEDED"));
         if (isTranslationNeeded) {
            CommonUtil.setResponseText(response, i18n.getString(tabName));
         } else {
            CommonUtil.setResponseText(response, tabName);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var7);
      }

      return null;
   }

   public String getComponentsList(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray componentsList = new JSONArray();
         CommonUtil.setResponseText(response, componentsList.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var4);
      }

      return null;
   }

   public String removeTab(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, new JSONObject().put("OPERATION_NOT_ALLOWED_DEMO", true).toString());
         } else {
            ADSResourceBundle rb = I18N.getInstance().getBundle(request);
            long tabId = Long.parseLong(request.getParameter("TAB_ID"));
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            boolean isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(layoutId);
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId && !isWebTab) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            TabsHandler.removeTab(layoutId, tabId);
            JSONArray tabDetails = TabsHandler.getLayoutTabsDetails(layoutId, null, rb);
            responseBuilder.addKeyPair("DATA", tabDetails);
            requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var14);
      }

      return null;
   }

   public String addOrUpdateComponent(HttpServletRequest request, HttpServletResponse response) {
      try {
         String layoutId = request.getParameter("LAYOUT_ID");
         String conName = request.getParameter("CONTAINER_NAME");
         String tabId = request.getParameter("TAB_ID");
         String comId = request.getParameter("COMPONENT_ID");
         String conSize = request.getParameter("CONTAINER_SIZE");
         String pHolder = request.getParameter("PLACEHOLDER");
         String validDurations = request.getParameter("DURATIONS");
         String invalidDurations = request.getParameter("DURATIONS_INVALID");
         String isUpdate = request.getParameter("isUpdate");
         String[] compDurationsValid = null;
         String[] compDurationsInvalid = null;
         JSONObject durations = new JSONObject();
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         if (validDurations != null) {
            compDurationsValid = validDurations.split(",");
            durations.put("VALID", compDurationsValid);
         }

         if (invalidDurations != null) {
            compDurationsInvalid = invalidDurations.split(",");
            durations.put("INVALID", compDurationsInvalid);
         }

         long cId = -1L;
         JSONObject result = new JSONObject();
         if (isUpdate.equalsIgnoreCase("true")) {
            cId = Long.parseLong(request.getParameter("CONTAINER_ID"));
            WidgetOptions.setDurations(durations);
         } else if (pHolder.equals("1")) {
            cId = WidgetsHandler.addComponent(loginLayoutId, Long.parseLong(tabId), Long.parseLong(comId), Long.parseLong(conSize), durations);
            result.put("PLACEHOLDER", "LHS");
         } else {
            cId = WidgetsHandler.addComponentToRHS(Long.parseLong(layoutId), Long.parseLong(comId), Long.parseLong(conSize));
            result.put("PLACEHOLDER", "RHS");
         }

         result.put("CONTAINER_ID", cId);
         WidgetsHandler.editContainerName(Long.parseLong(layoutId), cId, conName);
         CommonUtil.setResponseJSON(response, result.toString());
      } catch (BaseStatusCode var21) {
         BaseStatusCode e = var21;

         try {
            if (e.getOrgStatusCode() == 10000L) {
               CommonUtil.setResponseText(response, "WIDGET_LIMIT_EXCEEDED");
            }
         } catch (Exception var20) {
            LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var20);
         }

         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var21);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var22);
      }

      return null;
   }

   public String updateWidget(HttpServletRequest request, HttpServletResponse response) {
      ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
      requestHandler.setContentType(ResponseType.APPLICATIONJSON);
      ResponseBuilder responseBuilder = new ResponseBuilder();

      try {
         String layoutId = request.getParameter("LAYOUT_ID");
         boolean isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(Long.valueOf(layoutId));
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId && !isWebTab) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            responseBuilder.setCustomStatusMsg("ads.common.status.hacking_attempt");
         } else {
            String containerName = StringUtil.decodeURIComponent(request.getParameter("CONTAINER_NAME"));
            JSONObject updateWidgetParams = new JSONObject();
            updateWidgetParams.put("LAYOUT_ID", layoutId);
            updateWidgetParams.put("TAB_ID", request.getParameter("TAB_ID"));
            updateWidgetParams.put("CONTAINER_NAME", containerName);
            updateWidgetParams.put("X_COORDINATE", request.getParameter("X_COORDINATE"));
            updateWidgetParams.put("Y_COORDINATE", request.getParameter("Y_COORDINATE"));
            updateWidgetParams.put("COMPONENT_ID", request.getParameter("COMPONENT_ID"));
            updateWidgetParams.put("HEIGHT", request.getParameter("HEIGHT"));
            updateWidgetParams.put("WIDTH", request.getParameter("WIDTH"));
            updateWidgetParams.put("COLOR", request.getParameter("COLOR"));
            updateWidgetParams.put("GRAPH_TYPE", request.getParameter("GRAPH_TYPE"));
            updateWidgetParams.put("PLACEHOLDER", request.getParameter("PLACEHOLDER"));
            updateWidgetParams.put("MODULE_ID", request.getParameter("MODULE_ID"));
            updateWidgetParams.put("WIDGET_TYPE", request.getParameter("WIDGET_TYPE"));
            String moduleName = request.getParameter("MODULE_NAME");
            if (moduleName != null) {
               updateWidgetParams.put("MODULE_ID", WidgetOptions.getModuleId(moduleName));
            }

            Long containerId = Long.parseLong(request.getParameter("CONTAINER_ID"));
            updateWidgetParams.put("CONTAINER_ID", containerId);
            WidgetsHandler.updateComponent(updateWidgetParams, null);
            JSONObject result = new JSONObject();
            result.put("CONTAINER_ID", containerId);
            WidgetsHandler.editContainerName(Long.parseLong(layoutId), containerId, containerName);
            responseBuilder.setResponse(result);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while updating widget : ", (Throwable)var15);
         responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
      }

      try {
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (IOException var14) {
         LOGGER.log(Level.SEVERE, "Exception : ", (Throwable)var14);
      }

      return null;
   }

   public String addContainer(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         String layoutId = request.getParameter("LAYOUT_ID");
         Boolean isWebTab = Boolean.valueOf(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(Long.valueOf(layoutId));
         long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
         if (Long.parseLong(layoutId) != loginLayoutId && !isWebTab) {
            LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
            CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
            return null;
         }

         JSONObject addWidgetParams = new JSONObject();
         addWidgetParams.put("LAYOUT_ID", layoutId);
         addWidgetParams.put("TAB_ID", request.getParameter("TAB_ID"));
         addWidgetParams.put("CONTAINER_NAME", StringUtil.decodeURIComponent(request.getParameter("CONTAINER_NAME")));
         addWidgetParams.put("X_COORDINATE", request.getParameter("X_COORDINATE"));
         addWidgetParams.put("Y_COORDINATE", request.getParameter("Y_COORDINATE"));
         addWidgetParams.put("COMPONENT_ID", request.getParameter("COMPONENT_ID"));
         addWidgetParams.put("HEIGHT", request.getParameter("HEIGHT"));
         addWidgetParams.put("WIDTH", request.getParameter("WIDTH"));
         addWidgetParams.put("COLOR", request.getParameter("COLOR"));
         addWidgetParams.put("GRAPH_TYPE", request.getParameter("GRAPH_TYPE"));
         addWidgetParams.put("PLACEHOLDER", request.getParameter("PLACEHOLDER"));
         addWidgetParams.put("MODULE_ID", request.getParameter("MODULE_ID"));
         String widgetUid = request.getParameter("WIDGET_UID");
         if (widgetUid != null) {
            addWidgetParams.put("WIDGET_UID", widgetUid);
         }

         String moduleName = request.getParameter("MODULE_NAME");
         if (moduleName != null) {
            addWidgetParams.put("MODULE_ID", WidgetOptions.getModuleId(moduleName));
         }

         Long containerId = WidgetsHandler.addContainer(addWidgetParams);
         JSONObject result = new JSONObject();
         result.put("CONTAINER_ID", containerId);
         responseBuilder.setCustomResponse(result);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (BaseStatusCode var15) {
         BaseStatusCode e = var15;

         try {
            CommonUtil.setResponseJSON(response, new JSONObject().put("STATUS_CODE", e.getOrgStatusCode()).put("STATUS_MSG", e.getDisplayText()).toString());
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var14);
         }

         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var15);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var16);
      }

      return null;
   }

   public String removeComponent(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            String layoutId = request.getParameter("LAYOUT_ID");
            String tabId = request.getParameter("TAB_ID");
            String containerId = request.getParameter("CONTAINER_ID");
            boolean isWebTab = Boolean.valueOf(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(Long.valueOf(layoutId));
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(Long.parseLong(layoutId));
            if (Long.parseLong(layoutId) != loginLayoutId && !isWebTab) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            if (tabId != null) {
               WidgetsHandler.removeComponent(Long.parseLong(layoutId), Long.parseLong(tabId), Long.parseLong(containerId), false);
            } else {
               WidgetsHandler.removeComponent(Long.parseLong(layoutId), null, Long.parseLong(containerId), true);
            }

            CommonUtil.setResponseText(response, containerId);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var9);
      }

      return null;
   }

   public String setTabsOrder(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            JSONArray tabDetails = new JSONArray(request.getParameter("order"));
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            boolean isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(layoutId);
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId && !isWebTab) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            TabsHandler.setTabsPriority(layoutId, tabDetails);
            CommonUtil.setResponseText(response, "TABS_ORDER_UPDATED");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var9);
      }

      return null;
   }

   public String setComponentsOrder(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            JSONArray containerDetails = new JSONArray(request.getParameter("order"));
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            long tabId = Long.parseLong(request.getParameter("TAB_ID"));
            boolean isLHS = Boolean.parseBoolean(request.getParameter("IS_LHS"));
            boolean isWebtab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB")) && WebTabHandler.hasEditAccess(layoutId);
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId && !isWebtab) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            WidgetsHandler.setContainersSizeAndOrder(layoutId, tabId, containerDetails, isLHS);
            CommonUtil.setResponseText(response, "CONTAINERS_ORDER_UPDATED");
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var12);
      }

      return null;
   }

   public String getEmptyTabs(HttpServletRequest request, HttpServletResponse response) {
      try {
         long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
         if (request.getParameter("TAB_ID") != null) {
            long tabId = Long.parseLong(request.getParameter("TAB_ID"));
            boolean isEmpty = TabsHandler.isEmptyTab(tabId);
            CommonUtil.setResponseText(response, String.valueOf(isEmpty));
         } else {
            JSONObject tabs = TabsHandler.getEmptyTabs(layoutId);
            CommonUtil.setResponseText(response, tabs.toString());
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var8);
      }

      return null;
   }

   public String getWidgets(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject modules = WidgetOptions.getModules();
         Iterator itr = modules.keys();
         JSONObject subModulesLeft = new JSONObject();
         JSONObject subModulesRight = new JSONObject();
         JSONObject subModulesCommon = new JSONObject();
         JSONObject unusedModules = new JSONObject();
         Long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));

         while (itr.hasNext()) {
            String mid = (String)itr.next();
            subModulesLeft.put(mid, WidgetOptions.getUnusedSubModules(Long.parseLong(mid), layoutId, 1L));
            subModulesRight.put(mid, WidgetOptions.getUnusedSubModules(Long.parseLong(mid), layoutId, 2L));
            subModulesCommon.put(mid, WidgetOptions.getUnusedSubModules(Long.parseLong(mid), layoutId, 3L));
         }

         unusedModules.put("LEFT", subModulesLeft);
         unusedModules.put("RIGHT", subModulesRight);
         unusedModules.put("COMMON", subModulesCommon);
         CommonUtil.setResponseJSON(response, unusedModules.toString());
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var11);
      }

      return null;
   }

   public String getAvailableWidgets(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         JSONArray modules = null;
         Long tabId = null;
         Boolean isWebTab = Boolean.parseBoolean(request.getParameter("IS_WEB_TAB"));
         LayoutAdapter customLayoutAdapter = (LayoutAdapter)ObjectFactory.getInstance().getImpl("LAYOUT_ADAPTER_IMPL_CLASS");
         if (isWebTab) {
            modules = customLayoutAdapter.getCustomWidgetModule();
         } else {
            tabId = Long.parseLong(request.getParameter("TAB_ID"));
            modules = WidgetOptions.getCustomizableModule();
         }

         JSONArray requiredSubModules = new JSONArray(request.getParameter("SUB_MODULES"));
         JSONObject unusedComponents = new JSONObject();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);

         for (int i = 0; i < modules.length(); i++) {
            JSONObject module = modules.getJSONObject(i);
            Long moduleId = (Long)module.get("MODULE_ID");

            for (int j = 0; j < requiredSubModules.length(); j++) {
               LayoutSubModules layoutSubModule = LayoutSubModules.getModule(requiredSubModules.optString(j, null));
               JSONObject temp = unusedComponents.optJSONObject(layoutSubModule.name());
               if (temp == null) {
                  temp = new JSONObject();
               }

               JSONArray componentList = WidgetOptions.getUnusedComponents(moduleId, tabId, layoutSubModule, rb);
               customLayoutAdapter.filterComponents(componentList, isWebTab, module.optString("NAME"));
               temp.put(moduleId.toString(), componentList);
               unusedComponents.put(layoutSubModule.name(), temp);
            }
         }

         unusedComponents.put("MODULES", modules);
         responseBuilder.setCustomResponse(unusedComponents);
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var19);
      }

      return null;
   }

   public String getWidgetOptions(HttpServletRequest request, HttpServletResponse response) {
      try {
         ClientRequestHandler requestHandler = new ClientRequestHandler(request, response);
         requestHandler.setContentType(ResponseType.APPLICATIONJSON);
         ResponseBuilder responseBuilder = new ResponseBuilder();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         responseBuilder.setCustomResponse(WidgetEditHandler.getEditWidgetDetails(Long.parseLong(request.getParameter("CONTAINER_ID")), rb));
         requestHandler.writeResponse(responseBuilder.resolveStatusMsg(requestHandler.getLocale()).getResponse());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var6);
      }

      return null;
   }

   public String updateRefreshInterval(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (CommonUtil.isDemo()) {
            CommonUtil.setResponseText(response, "OPERATION_NOT_ALLOWED_DEMO");
         } else {
            long layoutId = Long.parseLong(request.getParameter("LAYOUT_ID"));
            long refreshInterval = Long.parseLong(request.getParameter("REFRESH_INTERVAL"));
            long loginLayoutId = CustomizationHandler.getLoginUserLayoutId(layoutId);
            if (layoutId != loginLayoutId) {
               LOGGER.log(Level.WARNING, "Hacking attempt - Dashboard Layout");
               CommonUtil.setResponseText(response, "HACKING_ATTEMPT");
               return null;
            }

            Layout.updateLayoutRefreshInterval(layoutId, refreshInterval);
            CommonUtil.setResponseText(response, "REFRESH_INTERVAL_UPDATED");
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var9);
      }

      return null;
   }

   public String getQuickLinksList(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject ret = new JSONObject();
         CommonUtil.setResponseJSON(response, ret.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var4);
      }

      return null;
   }

   public String addOrUpdateQuickLinksComponent(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject ret = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         JSONObject params = new JSONObject(request.getParameter("params"));
         Long userId = params.getLong("USER_ID");
         Long layoutId = params.getLong("LAYOUT_ID");
         String containerName = params.optString("WIDGET_NAME", null);
         JSONArray qLIds = params.getJSONArray("QUICK_LINK_IDS");
         if (params.optBoolean("IS_UPDATE")) {
            ret.put("sSTATUS", rb.getString("admp.home.layout.dashboard.successfully_updated_widget"));
         } else if (params.optBoolean("IS_ADD")) {
            ret.put("sSTATUS", rb.getString("admp.home.layout.dashboard.successfully_added_widget"));
         }

         LayoutBean layout = new LayoutBean();
         ret.put("RHSDATA", layout.getRHSContainerDetails(layoutId, rb));
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var11);
         ret.put("eSTATUS", rb.getString("admp.home.layout.dashboard.error_adding_widget"));
      }

      CommonUtil.setResponseJSON(response, ret.toString());
      return null;
   }

   public String copyLayout(HttpServletRequest request, HttpServletResponse response) {
      try {
         long srcUserId = Long.parseLong(request.getParameter("SRC_USER_ID"));
         long dstnUserId = Long.parseLong(request.getParameter("DSTN_USER_ID"));
         long newLayoutId = CustomizationHandler.copyLayout(srcUserId, dstnUserId);
         Long defaultTabId = TabsHandler.getTabIdWithLowestPriority(newLayoutId);
         JSONObject newLayoutDetails = new JSONObject();
         newLayoutDetails.put("LAYOUT_ID", newLayoutId);
         newLayoutDetails.put("DEFAULT_TAB_ID", defaultTabId);
         CommonUtil.setResponseJSON(response, newLayoutDetails.toString());
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutCustomizationAPI : ", (Throwable)var11);
      }

      return null;
   }
}
