package com.manageengine.ads.fw.common.layout;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.taglib.LayoutTag;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LayoutBean {
   private static final Logger LOGGER = Logger.getLogger(LayoutBean.class.getName());
   protected LayoutDataContainer dataContainer = null;

   public LayoutBean() {
      this.dataContainer = new LayoutDataContainer();
   }

   public JSONObject getLayoutDetailsBasedOnGroup(Long userId, String layoutGroupName) {
      JSONObject layout = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.layoutsBasedOnGroups;
         if (dataModel == null || !dataModel.has(userId.toString() + layoutGroupName)) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(userId.toString() + layoutGroupName, new Layout().getLayoutNamesBasedOnGroup(userId, layoutGroupName));
            this.dataContainer.setLayoutsBasedOnGroup(dataModel);
         }

         layout = dataModel.getJSONObject(userId.toString() + layoutGroupName);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      LOGGER.log(Level.FINE, "Layout based on group : {0}", layout);
      return layout;
   }

   public JSONObject getLayout(Long userId, String layoutName) {
      JSONObject layout = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.layouts;
         if (dataModel == null || !dataModel.has(userId.toString() + layoutName)) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(userId.toString() + layoutName, new Layout().getDataModel(userId, layoutName));
            this.dataContainer.setLayout(dataModel);
         }

         layout = dataModel.getJSONObject(userId.toString() + layoutName);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      LOGGER.log(Level.FINE, "Layout : {0}", layout);
      return layout;
   }

   public JSONObject getTabs(Long layoutId) {
      JSONObject tabs = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.tabs;
         if (dataModel == null || !dataModel.has(layoutId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(layoutId.toString(), new Tabs().getDataModel(layoutId));
            this.dataContainer.setTab(dataModel);
         }

         tabs = dataModel.getJSONObject(layoutId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "Tabs : {0}", tabs);
      return tabs;
   }

   public JSONObject getTabs(Long layoutId, ADSResourceBundle rb) {
      JSONObject tabs = new JSONObject();

      try {
         new JSONObject();
         tabs = new Tabs().getDataModel(layoutId, rb);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      LOGGER.log(Level.INFO, "Tabs : {0}", tabs);
      return tabs;
   }

   public JSONObject getTabContainers(Long tabId) {
      JSONObject tabConainers = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.tabContainers;
         if (dataModel == null || !dataModel.has(tabId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(tabId.toString(), new TabContainers().getDataModel(tabId));
            this.dataContainer.setTabContainer(dataModel);
         }

         tabConainers = dataModel.getJSONObject(tabId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "TabConainers : {0}", tabConainers);
      return tabConainers;
   }

   public JSONObject getContainer(Long conId) {
      JSONObject container = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.containers;
         if (dataModel == null || !dataModel.has(conId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(conId.toString(), new Container().getDataModel(conId));
            this.dataContainer.setContainer(dataModel);
         }

         container = dataModel.getJSONObject(conId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "Container : {0}", container);
      return container;
   }

   public JSONObject getContainerMenus(Long conId) {
      try {
         return this.getContainerMenus(conId, I18N.getInstance().getBundle());
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var3);
         return new JSONObject();
      }
   }

   public JSONObject getContainerMenus(Long conId, ADSResourceBundle rb) {
      JSONObject containerMenus = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.containerMenus;
         if (dataModel == null || !dataModel.has(conId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(conId.toString(), new ContainerMenus().getDataModel(conId, rb));
            this.dataContainer.setContainerMenus(dataModel);
         }

         containerMenus = dataModel.getJSONObject(conId.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      LOGGER.log(Level.FINE, "ContainerMenus : {0}", containerMenus);
      return containerMenus;
   }

   public JSONObject getContainerOptions(Long conId) {
      JSONObject containerOptions = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.containerOptions;
         if (dataModel == null || !dataModel.has(conId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(conId.toString(), new ContainerOptions().getDataModel(conId));
            this.dataContainer.setContainerOptions(dataModel);
         }

         containerOptions = dataModel.getJSONObject(conId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "ContainerOptions : {0}", containerOptions);
      return containerOptions;
   }

   public JSONObject getContainerComponent(Long conId) {
      JSONObject containerComponent = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.containerComponent;
         if (dataModel == null || !dataModel.has(conId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(conId.toString(), new ContainerComponent().getDataModel(conId));
            this.dataContainer.setContainerComponent(dataModel);
         }

         containerComponent = dataModel.getJSONObject(conId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "ContainerComponent : {0}", containerComponent);
      return containerComponent;
   }

   public JSONObject getComponentDetails(Long componentId) {
      JSONObject component = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.component;
         if (dataModel == null || !dataModel.has(componentId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(componentId.toString(), new ContainerComponent().getDataModelForComponent(componentId));
            this.dataContainer.setComponent(dataModel);
         }

         component = dataModel.getJSONObject(componentId.toString());
      } catch (JSONException var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting component details", (Throwable)var4);
      }

      return component;
   }

   public Long getTabId(Long layoutTagId, Long layoutId) {
      Long tabId = null;

      try {
         JSONObject params = LayoutTag.getLayoutTag(layoutTagId).getParams();
         tabId = params != null && params.has("tabId") ? params.getLong("tabId") : this.getFirstTabId(layoutId);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      return tabId;
   }

   public Long getFirstTabId(Long layoutId) {
      Long tabId = null;

      try {
         JSONObject tabDataModel = this.getTabs(layoutId);
         JSONObject tabProps = tabDataModel.getJSONObject("1");
         tabId = tabProps.getLong("TAB_ID");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      return tabId;
   }

   public JSONObject getRHSContainers(Long layoutId) {
      JSONObject containerDataModel = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.rhsContainers;
         if (dataModel == null || !dataModel.has(layoutId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(layoutId.toString(), new RHSContainers().getDataModel(layoutId));
            this.dataContainer.setRHSContainers(dataModel);
         }

         containerDataModel = dataModel.getJSONObject(layoutId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "RHSContainers : {0}", containerDataModel);
      return containerDataModel;
   }

   public JSONObject getHeaderContainers(Long tabId) {
      JSONObject containerDataModel = new JSONObject();

      try {
         JSONObject dataModel = this.dataContainer.headerContainers;
         if (dataModel == null || !dataModel.has(tabId.toString())) {
            if (dataModel == null) {
               dataModel = new JSONObject();
            }

            dataModel.put(tabId.toString(), new TabContainers().getDataModel(tabId, true));
            this.dataContainer.setHeaderContainers(dataModel);
         }

         containerDataModel = dataModel.getJSONObject(tabId.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var4);
      }

      LOGGER.log(Level.FINE, "RHSContainers : {0}", containerDataModel);
      return containerDataModel;
   }

   public JSONObject getLayoutDetails(String userId, String layoutName, ADSResourceBundle rb) {
      return this.getLayoutDetails(userId, layoutName, rb, false, null);
   }

   public JSONObject getLayoutDetailsBasedOnGroup(String userId, String layoutGroupName) {
      JSONObject layoutDetails = new JSONObject();

      try {
         LayoutBean layout = new LayoutBean();
         JSONObject layoutDataModel = layout.getLayoutDetailsBasedOnGroup(Long.parseLong(userId), layoutGroupName);
         layoutDetails.put("LAYOUT_DETAILS", this.getOrderedJSONArray(layoutDataModel));
         return layoutDetails;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var6);
         return null;
      }
   }

   public JSONObject getLayoutDetails(String userId, String layoutName, ADSResourceBundle rb, Boolean fillComponentData, HttpServletRequest request) {
      return this.getLayoutDetails(userId, layoutName, rb, fillComponentData, request, null);
   }

   public JSONObject getLayoutDetails(
      String userId, String layoutName, ADSResourceBundle rb, Boolean fillComponentData, HttpServletRequest request, JSONObject dashboardParams
   ) {
      JSONObject layoutDetails = new JSONObject();

      try {
         JSONObject params = null;
         if (dashboardParams != null) {
            params = dashboardParams;
         } else {
            params = request.getParameter("params") != null ? new JSONObject(request.getParameter("params")) : null;
         }

         LayoutBean layout = new LayoutBean();
         JSONObject layoutDataModel = layout.getLayout(Long.parseLong(userId), layoutName);
         Long refreshInterval = (Long)layoutDataModel.opt("REFRESH_INTERVAL");
         JSONObject refreshData = new JSONObject();
         refreshData.put("IS_REFRESH_NEEDED", refreshInterval != null);
         refreshData.put("REFRESH_INTERVAL", refreshInterval);
         layoutDetails.put("REFRESH_DATA", refreshData);
         layoutDetails.put("LAYOUT", layoutDataModel);
         Long layoutId = layoutDataModel.getLong("LAYOUT_ID");
         Long tabId = params.has("TAB_ID") && TabsHandler.isTabInLayout(params.getLong("TAB_ID"), layoutId)
            ? params.getLong("TAB_ID")
            : TabsHandler.getTabIdWithLowestPriority(layoutId);
         if (params.has("tabId")) {
            try {
               if (params.getLong("tabId") != 0L && TabsHandler.isTabInLayout(params.getLong("tabId"), layoutId)) {
                  tabId = params.getLong("tabId");
               }
            } catch (Exception var20) {
               LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var20);
            }
         }

         if (!fillComponentData) {
            params = null;
         }

         JSONObject tabDetails = layout.getTabs(layoutId, rb);
         layoutDetails.put("TABS", this.getOrderedJSONArray(tabDetails));
         layoutDetails.put("LOADED_TAB", tabId);
         boolean isErrorBannerRequired = request != null
            ? (request.getAttribute("isErrorBannerRequired") != null ? (Boolean)request.getAttribute("isErrorBannerRequired") : false)
            : false;
         layoutDetails.put("isErrorBannerRequired", isErrorBannerRequired);
         if (isErrorBannerRequired) {
            layoutDetails.put("errorBannerDetails", request.getAttribute("errorBannerDetails"));
         }

         boolean isPromotionAvailable = request != null
            ? (request.getAttribute("isPromotionAvailable") != null ? (Boolean)request.getAttribute("isPromotionAvailable") : false)
            : false;
         if (isPromotionAvailable) {
            layoutDetails.put("LHSDATA", request.getAttribute("promotionContent"));
         } else {
            layoutDetails.put("LHSDATA", this.getTabContainerDetails(tabId, rb, false, request));
         }

         JSONObject rhsData = this.getRHSContainerDetails(layoutId, rb);
         layoutDetails.put("RHSDATA", rhsData);
         JSONObject headerData = this.getHeaderContainerDetails(tabId, rb);
         layoutDetails.put("HEADERDATA", headerData);
         if (fillComponentData) {
            populateData(rhsData.getJSONArray("DATA"), params, request);
            populateData(layoutDetails.getJSONObject("LHSDATA").getJSONArray("DATA"), params, request);
         }

         return layoutDetails;
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var21);
         return null;
      }
   }

   public JSONObject getTabContainerDetails(Long tabId, ADSResourceBundle rb) {
      return this.getTabContainerDetails(tabId, rb, false, null);
   }

   public JSONObject getTabHeaderContainerDetails(Long tabId, ADSResourceBundle rb) {
      return this.getHeaderContainerDetails(tabId, rb);
   }

   public JSONObject getTabContainerDetails(Long tabId, ADSResourceBundle rb, Boolean fillComponentData, HttpServletRequest request) {
      JSONObject fwDashboardParams = new JSONObject();
      boolean isPromotionAvailable = request != null && request.getAttribute("isPromotionAvailable") != null
         ? (Boolean)request.getAttribute("isPromotionAvailable")
         : false;
      boolean setHeaderFromRequest = request != null && request.getAttribute("setHeaderFromRequest") != null
         ? (Boolean)request.getAttribute("setHeaderFromRequest")
         : false;
      fwDashboardParams.put("setHeaderFromRequest", setHeaderFromRequest);
      fwDashboardParams.put("isPromotionAvailable", isPromotionAvailable);
      return this.getTabContainerDetails(tabId, rb, fillComponentData, request, fwDashboardParams);
   }

   public JSONObject getTabContainerDetails(
      Long tabId, ADSResourceBundle rb, Boolean fillComponentData, HttpServletRequest request, JSONObject fwDashboardParams
   ) {
      JSONObject tabContainers = new JSONObject();

      try {
         tabContainers.put("IS_CUSTOM", "false");
         tabContainers.put(
            "DATA",
            fwDashboardParams.optBoolean("isPromotionAvailable", false)
               ? request.getAttribute("promotionContent")
               : this.getContainerDataModel(this.getTabContainers(tabId), rb)
         );
         tabContainers.put("TAB_ID", tabId);
         tabContainers.put("IS_CUSTOMIZABLE", Boolean.parseBoolean(TabsHandler.getTabDetails(tabId, "IS_CUSTOMIZABLE")));
         if (fwDashboardParams.optBoolean("setHeaderFromRequest", false)) {
            JSONObject componentObject = new JSONObject();
            componentObject.put("component", request.getAttribute("component"));
            componentObject.put("data", request.getAttribute("headerData"));
            tabContainers.put("HEADER", componentObject);
            boolean isErrorBannerRequired = request.getAttribute("isErrorBannerRequired") != null
               ? (Boolean)request.getAttribute("isErrorBannerRequired")
               : false;
            if (isErrorBannerRequired) {
               tabContainers.put("errorBannerDetails", request.getAttribute("errorBannerDetails"));
            }
         }

         if (fillComponentData) {
            JSONObject params = new JSONObject(request.getParameter("params"));
            populateData(tabContainers.getJSONArray("DATA"), params, request);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var9);
      }

      return tabContainers;
   }

   public JSONObject getRHSContainerDetails(Long layoutId, ADSResourceBundle rb) {
      JSONObject rhsData = new JSONObject();

      try {
         rhsData.put("IS_CUSTOM", "false");
         rhsData.put("DATA", this.getContainerDataModel(this.getRHSContainers(layoutId), rb));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      return rhsData;
   }

   public JSONObject getHeaderContainerDetails(Long tabId, ADSResourceBundle rb) {
      JSONObject headerData = new JSONObject();

      try {
         headerData.put("IS_CUSTOM", "false");
         headerData.put("DATA", this.getContainerDataModel(this.getHeaderContainers(tabId), rb));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var5);
      }

      return headerData;
   }

   public JSONArray getOrderedJSONArray(JSONObject jsonData) {
      JSONArray result = new JSONArray();

      try {
         if (jsonData != null && jsonData.length() != 0) {
            JSONArray keys = jsonData.names();
            int[] sortedKeys = new int[keys.length()];

            for (int i = 0; i < keys.length(); i++) {
               sortedKeys[i] = keys.getInt(i);
            }

            Arrays.sort(sortedKeys);

            for (int i = 0; i < sortedKeys.length; i++) {
               result.put(jsonData.getJSONObject(sortedKeys[i] + ""));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var6);
      }

      return result;
   }

   private JSONArray getOrderedContainers(JSONObject containers) {
      JSONArray result = new JSONArray();

      try {
         if (containers != null && containers.length() > 0) {
            int currentWidth = 0;
            JSONArray containerRow = new JSONArray();
            JSONArray keys = containers.names();
            int[] sortedKeys = new int[keys.length()];

            for (int i = 0; i < keys.length(); i++) {
               sortedKeys[i] = keys.getInt(i);
            }

            Arrays.sort(sortedKeys);

            for (int i = 0; i < sortedKeys.length; i++) {
               int width = containers.getJSONObject(sortedKeys[i] + "").getInt("WIDTH");
               if (currentWidth + width <= 100) {
                  containerRow.put(containers.getJSONObject(sortedKeys[i] + ""));
                  currentWidth += width;
               } else {
                  result.put(containerRow);
                  currentWidth = width;
                  containerRow = new JSONArray();
                  containerRow.put(containers.getJSONObject(sortedKeys[i] + ""));
               }
            }

            if (containerRow.length() != 0) {
               result.put(containerRow);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var9);
      }

      return result;
   }

   private JSONArray getContainerDataModel(JSONObject containerDataModel, ADSResourceBundle rb) throws Exception {
      Iterator iterator = containerDataModel.keys();

      while (iterator.hasNext()) {
         String iden = (String)iterator.next();
         JSONObject conDetails = (JSONObject)containerDataModel.get(iden);
         Long conId = conDetails.getLong("CONTAINER_ID");
         JSONObject containerData = this.getContainer(conId);
         JSONObject conOptions = this.getContainerOptions(conId);
         JSONObject conMenus = this.getContainerMenus(conId, rb);
         conDetails.put("OPTIONS", conOptions);
         conDetails.put("MENUS", this.getOrderedJSONArray(conMenus));
         conDetails.put(
            "NAME",
            containerData.optBoolean("IS_TRANSLATION_NEEDED", true)
               ? rb.getString(containerData.optString("CONTAINER_NAME", null))
               : containerData.optString("CONTAINER_NAME", null)
         );
         conDetails.put("WIDTH", containerData.has("WIDTH") ? containerData.getLong("WIDTH") : 50L);
         conDetails.put("HEIGHT", containerData.has("HEIGHT") ? containerData.getLong("HEIGHT") : 0L);
         conDetails.put("ICON_STYLE", containerData.optString("ICON_STYLE", null));
         conDetails.put("IS_CUSTOMIZABLE", containerData.has("IS_CUSTOMIZABLE") ? containerData.getBoolean("IS_CUSTOMIZABLE") : false);
         conDetails.put("SHOW_HEADER", containerData.has("SHOW_HEADER") ? containerData.getBoolean("SHOW_HEADER") : false);
         conDetails.put("IS_DEFAULT", containerData.has("IS_DEFAULT") ? containerData.getBoolean("IS_DEFAULT") : false);
         conDetails.put("HELP_TOOLTIP_TEXT", containerData.has("HELP_TOOLTIP_TEXT") ? rb.getString(containerData.getString("HELP_TOOLTIP_TEXT")) : null);
         conDetails.put("HELP_TOOLTIP_REDIRECT", containerData.has("HELP_TOOLTIP_REDIRECT") ? containerData.getString("HELP_TOOLTIP_REDIRECT") : null);
         conDetails.put("MODULE_NAME", containerData.has("MODULE_NAME") ? containerData.getString("MODULE_NAME") : null);
      }

      return this.getOrderedContainers(containerDataModel);
   }

   private static void populateData(JSONArray data, JSONObject params, HttpServletRequest request) {
      JSONObject optionMap = new JSONObject();

      try {
         optionMap.put("DURATION", "duration");
         optionMap.put("TYPE", "type");
         params.put("IS_EMBER", true);

         for (int i = 0; i < data.length(); i++) {
            JSONArray rowData = data.getJSONArray(i);

            for (int j = 0; j < rowData.length(); j++) {
               JSONObject containerData = rowData.getJSONObject(j);
               params.put("containerId", containerData.get("CONTAINER_ID"));
               if (containerData.has("OPTIONS")) {
                  JSONObject options = containerData.getJSONObject("OPTIONS");

                  for (int k = 0; k < optionMap.names().length(); k++) {
                     String key = optionMap.names().optString(k, null);
                     JSONObject option = options.getJSONObject(key);
                     JSONArray optionKeys = option.names();

                     for (int index = 0; optionKeys != null && index < optionKeys.length(); index++) {
                        JSONObject optionData = option.getJSONObject(optionKeys.optString(index, null));
                        if (optionData.getInt("PRIORITY_ID") == 1) {
                           params.put(optionMap.optString(key), optionData.get(key));
                        }
                     }
                  }
               }

               containerData.put("CONTAINER_DATA", getContainerData(params, request));
            }
         }
      } catch (JSONException var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var15);
      }
   }

   private static JSONObject getContainerData(JSONObject params, HttpServletRequest request) {
      try {
         Long conId = Long.parseLong(params.optString("containerId", null));
         Long layoutTagId = params.has("layoutTagId") ? params.getLong("layoutTagId") : 1L;
         LayoutTag layoutTag = LayoutTag.getLayoutTag(layoutTagId);
         layoutTag.setParams(params);
         request.setAttribute("layoutTag", layoutTag);
         JSONObject containerComponent = new LayoutBean().getContainerComponent(conId);
         if (containerComponent.length() != 0) {
            String dataProvider = containerComponent.optString("DATA_PROVIDER_CLASS", null);
            if (containerComponent.has("COMPONENT_ID")) {
               params.put("componentId", containerComponent.getLong("COMPONENT_ID"));
            }

            Class classToInvoke = Class.forName(dataProvider);
            ComponentDataProvider componentDataProvider = (ComponentDataProvider)classToInvoke.newInstance();
            JSONObject dataModel = componentDataProvider.getDataModel(request, params);
            if (!componentDataProvider.isDataAvailable() || !containerComponent.has("GENERATOR_CLASS")) {
               return dataModel;
            }

            try {
               String generator = containerComponent.optString("GENERATOR_CLASS", null);
               classToInvoke = Class.forName(generator);
               ADSResourceBundle rb = params.has("locale")
                  ? I18N.getInstance().getBundle(I18NUtil.getLocale(params.optString("locale", null)))
                  : I18N.getInstance().getBundle(request);
               ComponentGenerator componentGenerator = (ComponentGenerator)classToInvoke.newInstance();
               JSONObject componentModel = componentGenerator.generate(dataModel, rb);
               if (componentModel.has("responseType") && componentModel.optString("responseType").equalsIgnoreCase("JSON")) {
                  return componentModel;
               }
            } catch (Exception var14) {
               LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var14);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured at LayoutBean : ", (Throwable)var15);
      }

      return null;
   }
}
