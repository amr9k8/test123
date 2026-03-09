package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.authentication.ADSDefaultAuthenticator;
import com.manageengine.ads.fw.authentication.AuthObject;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutUtil;
import com.manageengine.ads.fw.common.layout.customization.CalendarRangeOffset;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.dashboard.errorhandling.ADSLayoutErrorHandler;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.fw.version.VersionManager;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FwDashboardHandler {
   private static final Logger LOGGER = Logger.getLogger(FwDashboardHandler.class.getName());
   public static FwDashboardAdapter fwDashboardAdapter;
   private static final String FW_DASHBOARD_IMPL_CLASS = "FW_DASHBOARD_IMPL_CLASS";

   public static JSONArray getHeaderDetailsBasedOnTab(HttpServletRequest request, Long tabId) {
      JSONArray dashboardHeaderDetails = new JSONArray();

      try {
         JSONObject requestParams = new JSONObject(request.getParameter("params"));
         JSONObject selectedDomains = new JSONObject();
         if (requestParams.has("domainName")) {
            selectedDomains = new JSONObject(StringEscapeUtils.unescapeHtml4(requestParams.optString("domainName")));
         }

         HashMap<Long, Long> productVsTypeMapping = TabsHandler.getProductTypesBasedOnTab(tabId);
         HashMap<Long, String> productVsCurrentDomain = new HashMap<>();
         JSONObject domainDetails = new JSONObject();

         for (Long productID : productVsTypeMapping.keySet()) {
            JSONObject productDetails = LayoutUtil.productsMap.get(productID);
            String productTagName = CommonUtil.getProductTagName(productID, true);
            String productType = productDetails.optString("PRODUCT_TYPE");
            if (JumpToHandler.isProductActivated(productID) && Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))) {
               if (productType.equalsIgnoreCase("DOMAIN_BASED_PRODUCT")) {
                  domainDetails = DashboardHandler.getDomainDetails(request, I18N.getInstance().getBundle(request), "ads.common.text.domain");
                  HashMap<Long, String> productVsDefaultDomain = new HashMap<>();
                  if (FwDashboardAPI.tabIdVsDefaultDomain.containsKey(tabId)) {
                     productVsDefaultDomain = FwDashboardAPI.tabIdVsDefaultDomain.get(tabId);
                  }

                  if (!productVsDefaultDomain.containsKey(productID)) {
                     productVsDefaultDomain.put(productID, domainDetails.getJSONObject("data").getString("currentDomain"));
                  } else {
                     domainDetails.getJSONObject("data").put("currentDomain", FwDashboardAPI.tabIdVsDefaultDomain.get(tabId).get(productID));
                  }

                  FwDashboardAPI.tabIdVsDefaultDomain.put(tabId, productVsDefaultDomain);
                  domainDetails.put("HEADER_TYPE", productDetails.optString("PRODUCT_TYPE"));
                  domainDetails.put("HEADER_TYPE", "DOMAIN_BASED_PRODUCT");
               } else {
                  try {
                     Properties apiProperties = new Properties();
                     JSONObject params = new JSONObject();
                     AuthObject authObject = (AuthObject)request.getSession().getAttribute("AUTH_OBJECT");
                     String domainName = authObject.getDomainName().equals(ADSDefaultAuthenticator.ADS_AUTHENTICATION)
                        ? ADSDomainHandler.getDefaultDomainName()
                        : authObject.getDomainName();
                     params.put("domainName", domainName);
                     apiProperties.setProperty("params", String.valueOf(params));
                     JSONObject apiResponseJSON = getAPIResponse(productID, "GET_HEADER_DETAILS", apiProperties);
                     domainDetails = apiResponseJSON;
                     apiResponseJSON.put("HEADER_TYPE", productDetails.optString("PRODUCT_TYPE"));
                     if (!FwDashboardAPI.tabIdVsDefaultDomain.containsKey(tabId)) {
                        HashMap<Long, String> productVsDefaultDomainx = new HashMap<>();
                        productVsDefaultDomainx.put(productID, apiResponseJSON.getJSONObject("data").getString("currentDomain"));
                        FwDashboardAPI.tabIdVsDefaultDomain.put(tabId, productVsDefaultDomainx);
                     } else {
                        if (!FwDashboardAPI.tabIdVsDefaultDomain.get(tabId).containsKey(productID)) {
                           HashMap<Long, String> productVsDefaultDomainx = FwDashboardAPI.tabIdVsDefaultDomain.get(tabId);
                           productVsDefaultDomainx.put(productID, apiResponseJSON.getJSONObject("data").getString("currentDomain"));
                           FwDashboardAPI.tabIdVsDefaultDomain.put(tabId, productVsDefaultDomainx);
                        } else {
                           String cachedDomain = FwDashboardAPI.tabIdVsDefaultDomain.get(tabId).get(productID);
                           if (isHeaderFoundInResponse(apiResponseJSON, cachedDomain)) {
                              apiResponseJSON.getJSONObject("data").put("currentDomain", cachedDomain);
                           } else {
                              String newDomain = apiResponseJSON.getJSONObject("data").optString("currentDomain");
                              apiResponseJSON.getJSONObject("data").put("currentDomain", newDomain);
                              FwDashboardAPI.tabIdVsDefaultDomain.get(tabId).put(productID, newDomain);
                           }
                        }

                        if (!isHeaderFoundInResponse(apiResponseJSON, selectedDomains.optString(String.valueOf(productVsTypeMapping.get(productID))))) {
                           selectedDomains.put(
                              String.valueOf(productVsTypeMapping.get(productID)), apiResponseJSON.getJSONObject("data").optString("currentDomain")
                           );
                        }
                     }
                  } catch (Exception var20) {
                     LOGGER.log(Level.SEVERE, "Exception in getting header data from child products", (Throwable)var20);
                  }
               }

               if (requestParams.optBoolean("isHeaderChanged", false) && selectedDomains.has(String.valueOf(productVsTypeMapping.get(productID)))) {
                  String currentDomainName = String.valueOf(selectedDomains.get(String.valueOf(productVsTypeMapping.get(productID))));
                  productVsCurrentDomain.put(productID, currentDomainName);
                  FwDashboardAPI.tabIdVsDefaultDomain.put(tabId, productVsCurrentDomain);
                  domainDetails.getJSONObject("data").put("currentDomain", currentDomainName);
               }

               if (!domainDetails.isEmpty() && domainDetails.has("data")) {
                  dashboardHeaderDetails.put(domainDetails);
               }
            }
         }

         JSONObject headerParams = new JSONObject();
         headerParams.put("HEADER_LIST", dashboardHeaderDetails);
         fwDashboardAdapter.addCustomHeaders(headerParams, productVsTypeMapping.keySet());
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception in getting the dashboard headers", (Throwable)var21);
      }

      return removeDuplicateHeaders(dashboardHeaderDetails);
   }

   public static boolean isHeaderFoundInResponse(JSONObject apiResponseJSON, String currentDomain) {
      JSONArray domainList = apiResponseJSON.getJSONObject("data").getJSONArray("domainList");

      for (int i = 0; i < domainList.length(); i++) {
         JSONObject object = domainList.getJSONObject(i);
         if (object.optString("SERVER_VALUE").equalsIgnoreCase(currentDomain)) {
            return true;
         }
      }

      return false;
   }

   public static JSONArray removeDuplicateHeaders(JSONArray dashboardHeaders) {
      JSONArray uniqueDashboardHeaders = new JSONArray();

      try {
         HashSet<Long> productTypes = new HashSet<>();

         for (int x = 0; x < dashboardHeaders.length(); x++) {
            if (productTypes.add(dashboardHeaders.getJSONObject(x).getJSONObject("data").getLong("PRODUCT_TYPE"))) {
               uniqueDashboardHeaders.put(dashboardHeaders.getJSONObject(x));
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in removing the duplicate headers", (Throwable)var4);
      }

      return uniqueDashboardHeaders;
   }

   public static JSONObject getHTMLComponentForFwDashboard(JSONObject data) {
      JSONObject htmlComponent = new JSONObject();

      try {
         htmlComponent.put("DATA", data);
         if (data.isEmpty()) {
            data.put("MESSAGE", I18N.getInstance().getBundle().getString("ads.home.layout.container.component_no_data_avail"));
         } else if (data.has("ERROR_MESSAGE")) {
            data.put("MESSAGE", data.optString("ERROR_MESSAGE"));
         }

         htmlComponent.put("NAME", "dashboard/error-handler");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getting the html component", (Throwable)var3);
      }

      return htmlComponent;
   }

   public static JSONObject createHTMLComponentForFwDashboard(String errorMessage) {
      JSONObject htmlComponent = new JSONObject();

      try {
         JSONObject data = new JSONObject();
         htmlComponent.put("DATA", data);
         data.put("MESSAGE", errorMessage);
         htmlComponent.put("NAME", "dashboard/error-handler");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getting the html component", (Throwable)var3);
      }

      return htmlComponent;
   }

   public static void addContainerForPointProduct(JSONObject addWidgetParams) {
      try {
         Long conId = null;
         ArrayList<String> tablesList = new ArrayList<>();
         tablesList.add("ADSLayoutContainers");
         tablesList.add("ADSContainerVsType");
         tablesList.add("ADSDashboardCustomization");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "LAYOUT_ID"), Long.parseLong(addWidgetParams.optString("LAYOUT_ID")), 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         boolean isCustomizable = false;
         if (!dataobject.isEmpty()) {
            Row row = dataobject.getRow("ADSLayoutContainers");
            conId = (Long)row.get("CONTAINER_ID");
            isCustomizable = (Boolean)row.get("IS_CUSTOMIZABLE");
            if (!isCustomizable) {
               Long tabId = Long.parseLong(addWidgetParams.optString("TAB_ID"));
               long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
               dataobject = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("ADSTabVsContainer");
               r.set("TAB_ID", tabId);
               r.set("CONTAINER_ID", conId);
               r.set("PRIORITY_ID", priority);
               r.set("X_COORDINATE", Long.parseLong(addWidgetParams.optString("X_COORDINATE")));
               r.set("Y_COORDINATE", Long.parseLong(addWidgetParams.optString("Y_COORDINATE")));
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
            }
         }

         if (dataobject.isEmpty() || isCustomizable) {
            dataobject = CommonUtil.getPersistence().constructDataObject();
            Row containerRow = new Row("ADSLayoutContainers");
            Row containerVsType = new Row("ADSContainerVsType");
            containerRow.set("LAYOUT_ID", addWidgetParams.get("LAYOUT_ID"));
            containerRow.set("CONTAINER_NAME", StrUtil.decodeURIComponent(addWidgetParams.optString("CONTAINER_NAME")));
            containerRow.set("WIDTH", addWidgetParams.get("WIDTH"));
            containerRow.set("HEIGHT", addWidgetParams.get("HEIGHT"));
            containerRow.set("IS_CUSTOMIZABLE", true);
            containerRow.set("IS_TRANSLATION_NEEDED", false);
            containerRow.set("IS_DEFAULT", false);
            containerRow.set("SHOW_HEADER", true);
            dataobject.addRow(containerRow);
            Row dashboardCustomizationRow = new Row("ADSDashboardCustomization");
            dashboardCustomizationRow.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            dashboardCustomizationRow.set("POINT_PRODUCT_ID", addWidgetParams.getLong("POINT_PRODUCT_ID"));
            dashboardCustomizationRow.set("POINT_PRODUCT_COMPONENT_KEY", addWidgetParams.get("COMPONENT_ID"));
            dataobject.addRow(dashboardCustomizationRow);
            containerVsType.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            String moduleKey = addWidgetParams.getString("MODULE_KEY");
            String moduleName;
            if (!moduleKey.equals(DashboardWidgetTypes.getSummaryModuleName())) {
               Long resolvedModuleKey = resolveModuleKeyForPointProduct(moduleKey, addWidgetParams.getLong("POINT_PRODUCT_ID"));
               moduleName = DashboardWidgetTypes.getModule(resolvedModuleKey).getModuleName();
            } else {
               moduleName = DashboardWidgetTypes.getSummaryModuleName();
            }

            String type = moduleName.equals(DashboardWidgetTypes.getChartModuleName()) ? String.valueOf(addWidgetParams.get("GRAPH_TYPE")) : moduleName;
            containerVsType.set("TYPE", type);
            containerVsType.set("CHART_COLOR", addWidgetParams.get("COLOR"));
            dataobject.addRow(containerVsType);
            Iterator<?> defaultMenuRows = CommonUtil.getPersistence()
               .get("ADSMenu", new Criteria(Column.getColumn("ADSMenu", "IS_DEFAULT"), true, 0))
               .getRows("ADSMenu");

            while (defaultMenuRows.hasNext()) {
               Row containerVsMenu = new Row("ADSContainerVsMenu");
               Row defaultMenuRow = (Row)defaultMenuRows.next();
               containerVsMenu.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
               containerVsMenu.set("MENU_ID", defaultMenuRow.get("MENU_ID"));
               containerVsMenu.set("PRIORITY_ID", defaultMenuRow.get("PRIORITY_ID"));
               dataobject.addRow(containerVsMenu);
            }

            Long tabId = Long.parseLong(addWidgetParams.optString("TAB_ID"));
            long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
            Row tabVsContainer = new Row("ADSTabVsContainer");
            tabVsContainer.set("TAB_ID", tabId);
            tabVsContainer.set("CONTAINER_ID", containerRow.get("CONTAINER_ID"));
            tabVsContainer.set("PRIORITY_ID", priority);
            Long xCoord = Long.parseLong(addWidgetParams.optString("X_COORDINATE"));
            Long yCoord = Long.parseLong(addWidgetParams.optString("Y_COORDINATE"));
            tabVsContainer.set("X_COORDINATE", hasNoWidgets(tabId) ? 0L : xCoord);
            tabVsContainer.set("Y_COORDINATE", hasNoWidgets(tabId) ? 0L : yCoord);
            dataobject.addRow(tabVsContainer);
            CommonUtil.getPersistence().add(dataobject);
            conId = (Long)dataobject.getFirstValue("ADSLayoutContainers", "CONTAINER_ID");
            addWidgetParams.put("CONTAINER_ID", conId);
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in adding the container", (Throwable)var23);
      }
   }

   public static void updateEditedWidgetForPointProduct(JSONObject updateWidgetParams) {
      try {
         DataObject dataObject = CommonUtil.getPersistence()
            .get(
               Arrays.asList("ADSLayoutContainers", "ADSContainerVsType", "ADSDashboardCustomization"),
               new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), updateWidgetParams.getLong("CONTAINER_ID"), 0)
            );
         if (!dataObject.isEmpty()) {
            Row adsContainerPointProductComponentRow = dataObject.getFirstRow("ADSDashboardCustomization");
            adsContainerPointProductComponentRow.set("POINT_PRODUCT_COMPONENT_KEY", updateWidgetParams.optString("POINT_PRODUCT_MAPPING_KEY"));
            adsContainerPointProductComponentRow.set("POINT_PRODUCT_ID", updateWidgetParams.optLong("POINT_PRODUCT_ID"));
            dataObject.updateRow(adsContainerPointProductComponentRow);
            Row containerRow = dataObject.getFirstRow("ADSLayoutContainers");
            containerRow.set("CONTAINER_NAME", StrUtil.decodeURIComponent(updateWidgetParams.optString("CONTAINER_NAME")));
            dataObject.updateRow(containerRow);
            Row containerTypeRow = dataObject.getFirstRow("ADSContainerVsType");
            Long resolvedModuleKey = resolveModuleKeyForPointProduct(updateWidgetParams.optString("MODULE_KEY"), updateWidgetParams.optLong("POINT_PRODUCT_ID"));
            String moduleName = DashboardWidgetTypes.getModule(resolvedModuleKey).getModuleName();
            if (!updateWidgetParams.has("GRAPH_TYPE")
               || !moduleName.equals(DashboardWidgetTypes.getChartModuleName()) && !moduleName.equals(DashboardWidgetTypes.getSummaryModuleName())) {
               containerTypeRow.set("TYPE", moduleName);
            } else {
               containerTypeRow.set("TYPE", updateWidgetParams.get("GRAPH_TYPE"));
            }

            containerTypeRow.set("CHART_COLOR", updateWidgetParams.opt("COLOR"));
            dataObject.updateRow(containerTypeRow);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in updating the edited widget", (Throwable)var7);
      }
   }

   public static List<String> getModulesForPointProduct(Long productID) {
      List<String> requiredModuleList = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSLayoutModuleLookup", "POINT_PRODUCT_ID"), productID, 0);
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutModuleLookup"));
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutModuleLookup", "*"));
         DataObject dataobject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataobject.isEmpty()) {
            Iterator<Row> rowIterator = dataobject.getRows("ADSLayoutModuleLookup");

            while (rowIterator.hasNext()) {
               Row lookupRow = rowIterator.next();
               String moduleKey = (String)lookupRow.get("POINT_PRODUCT_MODULE_KEY");
               requiredModuleList.add(moduleKey);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getting the required modules", (Throwable)var8);
      }

      return requiredModuleList;
   }

   public static Long resolveModuleKeyForPointProduct(String moduleKey, Long productId) {
      Long moduleId = 1L;

      try {
         Criteria requiredModulesCriteria = new Criteria(Column.getColumn("ADSLayoutModuleLookup", "POINT_PRODUCT_MODULE_KEY"), moduleKey, 0);
         requiredModulesCriteria = requiredModulesCriteria.and(new Criteria(Column.getColumn("ADSLayoutModuleLookup", "POINT_PRODUCT_ID"), productId, 0));
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutModuleLookup"));
         selectQuery.setCriteria(requiredModulesCriteria);
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutModuleLookup", "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row moduleRow = dataObject.getFirstRow("ADSLayoutModuleLookup");
            moduleId = (Long)moduleRow.get("MODULE_ID");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in resolving the module key", (Throwable)var7);
      }

      return moduleId;
   }

   public static JSONObject getPointProductContainerDetails(Long containerId) {
      JSONObject containerDetails = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSDashboardCustomization"));
         selectQuery.addSelectColumn(Column.getColumn("ADSDashboardCustomization", "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSDashboardCustomization", "CONTAINER_ID"), containerId, 0);
         selectQuery.setCriteria(crit.and(new Criteria(Column.getColumn("ADSDashboardCustomization", "POINT_PRODUCT_CONTAINER_ID"), null, 1)));
         selectQuery.addJoin(
            new Join(
               Table.getTable("ADSDashboardCustomization"), Table.getTable("ADSTabVsContainer"), new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2
            )
         );
         selectQuery.addSelectColumn(Column.getColumn("ADSTabVsContainer", "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Long pointProductContainerId = (Long)dataObject.getFirstRow("ADSDashboardCustomization").get("POINT_PRODUCT_CONTAINER_ID");
            Long pointProductId = (Long)dataObject.getFirstRow("ADSDashboardCustomization").get("POINT_PRODUCT_ID");
            Long tabId = (Long)dataObject.getFirstRow("ADSTabVsContainer").get("TAB_ID");
            containerDetails.put("POINT_PRODUCT_CONTAINER_ID", pointProductContainerId);
            containerDetails.put("PRODUCT_ID", pointProductId);
            containerDetails.put("TAB_ID", tabId);
            containerDetails.put("DEFAULT_DOMAIN", dataObject.getFirstRow("ADSDashboardCustomization").get("POINT_PRODUCT_COMPONENT_KEY"));
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getting container details", (Throwable)var8);
      }

      return containerDetails;
   }

   public static void addTabToDashboard(JSONObject layoutParams) {
      try {
         Long userId = layoutParams.optLong("userId");
         Criteria userNameCriteria = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         userNameCriteria = userNameCriteria.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_GROUP_ID"), null, 0));
         String layoutName = "LAYOUT_" + userId;
         userNameCriteria = userNameCriteria.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0));
         boolean isLayoutCreated = false;
         DataObject layoutDataObject = CommonUtil.getPersistence().get("ADSLayout", userNameCriteria);
         if (!layoutDataObject.containsTable("ADSLayout")) {
            Row adsLayoutRow = new Row("ADSLayout");
            layoutName = "LAYOUT_" + String.valueOf(userId);
            adsLayoutRow.set("LAYOUT_NAME", layoutName);
            adsLayoutRow.set("USER_ID", userId);
            layoutDataObject.addRow(adsLayoutRow);
            CommonUtil.getPersistence().add(layoutDataObject);
            isLayoutCreated = true;
         }

         Long layoutID = DashboardHandler.getLayoutId(userId);
         if (TabsHandler.getTabIdWithLowestPriority(layoutID) == 0L) {
            isLayoutCreated = true;
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTabTemplates"));
         selectQuery.addJoin(new Join("ADSTabTemplates", "ADSTabTemplatesVsProductMapping", new String[]{"ID"}, new String[]{"TEMPLATE_ID"}, 2));
         selectQuery.addJoin(new Join("ADSTabTemplates", "ADSLayoutTabs", new String[]{"ID"}, new String[]{"TEMPLATE_ID"}, 1));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabTemplates", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TAB_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TEMPLATE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"));
         Criteria criteria = new Criteria(Column.getColumn("ADSTabTemplates", "IS_CUSTOM"), false, 0);
         criteria = criteria.or(new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutID, 0));
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQuery);
         Iterator<?> rows = dataObject.getRows("ADSTabTemplates");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            Long templateId = (Long)row.get("ID");
            Long templatePriorityId = (Long)row.get("PRIORITY_ID");
            Row adsTemplateVsProductRow = dataObject.getRow("ADSTabTemplatesVsProductMapping", row);
            Long pointProductID = (Long)adsTemplateVsProductRow.get("POINT_PRODUCT_ID");
            boolean isProductIntegrated = com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated(pointProductID);
            boolean isTabAvailable = dataObject.getRow("ADSLayoutTabs", new Criteria(Column.getColumn("ADSLayoutTabs", "TEMPLATE_ID"), templateId, 0)) != null;
            if (!isProductIntegrated) {
               adsTemplateVsProductRow.set("IS_POPULATED", true);
               dataObject.updateRow(adsTemplateVsProductRow);
               com.manageengine.ads.fw.util.CommonUtil.getPersistence().update(dataObject);
            }

            boolean isDefault = (Boolean)dataObject.getRow("ADSTabTemplates", new Criteria(Column.getColumn("ADSTabTemplates", "ID"), templateId, 0))
               .get("IS_DEFAULT");
            if (isLayoutCreated && isDefault) {
               CommonUtil.getPersistence().update(layoutDataObject);
               TabsHandler.addTemplateToTab((Long)layoutDataObject.getFirstValue("ADSLayout", "LAYOUT_ID"), null, templateId, templatePriorityId, true);
            } else if (isProductIntegrated && !isTabAvailable && adsTemplateVsProductRow.get("IS_POPULATED").equals(true) && !isDefault) {
               adsTemplateVsProductRow.set("IS_POPULATED", false);
               dataObject.updateRow(adsTemplateVsProductRow);
               com.manageengine.ads.fw.util.CommonUtil.getPersistence().update(dataObject);
               CommonUtil.getPersistence().update(layoutDataObject);
               TabsHandler.addTemplateToTab((Long)layoutDataObject.getFirstValue("ADSLayout", "LAYOUT_ID"), null, templateId, null, true);
            }
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in adding tab", (Throwable)var19);
      }
   }

   public static JSONObject addInCompatibleTab(JSONObject layoutParams) {
      try {
         Long userId = layoutParams.optLong("userId");
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTabTemplates"));
         selectQuery.addJoin(new Join("ADSTabTemplates", "ADSTabTemplatesVsProductMapping", new String[]{"ID"}, new String[]{"TEMPLATE_ID"}, 2));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabTemplates", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSTabTemplates", "IS_CUSTOM"), false, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTabTemplates", "ID"), layoutParams.get("TEMPLATE_ID"), 0));
         selectQuery.setCriteria(criteria);
         DataObject dataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().get(selectQuery);
         Row row = dataObject.getRow("ADSTabTemplates");
         Row adsTemplateVsProductRow = dataObject.getRow("ADSTabTemplatesVsProductMapping");
         Long pointProductID = (Long)adsTemplateVsProductRow.get("POINT_PRODUCT_ID");
         String tabName = (String)row.get("NAME");
         String productLayoutType = LayoutUtil.productsMap.get(pointProductID).getString("PRODUCT_TYPE");
         boolean isTimeBasedProduct = isTimeBasedProduct(productLayoutType);
         Properties properties = new Properties();
         JSONObject requestParams = new JSONObject();
         String appDN = com.manageengine.ads.fw.util.CommonUtil.getApplicationDomainName();
         Properties loginParams = com.manageengine.ads.fw.util.CommonUtil.getLoginProperties(userId, "USER_ID");
         requestParams.put("userName", loginParams.getProperty("NAME"));
         requestParams.put(
            "domainName",
            layoutParams.optString("layoutDomainName").isEmpty() ? loginParams.getProperty("DOMAINNAME") : layoutParams.optString("layoutDomainName")
         );
         requestParams.put("isProductUser", loginParams.getProperty("DOMAINNAME").equals(appDN) ? "true" : "false");
         requestParams.put("isEmber", true);
         requestParams.put("userId", userId);
         properties = DashboardAPI.setEmbedDashboardParams(properties, userId);
         properties.put("domainName", layoutParams.optString("layoutDomainName"));
         properties.put("params", requestParams);
         JSONObject containerResponse = new JSONObject();

         try {
            JSONObject productDetails = LayoutUtil.productsMap.get(pointProductID);
            productDetails.put("tabName", tabName);
            fwDashboardAdapter.getProductWidgets(productDetails, containerResponse, properties);
            if (containerResponse.has("HAS_TAB_DATA")) {
               containerResponse.remove("HAS_TAB_DATA");
            } else {
               containerResponse = getAPIResponse(pointProductID, "LOAD_DASHBOARD_CONTAINERS", properties);
               if (containerResponse.has("ERROR_CODE")) {
                  String errorCode = containerResponse.optString("ERROR_CODE");
                  JSONObject errorParams = new JSONObject();
                  errorParams.put("PRODUCT_ID", pointProductID);
                  errorParams.put("RESOURCE_BUNDLE", I18N.getInstance().getBundle());
                  errorParams.put("ERROR_CODE", errorCode);
                  JSONObject errorComponentDetails = ADSLayoutErrorHandler.getInstance().getErrorComponent(errorParams);
                  JSONObject responseData = getHTMLComponentForFwDashboard(errorComponentDetails);
                  responseData.put("hasError", true);
                  return responseData;
               }
            }
         } catch (Exception var44) {
            LOGGER.log(Level.WARNING, "API Response for Backward Compatibility is not received");
         }

         if (containerResponse != null
            && !containerResponse.isEmpty()
            && containerResponse.optJSONArray("DATA") != null
            && !containerResponse.optJSONArray("DATA").isEmpty()) {
            Long layoutID = Long.parseLong(layoutParams.get("LAYOUT_ID").toString());
            DataObject containerDataObject = CommonUtil.getPersistence().constructDataObject();
            Row adsLayoutTabRow = new Row("ADSLayoutTabs");
            adsLayoutTabRow.set("LAYOUT_ID", layoutID);
            adsLayoutTabRow.set("TAB_NAME", tabName);
            adsLayoutTabRow.set("IS_TRANSLATION_NEEDED", true);
            adsLayoutTabRow.set("IS_CUSTOMIZABLE", true);
            adsLayoutTabRow.set("TEMPLATE_ID", layoutParams.get("TEMPLATE_ID"));
            containerDataObject.addRow(adsLayoutTabRow);
            CommonUtil.getPersistence().add(containerDataObject);
            Long tabID = (Long)adsLayoutTabRow.get("TAB_ID");
            Long tabPriorityID = (Long)row.get("PRIORITY_ID");
            Row adsLayoutLHS = new Row("ADSLayoutLHS");
            adsLayoutLHS.set("LAYOUT_ID", layoutID);
            adsLayoutLHS.set("TAB_ID", tabID);
            adsLayoutLHS.set("PRIORITY_ID", CustomizationHandler.getMaxPriorityId("ADSLayoutLHS", "LAYOUT_ID", String.valueOf(layoutID)) + 1L);
            containerDataObject.addRow(adsLayoutLHS);
            CommonUtil.getPersistence().update(containerDataObject);
            JSONArray containerDataArray = containerResponse.getJSONArray("DATA");
            int x_coord = 0;
            int y_coord = 0;
            int y_counter = 1;

            for (int x = 0; x < containerDataArray.length(); x++) {
               JSONArray innerContainerDataArray = containerDataArray.getJSONArray(x);

               for (int y = 0; y < innerContainerDataArray.length(); y++) {
                  JSONObject containerData = innerContainerDataArray.getJSONObject(y);
                  Row adsLayoutContainerRow = new Row("ADSLayoutContainers");
                  adsLayoutContainerRow.set("LAYOUT_ID", layoutID);
                  JSONObject productDetails = LayoutUtil.productsMap.get(pointProductID);
                  String productType = productDetails.optString("PRODUCT_TYPE");
                  StringBuilder containerName = new StringBuilder();
                  fwDashboardAdapter.getContainerName(productDetails, containerData, containerName);
                  if (containerName.length() == 0) {
                     adsLayoutContainerRow.set("CONTAINER_NAME", containerData.optString("NAME"));
                  } else {
                     adsLayoutContainerRow.set("CONTAINER_NAME", containerName.toString());
                  }

                  adsLayoutContainerRow.set("WIDTH", 4L);
                  adsLayoutContainerRow.set("HEIGHT", 3L);
                  adsLayoutContainerRow.set("IS_CUSTOMIZABLE", false);
                  containerDataObject.addRow(adsLayoutContainerRow);
                  CommonUtil.getPersistence().update(containerDataObject);
                  Long containerId = (Long)adsLayoutContainerRow.get("CONTAINER_ID");
                  Row adsTabVsContainerRow = new Row("ADSTabVsContainer");
                  adsTabVsContainerRow.set("TAB_ID", tabID);
                  Long priorityId = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabID)) + 1L;
                  adsTabVsContainerRow.set("PRIORITY_ID", priorityId);
                  adsTabVsContainerRow.set("IS_HEADER", false);
                  adsTabVsContainerRow.set("CONTAINER_ID", containerId);
                  adsTabVsContainerRow.set("X_COORDINATE", x_coord);
                  adsTabVsContainerRow.set("Y_COORDINATE", y_coord);
                  x_coord += 4;
                  y_counter++;
                  if (x_coord > 8) {
                     x_coord = 0;
                  }

                  if (y_counter > 3) {
                     y_counter = 1;
                     y_coord += 3;
                  }

                  containerDataObject.addRow(adsTabVsContainerRow);
                  CommonUtil.getPersistence().update(containerDataObject);
                  Row adsContainerVsTypeRow = new Row("ADSContainerVsType");
                  adsContainerVsTypeRow.set("TYPE", "bar");
                  adsContainerVsTypeRow.set("CHART_COLOR", "#0091CC");
                  adsContainerVsTypeRow.set("PRIORITY_ID", priorityId);
                  adsContainerVsTypeRow.set("CONTAINER_ID", containerId);
                  containerDataObject.addRow(adsContainerVsTypeRow);
                  CommonUtil.getPersistence().update(containerDataObject);
                  Row adsDashboardCustomizationRow = new Row("ADSDashboardCustomization");
                  adsDashboardCustomizationRow.set("CONTAINER_ID", containerId);
                  adsDashboardCustomizationRow.set("POINT_PRODUCT_ID", pointProductID);
                  adsDashboardCustomizationRow.set("POINT_PRODUCT_CONTAINER_ID", containerData.optLong("CONTAINER_ID"));
                  if (productType.equalsIgnoreCase("CLOUD_BASED_PRODUCT")) {
                     adsDashboardCustomizationRow.set("POINT_PRODUCT_COMPONENT_KEY", containerData.optString("serverCloudAccountValue"));
                  }

                  containerDataObject.addRow(adsDashboardCustomizationRow);
                  CommonUtil.getPersistence().update(containerDataObject);
                  if (!containerData.getJSONObject("OPTIONS").getJSONObject("DURATION").isEmpty()) {
                     Iterator<String> durationListIterator = containerData.getJSONObject("OPTIONS").getJSONObject("DURATION").keys();
                     Long durationPriorityID = 0L;

                     while (durationListIterator.hasNext()) {
                        String durationKey = durationListIterator.next();
                        String duration = containerData.getJSONObject("OPTIONS").getJSONObject("DURATION").getJSONObject(durationKey).optString("DURATION");
                        Row adsContainerVsDuration = new Row("ADSContainerVsDuration");
                        adsContainerVsDuration.set("CONTAINER_ID", containerId);
                        adsContainerVsDuration.set("DURATION", duration);
                        adsContainerVsDuration.set("PRIORITY_ID", durationPriorityID = durationPriorityID + 1L);
                        adsContainerVsDuration.set("ONCLICK_FUNC", "");
                        containerDataObject.addRow(adsContainerVsDuration);
                        CommonUtil.getPersistence().update(containerDataObject);
                     }
                  } else if (isTimeBasedProduct) {
                     ArrayList<Long> durations = CalendarRangeOffset.getAllOffsetValues();
                     Iterator<Long> durationIterator = durations.listIterator();
                     Long durationPriorityID = 0L;

                     while (durationIterator.hasNext()) {
                        String duration = String.valueOf(durationIterator.next());
                        Row adsContainerVsDuration = new Row("ADSContainerVsDuration");
                        adsContainerVsDuration.set("CONTAINER_ID", containerId);
                        adsContainerVsDuration.set("DURATION", duration);
                        adsContainerVsDuration.set("PRIORITY_ID", durationPriorityID = durationPriorityID + 1L);
                        adsContainerVsDuration.set("TOOL_TIP_TEXT", CalendarRangeOffset.getCalendarRangeOffset(Long.valueOf(duration)).getKey());
                        adsContainerVsDuration.set("ONCLICK_FUNC", "");
                        containerDataObject.addRow(adsContainerVsDuration);
                        CommonUtil.getPersistence().update(containerDataObject);
                     }
                  }
               }
            }

            CommonUtil.getPersistence().update(dataObject);
            JSONObject responseObject = new JSONObject();
            responseObject.put("TAB_ID", tabID);
            return responseObject;
         }
      } catch (Exception var45) {
         LOGGER.log(Level.SEVERE, "Exception while adding incompatible tab", (Throwable)var45);
      }

      return null;
   }

   public static void setDateInRequest(JSONObject request) throws JSONException {
      JSONObject date = new JSONObject();

      CalendarRangeOffset.DateRange dateRange;
      try {
         long duration = Long.valueOf(request.getString("duration"));
         dateRange = CalendarRangeOffset.getCalendarRangeOffset(duration).getDateRange();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while setting the date in request", (Throwable)var7);
         dateRange = CalendarRangeOffset.TODAY.getDateRange();
      }

      DateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      Calendar calendar = Calendar.getInstance();
      calendar.setTimeInMillis(dateRange.getStartTime());
      String startDate = formatter.format(calendar.getTime());
      calendar.setTimeInMillis(dateRange.getEndTime());
      String endDate = formatter.format(calendar.getTime());
      date.put("startDate", startDate);
      date.put("endDate", endDate);
      request.put("DATE", date);
      request.put("startDate", dateRange.getStartTime());
      request.put("endDate", dateRange.getEndTime());
   }

   public static void deleteAllWidgetsRelatedToPointProduct(Long pointProductId) {
      try {
         SelectQuery sel = new SelectQueryImpl(Table.getTable("ADSTabTemplates"));
         sel.addJoin(new Join("ADSTabTemplates", "ADSTabTemplatesVsProductMapping", new String[]{"ID"}, new String[]{"TEMPLATE_ID"}, 1));
         sel.addSelectColumn(Column.getColumn("ADSTabTemplates", "ID"));
         sel.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "UNIQUE_ID"));
         sel.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "TEMPLATE_ID"));
         sel.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "POINT_PRODUCT_ID"));
         sel.setCriteria(new Criteria(Column.getColumn("ADSTabTemplatesVsProductMapping", "POINT_PRODUCT_ID"), pointProductId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(sel);
         ArrayList<Long> templateIds = new ArrayList<>();
         Iterator<Row> iterator = dataObject.getRows("ADSTabTemplates");

         while (iterator.hasNext()) {
            Row row = iterator.next();
            templateIds.add((Long)row.get("ID"));
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSLayoutContainers");
         deleteQuery.addJoin(new Join("ADSLayoutContainers", "ADSDashboardCustomization", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
         deleteQuery.addJoin(new Join("ADSLayoutContainers", "ADSTabVsContainer", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
         deleteQuery.addJoin(new Join("ADSTabVsContainer", "ADSLayoutTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         deleteQuery.setCriteria(
            new Criteria(Column.getColumn("ADSDashboardCustomization", "POINT_PRODUCT_ID"), pointProductId, 0)
               .and(new Criteria(Column.getColumn("ADSLayoutTabs", "TEMPLATE_ID"), templateIds.toArray(), 9))
         );
         CommonUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in deleting all the widgets", (Throwable)var6);
      }
   }

   public static JSONObject getPromotionalContent(Long tabId) {
      JSONObject promotionalContent = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTabVsContainer"));
         selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSDashboardCustomization", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
         selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSLayoutContainers", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
         selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSLayoutTabs", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
         selectQuery.addJoin(new Join("ADSDashboardCustomization", "ADSProducts", new String[]{"POINT_PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2));
         selectQuery.setCriteria(
            new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0)
               .and(new Criteria(Column.getColumn("ADSLayoutContainers", "IS_CUSTOMIZABLE"), true, 0))
         );
         selectQuery.addSelectColumn(Column.getColumn("ADSProducts", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TAB_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TEMPLATE_ID"));
         DataObject dataobject = CommonUtil.getPersistence().get(selectQuery);
         int numberOfProductsInTab = dataobject.size("ADSProducts");
         Long productId = (Long)dataobject.getFirstRow("ADSProducts").get("PRODUCT_ID");
         String productTagName = CommonUtil.getProductTagName(productId, true);
         boolean isActivated = com.manageengine.ads.fw.util.CommonUtil.isProductActivated(productId);
         if (numberOfProductsInTab == 1 && !dataobject.getFirstRow("ADSLayoutTabs").get("TEMPLATE_ID").equals(-1L)) {
            if (com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated(productId) && isActivated) {
               if (!Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))) {
                  promotionalContent = getErrorBannerDetails(productId, "00000002");
                  promotionalContent.put("IS_ERROR_BANNER", true);
                  promotionalContent.put("IS_PROMOTION_NEEDED", true);
                  promotionalContent.put("ACTION", "TROUBLESHOOT");
               } else if (isIncompatibleWidget(productId)) {
                  promotionalContent = getErrorBannerDetails(productId, "00000012");
                  promotionalContent.put("IS_ERROR_BANNER", true);
                  promotionalContent.put("IS_PROMOTION_NEEDED", true);
                  promotionalContent.put("ACTION", "addTabToDashboard");
               }
            } else {
               JSONObject adsProductDetails = DashboardHandler.getProductDetails(productId, true);
               promotionalContent = DashboardHandler.getPromotionalComponent(tabId, adsProductDetails, true, productId, null);
               if (promotionalContent.has("DATA") && !promotionalContent.getJSONObject("DATA").has("links")) {
                  promotionalContent = getErrorBannerDetails(productId, "00000001");
                  promotionalContent.put("IS_ERROR_BANNER", true);
                  promotionalContent.put("ACTION", "INTEGRATION");
               } else {
                  if (!isActivated) {
                     promotionalContent.getJSONObject("DATA").put("trynow", true);
                  }

                  promotionalContent.put("IS_ERROR_BANNER", false);
               }

               promotionalContent.put("IS_PROMOTION_NEEDED", true);
            }
         }

         if (promotionalContent.has("DATA") && promotionalContent.getJSONObject("DATA").has("links")) {
            promotionalContent.put("IS_VALID_PROMOTION", true);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getting promotion component", (Throwable)var9);
      }

      return promotionalContent;
   }

   public static JSONObject getErrorBannerDetails(Long productId, String error) throws Exception {
      JSONObject errorBanner = new JSONObject();
      String productName = LayoutUtil.productsMap.get(productId).optString("DISPLAY_NAME");
      switch (error) {
         case "00000002":
            errorBanner.put(
               "MESSAGE", I18N.getInstance().getBundle().handleGetObject("ads.dashboard.componentdown.errorhandler.text1", new String[]{productName})
            );
            errorBanner.put("LINK_DESC", I18N.getInstance().getBundle().getString("ads.dashboard.troubleshoot.errormessage.text"));
            errorBanner.put("LINK_URL", I18N.getInstance().getBundle().getString("ads.dashboard.troubleshooting.url"));
            break;
         case "00000001":
            errorBanner.put(
               "MESSAGE", I18N.getInstance().getBundle().handleGetObject("ads.dashboard.componentnotintegrated.errormessage.text", new String[]{productName})
            );
            errorBanner.put("LINK_DESC", I18N.getInstance().getBundle().getString("ads.admin.integration_settings.button.integrate_now"));
            errorBanner.put("LINK_URL", I18N.getInstance().getBundle().getString("ads.dashboard.integratenow.url") + productName);
            break;
         case "00000012":
            errorBanner.put(
               "MESSAGE",
               I18N.getInstance()
                  .getBundle()
                  .handleGetObject("ads.dashboard.banner.incompatible_product_version", new String[]{productName, CommonUtil.getProductName()})
            );
            errorBanner.put("LINK_DESC", I18N.getInstance().getBundle().getString("ads.dashboard.incompatible_product_version.sub_message"));
      }

      return errorBanner;
   }

   public static boolean showDomainComponent(Long tabId) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTabVsContainer"));
         selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSDashboardCustomization", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 2));
         selectQuery.addJoin(new Join("ADSDashboardCustomization", "ADSProducts", new String[]{"POINT_PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0));
         selectQuery.addSelectColumn(Column.getColumn("ADSProducts", "*"));
         DataObject dataobject = CommonUtil.getPersistence().get(selectQuery);
         int numberOfProductsInTab = dataobject.size("ADSProducts");
         Long productId = (Long)dataobject.getFirstRow("ADSProducts").get("PRODUCT_ID");
         String productTagName = CommonUtil.getProductTagName(productId, true);
         if (numberOfProductsInTab == 1
            && (
               !com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated(productId)
                  || !Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))
            )) {
            return false;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in showing the promotion component", (Throwable)var6);
      }

      return true;
   }

   public static boolean isOlderVersionThanRequiredVersion(Long pointProductID, Long minBuildVersion) {
      boolean isOutDatedVersion = false;

      try {
         isOutDatedVersion = VersionManager.getProductVersion(pointProductID).optLong("BUILD_NUMBER") < minBuildVersion;
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, "Version Mismatch in Product Tab Addition");
      }

      return isOutDatedVersion;
   }

   public static void setTabProperties(JSONObject params, Long poinProductId, Long tabID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSLayoutTabsVsParams", "TAB_ID"), tabID, 0);
         Iterator<Row> iterator = DBUtil.getRows("ADSLayoutTabsVsParams", criteria);

         while (iterator.hasNext()) {
            Row row = iterator.next();
            params.put(String.valueOf(row.get("PARAM_NAME")), String.valueOf(row.get("PARAM_VALUE")));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getting tab properties", (Throwable)var6);
      }
   }

   public static boolean isTimeBasedProduct(String productType) {
      return productType.equalsIgnoreCase("TIME_BASED_PRODUCT") || productType.equalsIgnoreCase("DOMAIN_AND_WORKGROUP_BASED_PRODUCT");
   }

   public static boolean requiresDisplayDateFormat(Long productId) {
      String dashboardDateFormat = CommonUtil.getProductParamValue(productId, "DASHBOARD_DATE_FORMAT");
      return dashboardDateFormat != null;
   }

   public static boolean hasNoWidgets(Long tabId) {
      try {
         DataObject dataObject = DBUtil.getDataObject("ADSTabVsContainer", "TAB_ID", tabId);
         if (dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting the widget availability", (Throwable)var2);
      }

      return false;
   }

   public static boolean isIncompatibleWidget(Long productId) {
      try {
         DataObject dataObject = DBUtil.getDataObject("ADSTabTemplatesVsProductMapping", "POINT_PRODUCT_ID", productId);
         if (!dataObject.isEmpty()) {
            Long minVersion = (Long)dataObject.getFirstRow("ADSTabTemplatesVsProductMapping").get("MIN_BUILD_VERSION");
            return VersionManager.getProductVersion(productId).optLong("BUILD_NUMBER") < minVersion;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while checking for incompatibility", (Throwable)var3);
      }

      return false;
   }

   public static void updateDurationsForPointProductContainer(JSONObject request) {
      try {
         Long containerId = request.optLong("CONTAINER_ID");
         DataObject dataObject = DBUtil.getDataObject("ADSContainerVsDuration", "CONTAINER_ID", containerId);
         if (!dataObject.isEmpty()) {
            DeleteQuery deleteQuery = new DeleteQueryImpl("ADSContainerVsDuration");
            deleteQuery.setCriteria(new Criteria(Column.getColumn("ADSContainerVsDuration", "CONTAINER_ID"), containerId, 0));
            CommonUtil.getPersistence().delete(deleteQuery);
         }

         setDurationsForPointProductContainer(request);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while setting durations for Widget", (Throwable)var4);
      }
   }

   public static void setDurationsForPointProductContainer(JSONObject request) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Long productId = request.optLong("POINT_PRODUCT_ID");
         JSONObject durationObject = request.getJSONObject("durations");
         String[] durationList = durationObject.optString("DURATION_LIST").replaceAll("\\[|]|\\s", "").split(",");
         String[] tooltipList = durationObject.optString("TOOLTIP_LIST").replaceAll("\\[|]|\"|\\s", "").split(",");
         Long priorityID = 1L;
         fwDashboardAdapter.handleDurationsForWidgetContainer(request);

         for (int i = 0; i < durationList.length; i++) {
            String duration = durationList[i];
            Row containerVsDurationRow = new Row("ADSContainerVsDuration");
            containerVsDurationRow.set("CONTAINER_ID", request.getLong("CONTAINER_ID"));
            containerVsDurationRow.set("DURATION", duration);
            if (durationObject.optBoolean("isCalendarOffset", false)) {
               containerVsDurationRow.set("TOOL_TIP_TEXT", CalendarRangeOffset.getCalendarRangeOffset(Long.valueOf(duration)));
            } else if (tooltipList.length == durationList.length) {
               containerVsDurationRow.set("TOOL_TIP_TEXT", tooltipList[i]);
            }

            containerVsDurationRow.set("ONCLICK_FUNC", durationObject.optString("ONCLICK_FUNC"));
            Long var10 = priorityID;
            priorityID = priorityID + 1L;
            containerVsDurationRow.set("PRIORITY_ID", var10);
            dataObject.addRow(containerVsDurationRow);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while setting durations for Widget", (Throwable)var12);
      }
   }

   static JSONObject getProductStatus(JSONObject errorParams) {
      Long productId = errorParams.getLong("PRODUCT_ID");
      String productTagName = CommonUtil.getProductTagName(productId, true);
      if (!com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated(productId)) {
         errorParams.put("ERROR_CODE", "00000001");
      } else if (!JumpToHandler.isProductActivated(productId)) {
         errorParams.put("ERROR_CODE", "00000014");
      } else if (!Boolean.parseBoolean(JumpToHandler.getTestConnectionData().getString(productTagName))) {
         errorParams.put("ERROR_CODE", "00000002");
      }

      return errorParams;
   }

   static JSONObject getAPIResponse(Long productId, String apiName, Properties apiProperties) throws Exception {
      RestAPI api = new RestAPI();
      api.execute(productId, apiName, apiProperties);
      return api.getResponseJSON() == null ? new JSONObject().put("responseString", api.getResponseText()) : api.getResponseJSON();
   }

   public static JSONObject getDashboardActionApiParam(JSONObject params) throws Exception {
      JSONObject apiParam = new JSONObject();
      Long containerID = params.optLong("containerId");
      DataObject dataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence()
         .get("ADSDashboardCustomization", new Criteria(Column.getColumn("ADSDashboardCustomization", "CONTAINER_ID"), containerID, 0));
      Long productId = 0L;
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getRow("ADSDashboardCustomization");
         productId = (Long)row.get("POINT_PRODUCT_ID");
         apiParam.put("componentName", row.get("POINT_PRODUCT_COMPONENT_KEY"));
      }

      params.put("productID", productId);
      apiParam.put("params", params.getJSONObject("params"));
      apiParam.put("OPERATION", params.getString("operation"));
      return apiParam;
   }

   static {
      FwDashboardAdapter dashboardAdapter = null;

      try {
         dashboardAdapter = (FwDashboardAdapter)ObjectFactory.getInstance().getImpl("FW_DASHBOARD_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in creating dashboard adapter instance ", (Throwable)var5);
      } finally {
         fwDashboardAdapter = dashboardAdapter;
      }
   }
}
