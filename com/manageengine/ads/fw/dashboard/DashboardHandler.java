package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.AuthObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.layout.CustomizationHandler;
import com.manageengine.ads.fw.common.layout.LayoutBean;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductComponentUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class DashboardHandler {
   private static final Logger LOGGER = Logger.getLogger(DashboardHandler.class.getName());

   public static JSONObject getProductDetails(Long tabId) {
      return getProductDetails(tabId, false);
   }

   public static JSONObject getProductDetails(Long criteriaValue, boolean isFwDashboardRequest) {
      JSONObject productDetails = new JSONObject();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         Criteria c;
         if (!isFwDashboardRequest) {
            tableList.add("ADSLayoutTabsVsProducts");
            c = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "TAB_ID"), criteriaValue, 0);
         } else {
            c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), criteriaValue, 0);
         }

         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSProducts");
            productDetails.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
            productDetails.put("PRODUCT_ID", (Long)r.get("PRODUCT_ID"));
            productDetails.put("PRODUCT_NAME", (String)r.get("PRODUCT_NAME"));
            productDetails.put("DISPLAY_NAME", (String)r.get("DISPLAY_NAME"));
            productDetails.put("IS_PRIMARY_PRODUCT", (Boolean)r.get("IS_PRIMARY_PRODUCT"));
            productDetails.put("IS_PRODUCT_INTEGRATED", dO.containsTable("ADSProductDetails"));
            boolean isRemotelyHosted = false;
            if (dO.containsTable("ADSProductDetails")) {
               Row adsProductDetailsRow = dO.getRow("ADSProductDetails");
               isRemotelyHosted = (Boolean)adsProductDetailsRow.get("IS_REMOTELY_HOSTED");
            }

            productDetails.put("IS_REMOTELY_HOSTED", isRemotelyHosted);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured at DashboardHandler : ", (Throwable)var10);
      }

      return productDetails;
   }

   public static JSONObject getQuickLinkDetails(Long conId) {
      JSONObject productDetails = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSQuickLinks", "CONTAINER_ID"), conId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         tableList.add("ADSQuickLinks");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSProducts");
            productDetails.put("IS_ENABLED", (Boolean)r.get("IS_ENABLED"));
            productDetails.put("PRODUCT_ID", (Long)r.get("PRODUCT_ID"));
            productDetails.put("PRODUCT_NAME", (String)r.get("PRODUCT_NAME"));
            productDetails.put("DISPLAY_NAME", (String)r.get("DISPLAY_NAME"));
            productDetails.put("IS_PRIMARY_PRODUCT", (Boolean)r.get("IS_PRIMARY_PRODUCT"));
            productDetails.put("IS_PRODUCT_INTEGRATED", dO.containsTable("ADSProductDetails"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting QuickLinks : ", (Throwable)var7);
      }

      return productDetails;
   }

   public static Long getIntegratedTabId() {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSProductDetails");
         tableList.add("ADSLayoutTabsVsProducts");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         boolean hideUndelegatedComponents = TechnicianUtil.hideUndelegatedComponents();
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence().get("ADSLayoutLHS", (Criteria)null);
         dO.sortRows("ADSLayoutLHS", new SortColumn[]{new SortColumn(Column.getColumn("ADSLayoutLHS", "PRIORITY_ID"), true)});
         if (!dO.isEmpty()) {
            ArrayList<Long> delegatedProducts = new ArrayList<>();
            if (hideUndelegatedComponents) {
               delegatedProducts = TechnicianUtil.getDelegatedProducts();
            }

            Iterator it = dO.getRows("ADSLayoutLHS");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Criteria c = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "TAB_ID"), r.get("TAB_ID"), 0);
               c = c.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), true, 0));
               if (hideUndelegatedComponents) {
                  c = c.and(new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), delegatedProducts.toArray(), 8));
               }

               DataObject dObj = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
               if (dObj.containsTable("ADSProductDetails")) {
                  try {
                     RestAPIUtil.getAPIId((Long)dObj.getFirstRow("ADSLayoutTabsVsProducts").get("PRODUCT_ID"), "LOAD_DASHBOARD_CONTAINERS");
                  } catch (Exception var10) {
                     continue;
                  }

                  return (Long)r.get("TAB_ID");
               }
            }

            it = dO.getRows("ADSLayoutLHS");

            Row rx;
            DataObject dObj;
            do {
               if (!it.hasNext()) {
                  return null;
               }

               rx = (Row)it.next();
               Criteria cx = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "TAB_ID"), rx.get("TAB_ID"), 0);
               cx = cx.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), true, 0));
               cx = cx.and(new Criteria(Column.getColumn("ADSProducts", "IS_PRIMARY_PRODUCT"), true, 0));
               if (hideUndelegatedComponents) {
                  cx = cx.and(new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), delegatedProducts.toArray(), 8));
               }

               dObj = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, cx));
            } while (dObj.isEmpty());

            return (Long)rx.get("TAB_ID");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Integrated Tab ID : ", (Throwable)var11);
      }

      return null;
   }

   public static Long getTabId(String productName) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSProducts");
         tableList.add("ADSLayoutTabsVsProducts");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSLayoutTabsVsProducts", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSLayoutTabsVsProducts");
            Criteria cr = new Criteria(Column.getColumn("ADSLayoutTabsVsProducts", "TAB_ID"), r.get("TAB_ID"), 0);
            cr = cr.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), true, 0));
            DataObject dObj = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, cr));
            if (!dObj.isEmpty()) {
               return (Long)r.get("TAB_ID");
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Tab ID : ", (Throwable)var8);
      }

      return null;
   }

   public static JSONArray getProductsList() {
      return getProductsList("GET_WIDGET_DETAILS");
   }

   public static JSONArray getProductsList(String widgetAPI) {
      JSONArray productsList = new JSONArray();

      try {
         DataObject dO = CommonUtil.getPersistence().get(Arrays.asList("ADSProductDetails", "ADSProducts"), (Criteria)null);
         dO.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         Iterator i = dO.getRows("ADSProducts", (Criteria)null);
         Long userId = UserHandler.getUserId();

         while (i.hasNext()) {
            Row r = (Row)i.next();
            JSONObject productDetails = new JSONObject();
            productDetails.put("COMPONENT_ID", (Long)r.get("PRODUCT_ID"));
            productDetails.put("COMPONENT_NAME", r.get("DISPLAY_NAME"));
            if (TechnicianUtil.isProductDelegated(userId, (Long)r.get("PRODUCT_ID")) && ProductComponentUtil.isProductRunning((Long)r.get("PRODUCT_ID"))) {
               try {
                  RestAPIUtil.getAPIId((Long)r.get("PRODUCT_ID"), widgetAPI);
               } catch (Exception var8) {
                  continue;
               }

               if ((Boolean)r.get("IS_ENABLED")) {
                  productsList.put(productDetails);
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Product List : ", (Throwable)var9);
      }

      return productsList;
   }

   public static ArrayList getUsedWidgetsList(long productId, long tabId) {
      ArrayList<String> usedWidgets = new ArrayList<>();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSTabVsContainer"));
         selectQuery.addJoin(new Join("ADSTabVsContainer", "ADSDashboardCustomization", new String[]{"CONTAINER_ID"}, new String[]{"CONTAINER_ID"}, 1));
         Criteria criteria = new Criteria(Column.getColumn("ADSDashboardCustomization", "POINT_PRODUCT_ID"), productId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0));
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("ADSDashboardCustomization", "*"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator i = dataObject.getRows("ADSDashboardCustomization");

         while (i.hasNext()) {
            try {
               Row s = (Row)i.next();
               usedWidgets.add(String.valueOf((Long)s.get("POINT_PRODUCT_CONTAINER_ID")));
            } catch (Exception var10) {
               LOGGER.log(Level.SEVERE, "Exception occurred while getting Used Widget List : ", (Throwable)var10);
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at DashboardHandler : ", (Throwable)var11);
      }

      return usedWidgets;
   }

   public static JSONObject addComponent(long layoutId, long tabId, JSONObject data) {
      JSONObject responseStatus = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject containerDetails = (JSONObject)data.get("CONTAINERDETAILS");
         JSONObject componentDetails = (JSONObject)data.get("COMPONENTDETAILS");
         Long productId = containerDetails.getLong("PRODUCT_ID");
         if (containerDetails.has("PRODUCT_NAME")) {
            productId = CommonUtil.getProductId(containerDetails.optString("PRODUCT_NAME", null));
         }

         DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSLAYOUTCONTAINERS");
         r.set("LAYOUT_ID", layoutId);
         r.set("CONTAINER_NAME", componentDetails.optString("COMPONENT_DISPLAY_NAME", null));
         r.set("WIDTH", containerDetails.getLong("WIDTH"));
         r.set("HEIGHT", containerDetails.has("HEIGHT") ? containerDetails.getLong("HEIGHT") : 0L);
         r.set("IS_CUSTOMIZABLE", containerDetails.getBoolean("IS_CUSTOMIZABLE"));
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         long containerId = (Long)r.get("CONTAINER_ID");
         long priority = CustomizationHandler.getMaxPriorityId("ADSTabVsContainer", "TAB_ID", String.valueOf(tabId)) + 1L;
         dataobject = CommonUtil.getPersistence().constructDataObject();
         r = new Row("ADSTabVsContainer");
         r.set("TAB_ID", tabId);
         r.set("CONTAINER_ID", containerId);
         r.set("PRIORITY_ID", priority);
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         dataobject = CommonUtil.getPersistence().constructDataObject();
         r = new Row("ADSDashboardCustomization");
         r.set("CONTAINER_ID", containerId);
         r.set("POINT_PRODUCT_ID", productId);
         r.set("POINT_PRODUCT_CONTAINER_ID", containerDetails.getLong("CONTAINER_ID"));
         dataobject.addRow(r);
         CommonUtil.getPersistence().add(dataobject);
         addContainerOptions((JSONObject)data.get("CONTAINEROPTIONS"), containerId);
         responseStatus.put("sSTATUS", rb.getString("ads.home.layout.dashboard.widget_added_msg"));
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occurred while adding component : ", (Throwable)var16);
      }

      return responseStatus;
   }

   public static void addContainerOptions(JSONObject options, Long containerId) {
      try {
         JSONObject typeDetails = options.get("TYPE") instanceof JSONObject ? (JSONObject)options.get("TYPE") : new JSONObject(options.getString("TYPE"));
         JSONObject durationDetails = options.get("DURATION") instanceof JSONObject
            ? (JSONObject)options.get("DURATION")
            : new JSONObject(options.getString("DURATION"));
         if (typeDetails.length() > 0) {
            Iterator keys = typeDetails.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               JSONObject typeValues = (JSONObject)typeDetails.get(key);
               DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("ADSContainerVsType");
               r.set("CONTAINER_ID", containerId);
               r.set("TYPE", typeValues.optString("TYPE", null));
               r.set("ICON_STYLE", typeValues.optString("ICON_STYLE", null));
               r.set("TOOL_TIP_TEXT", typeValues.optString("TOOL_TIP_TEXT", null));
               r.set("ONCLICK_FUNC", typeValues.optString("ONCLICK_FUNC", null));
               r.set("PRIORITY_ID", typeValues.getLong("PRIORITY_ID"));
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
            }
         }

         if (durationDetails.length() > 0) {
            Iterator keys = durationDetails.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               JSONObject durationValues = (JSONObject)durationDetails.get(key);
               DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("ADSContainerVsDuration");
               r.set("CONTAINER_ID", containerId);
               r.set("DURATION", durationValues.optString("DURATION", null));
               r.set("TOOL_TIP_TEXT", durationValues.optString("TOOL_TIP_TEXT", null));
               r.set("ONCLICK_FUNC", durationValues.optString("ONCLICK_FUNC", null));
               r.set("PRIORITY_ID", durationValues.getLong("PRIORITY_ID"));
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while adding container options : ", (Throwable)var9);
      }
   }

   public static JSONArray getTabList(long layoutId) {
      return getTabList(layoutId, null);
   }

   public static JSONArray getTabList(long layoutId, Long userId) {
      JSONArray enabledTabs = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         LayoutBean layout = new LayoutBean();
         JSONObject tabDetails = layout.getTabs(layoutId, rb);
         JSONArray tabs = JSONUtil.getOrderedJSONArray(tabDetails);

         for (int i = 0; i < tabs.length(); i++) {
            JSONObject tab = tabs.getJSONObject(i);
            JSONObject productDetails = getProductDetails(tab.getLong("TAB_ID"));

            try {
               productDetails.getLong("PRODUCT_ID");
            } catch (Exception var12) {
               enabledTabs.put(tab);
            }

            try {
               RestAPIUtil.getAPIId(productDetails.getLong("PRODUCT_ID"), "LOAD_DASHBOARD_CONTAINERS");
            } catch (Exception var13) {
               continue;
            }

            if ((productDetails.getBoolean("IS_PRIMARY_PRODUCT") || productDetails.getBoolean("IS_PRODUCT_INTEGRATED"))
               && (userId == null || TechnicianUtil.isProductDelegated(userId, productDetails.getLong("PRODUCT_ID")))
               && productDetails.has("IS_ENABLED")
               && productDetails.getBoolean("IS_ENABLED")) {
               enabledTabs.put(tab);
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Tabs List :", (Throwable)var14);
      }

      return enabledTabs;
   }

   public static JSONArray getContainerList(long tabId) {
      JSONArray list = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSTabVsContainer", "TAB_ID"), tabId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSTabVsContainer", c);
         Iterator i = dataobject.getRows("ADSTabVsContainer", c);

         while (i.hasNext()) {
            Row r = (Row)i.next();
            list.put((Long)r.get("CONTAINER_ID"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Container List : ", (Throwable)var7);
      }

      return list;
   }

   public static JSONObject getSecondaryComponentDetails(long containerId) {
      JSONObject componentDetails = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSDashboardCustomization", "CONTAINER_ID"), containerId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSDashboardCustomization", c);
         Row r = dO.getFirstRow("ADSDashboardCustomization");
         componentDetails.put("CONTAINER_ID", (Long)r.get("POINT_PRODUCT_CONTAINER_ID"));
         Long productId = (Long)r.get("POINT_PRODUCT_ID");
         componentDetails.put("PRODUCT_ID", productId);
         c = new Criteria(Column.getColumn("ADSProductsVsTypes", "PRODUCT_ID"), productId, 0);
         dO = CommonUtil.getPersistence().get("ADSProductsVsTypes", c);
         r = dO.getFirstRow("ADSProductsVsTypes");
         componentDetails.put("PRODUCT_TYPE", (Long)r.get("PRODUCT_TYPE"));
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Secondary component details : ", (Throwable)var7);
      }

      return componentDetails;
   }

   public static void removeSecondaryComponentDetails(long productId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSDashboardCustomization", "POINT_PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSDashboardCustomization", c);
         Iterator i = dO.getRows("ADSDashboardCustomization", c);

         while (i.hasNext()) {
            Row r = (Row)i.next();
            WidgetsHandler.removeComponent((Long)r.get("CONTAINER_ID"));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while removing Secondary component details : ", (Throwable)var6);
      }
   }

   public static void updateEmbedWidgetName(long tabId, long containerId, String containerName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "TAB_ID"), tabId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "CONTAINER_ID"), containerId, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSEmbedWidgetDetails", c);
         Iterator i = dO.getRows("ADSEmbedWidgetDetails", c);

         while (i.hasNext()) {
            Row r = (Row)i.next();
            r.set("CONTAINER_NAME", containerName);
            dO.updateRow(r);
         }

         CommonUtil.getPersistenceLite().update(dO);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating embed widget name : ", (Throwable)var9);
      }
   }

   public static long getLayoutId(long userId) {
      Long layoutId = 0L;

      try {
         LayoutBean layout = new LayoutBean();
         JSONObject layoutDataModel = layout.getLayout(userId, null);
         layoutId = layoutDataModel.getLong("LAYOUT_ID");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Layout ID : ", (Throwable)var5);
      }

      return layoutId;
   }

   public static long getLayoutId(long userId, String layoutName) {
      Long layoutId = 0L;

      try {
         LayoutBean layout = new LayoutBean();
         JSONObject layoutDataModel = layout.getLayout(userId, layoutName);
         layoutId = layoutDataModel.getLong("LAYOUT_ID");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Layout ID : ", (Throwable)var6);
      }

      return layoutId;
   }

   public static JSONObject getTabContainerDetails(Long tabId, HttpServletRequest request, JSONObject layoutParams) {
      JSONObject tabContainers = new JSONObject();

      try {
         LayoutBean layout = new LayoutBean();
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         tabContainers = layout.getTabContainerDetails(tabId, rb, false, request);
         JSONArray lhsContainersData = tabContainers.getJSONArray("DATA");
         JSONArray headerList = new JSONArray();
         JSONArray typeList = new JSONArray();
         boolean isHeaderAvailable = false;
         boolean isHeaderChanged = layoutParams.optBoolean("isHeaderChanged", false);
         boolean isMultipleHeaders = false;
         JSONObject selectedHeaders = new JSONObject();

         try {
            selectedHeaders = new JSONObject(layoutParams.optString("domainName"));
            isMultipleHeaders = true;
         } catch (JSONException var26) {
            isMultipleHeaders = false;
            LOGGER.log(Level.INFO, "The tab contains only a single header");
         }

         boolean isNoProductDelegated = true;

         for (int i = 0; i < lhsContainersData.length(); i++) {
            JSONArray containers = lhsContainersData.getJSONArray(i);

            for (int j = 0; j < containers.length(); j++) {
               JSONObject containerData = containers.getJSONObject(j);
               JSONObject componentDetails = getSecondaryComponentDetails(containerData.getLong("CONTAINER_ID"));
               String productName = CommonUtil.getProductDisplayName(componentDetails.getLong("PRODUCT_ID"));
               Long productType = componentDetails.has("PRODUCT_TYPE") ? componentDetails.getLong("PRODUCT_TYPE") : null;
               Long productId = componentDetails.getLong("PRODUCT_ID");
               if (!TechnicianUtil.isProductDelegated(Long.parseLong(layoutParams.optString("userId")), productId)) {
                  containers.remove(j);
               }

               isNoProductDelegated = false;
               Boolean getHeader = productType != null;

               for (int k = 0; k < typeList.length(); k++) {
                  if (productType == null || productType.equals(typeList.getLong(k))) {
                     getHeader = false;
                  }
               }

               if (getHeader) {
                  isHeaderAvailable = true;
                  typeList.put(productType);
                  Boolean isAvailable = true;
                  new JSONObject();
                  JSONObject header;
                  if (productType == 1L) {
                     if (isHeaderChanged) {
                        if (isMultipleHeaders) {
                           header = getDomainDetails(request, rb, "ads.common.text.domain", selectedHeaders.optString(String.valueOf(productType), null));
                        } else {
                           header = getDomainDetails(request, rb, "ads.common.text.domain", layoutParams.optString("domainName"));
                        }
                     } else if (isMultipleHeaders) {
                        header = getDomainDetails(request, rb, "ads.common.text.domain", selectedHeaders.optString(String.valueOf(productType), null));
                     } else {
                        header = getDomainDetails(request, rb, "ads.common.text.domain");
                     }
                  } else {
                     header = getHeaderDetails(productId, productType, layoutParams, request);
                     if (header.has("CONTAINER_NAME") && header.optString("CONTAINER_NAME").equals("service-unavailable")) {
                        isAvailable = false;
                     }

                     if (isMultipleHeaders) {
                        boolean isWidgetAdded = selectedHeaders.optString(String.valueOf(productType), "").isEmpty();
                        if (!isWidgetAdded) {
                           header.getJSONObject("data").put("currentDomain", selectedHeaders.optString(String.valueOf(productType)));
                        }
                     }
                  }

                  if (isAvailable && header.length() != 0) {
                     headerList.put(header);
                  }
               }

               containerData.put("PRODUCT_NAME", productName);
               containerData.put("PRODUCT_TYPE", productType);
            }
         }

         if (lhsContainersData.length() == 0) {
            tabContainers.put("HEADER", getDomainDetails(request, rb, "ads.home.layout.header.select_domain"));
         } else if (headerList.length() == 1) {
            JSONObject headerDetails = headerList.getJSONObject(0);
            JSONObject data = headerDetails.getJSONObject("data");
            String labelText = rb.getString("ads.common.text.select") + " " + data.optString("label", null) + " :";
            data.put("label", labelText);
            tabContainers.put("HEADER", headerList.getJSONObject(0));
         } else if (isHeaderAvailable) {
            JSONObject lhsHeader = new JSONObject();
            lhsHeader.put("component", "domain-selection");
            lhsHeader.put("data", headerList);
            tabContainers.put("HEADER", lhsHeader);
         } else if (isNoProductDelegated) {
            tabContainers.put("isNoProductDelegated", true);
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Tab Container Details : ", (Throwable)var27);
      }

      return tabContainers;
   }

   public static JSONObject getHeaderDetails(Long productId, Long productType, JSONObject layoutParams, HttpServletRequest request) throws Exception {
      JSONObject headerDetails = new JSONObject();

      try {
         HttpSession session = request.getSession();
         if (session.getAttribute("headerDetails" + productType) != null && layoutParams.optBoolean("isHeaderChange")) {
            return (JSONObject)session.getAttribute("headerDetails" + productType);
         }

         RestAPI api = new RestAPI();
         Properties params = new Properties();
         params.put("params", layoutParams.toString());
         api.execute(productId, "GET_HEADER_DETAILS", params);
         headerDetails = new JSONObject(api.getResponseText());
         session.setAttribute("headerDetails" + productType, headerDetails);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Header Details : ", (Throwable)var8);
         headerDetails.put("CONTAINER_NAME", "service-unavailable");
         headerDetails.put("DATA", "ads.restapi.error.service_unavailable");
      }

      return headerDetails;
   }

   public static JSONObject getDomainDetails(HttpServletRequest request, ADSResourceBundle rb, String labelText) {
      return getDomainDetails(request, rb, labelText, null);
   }

   public static JSONObject getDomainDetails(HttpServletRequest request, ADSResourceBundle rb, String labelText, String currentDomain) {
      try {
         HttpSession session = request.getSession();
         AuthObject authObject = (AuthObject)session.getAttribute("AUTH_OBJECT");
         JSONArray domainsList = ADSDomainHandler.getAllowedDomainsList();
         JSONArray domainSelectionList = new JSONArray();

         for (int i = 0; i < domainsList.length(); i++) {
            JSONObject domainData = domainsList.getJSONObject(i);
            JSONObject data = new JSONObject();
            data.put("SERVER_VALUE", domainData.optString("DOMAIN_NAME", null));
            data.put("CLIENT_VALUE", domainData.optString("DOMAIN_FLAT_NAME", null));
            domainSelectionList.put(data);
         }

         String domainName = authObject.getDomainName().equals(ADSAuthenticatorUtil.ADS_AUTHENTICATION)
            ? ADSDomainHandler.getDefaultDomainName()
            : authObject.getDomainName();
         JSONObject domainDetails = new JSONObject();
         domainDetails.put("domainList", domainSelectionList);
         domainDetails.put("currentDomain", currentDomain == null ? domainName : currentDomain);
         domainDetails.put("PRODUCT_TYPE", 1L);
         domainDetails.put("label", rb.getString(labelText));
         JSONObject lhsHeader = new JSONObject();
         lhsHeader.put("component", "domain-selection");
         lhsHeader.put("data", domainDetails);
         return lhsHeader;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Domain Details : ", (Throwable)var11);
         return null;
      }
   }

   public static String getProductType(long productId) {
      String productType = String.valueOf(1L);

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductsVsTypes", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProductsVsTypes", c);
         Row r = dO.getFirstRow("ADSProductsVsTypes");
         productType = String.valueOf((Long)r.get("PRODUCT_TYPE"));
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Product type : ", (Throwable)var6);
      }

      return productType;
   }

   public static JSONObject getHeaderComponent(HttpServletRequest request, ADSResourceBundle rb) {
      JSONObject result = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSLayoutTabsVsHeaderComponent", (Criteria)null);
         Iterator it = dO.getRows("ADSLayoutTabsVsHeaderComponent", (Criteria)null);

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String headerComponent = (String)row.get("HEADER_COMPONENT");
            result.put(String.valueOf(row.get("TAB_ID")), getComponentData(headerComponent, request, rb));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Header Component : ", (Throwable)var7);
      }

      return result;
   }

   private static JSONObject getComponentData(String componentName, HttpServletRequest request, ADSResourceBundle rb) {
      JSONObject lhsHeader = new JSONObject();

      try {
         if (componentName.equals("dsp-dashboard-selection")) {
            HttpSession session = request.getSession();
            AuthObject authObject = (AuthObject)session.getAttribute("AUTH_OBJECT");
            JSONArray domainsList = ADSDomainHandler.getAllowedDomainsList();
            JSONArray domainSelectionList = new JSONArray();
            JSONObject data = new JSONObject();
            data.put("SERVER_VALUE", "Workgroup Servers");
            data.put("CLIENT_VALUE", "Workgroup Servers");
            domainSelectionList.put(data);

            for (int i = 0; i < domainsList.length(); i++) {
               JSONObject domainData = domainsList.getJSONObject(i);
               data = new JSONObject();
               data.put("SERVER_VALUE", domainData.optString("DOMAIN_NAME", null));
               data.put("CLIENT_VALUE", domainData.optString("DOMAIN_FLAT_NAME", null));
               domainSelectionList.put(data);
            }

            String domainName = authObject.getDomainName().equals(ADSAuthenticatorUtil.ADS_AUTHENTICATION)
               ? ADSDomainHandler.getDefaultDomainName()
               : authObject.getDomainName();
            if (domainName == null || domainName.equalsIgnoreCase("")) {
               domainName = "Workgroup Servers";
            }

            JSONObject domainDetails = new JSONObject();
            domainDetails.put("dashboardList", domainSelectionList);
            domainDetails.put("currentDashboardView", domainName);
            domainDetails.put("label", "Showing");
            lhsHeader.put("component", "dsp-dashboard-selection");
            lhsHeader.put("data", domainDetails);
         } else if (componentName.equals("domain-selection")) {
            lhsHeader = getDomainDetails(request, rb, "ads.home.layout.header.select_domain");
         } else {
            lhsHeader.put("component", componentName);
            lhsHeader.put("data", new JSONObject());
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Component Data : ", (Throwable)var11);
      }

      return lhsHeader;
   }

   public static JSONObject getPromotionalComponent(Long tabId, JSONObject productDetails) {
      return getPromotionalComponent(tabId, productDetails, false, productDetails.getLong("PRODUCT_ID"), null);
   }

   public static JSONObject getPromotionalComponent(Long tabId, JSONObject productDetails, HttpServletRequest request) {
      return getPromotionalComponent(tabId, productDetails, false, productDetails.getLong("PRODUCT_ID"), request);
   }

   public static JSONObject getPromotionalComponent(
      Long tabId, JSONObject productDetails, boolean isFwDashboardRequest, Long productId, HttpServletRequest request
   ) {
      JSONObject result = new JSONObject();

      try {
         ADSResourceBundle rb;
         if (request != null) {
            rb = I18N.getInstance().getBundle(request);
         } else {
            rb = I18N.getInstance().getBundle();
         }

         JSONObject data = new JSONObject();
         data.put("productDetails", productDetails);
         List tablesList = new ArrayList();
         tablesList.add("ADSLayoutTabsVsPromotion");
         tablesList.add("ADSLayoutTabsVsPromotionLinks");
         Criteria cri = null;
         if (isFwDashboardRequest) {
            cri = new Criteria(Column.getColumn("ADSLayoutTabsVsPromotion", "PRODUCT_ID"), productId, 0);
         } else {
            cri = new Criteria(Column.getColumn("ADSLayoutTabsVsPromotion", "TAB_ID"), tabId, 0);
         }

         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dataObject = CommonUtil.getPersistence().get(QueryConstructor.get(tablesList, isLeftJoins, cri));
         if (!dataObject.isEmpty()) {
            Row row1 = dataObject.getFirstRow("ADSLayoutTabsVsPromotion");
            data.put("description", row1.get("DESCRIPTION"));
            data.put("downloadLink", rb.getString(CommonUtil.getDownloadUrl(productId)));
            data.put("screenShotIcon", row1.get("SCREENSHOT_ICON"));
            data.put("buyNowLink", rb.getString((String)row1.get("BUY_NOW_LINK")));
            data.put("heading", row1.get("HEADING"));
            if (!productDetails.optBoolean("IS_ACTIVATED", true)) {
               data.put("trynow", true);
            }

            Criteria linkCriteria = new Criteria(Column.getColumn("ADSLayoutTabsVsPromotionLinks", "PROMOTION_ID"), row1.get("PROMOTION_ID"), 0);
            Iterator iterator = dataObject.getRows("ADSLayoutTabsVsPromotionLinks", linkCriteria);
            JSONArray linkArray = new JSONArray();

            while (iterator.hasNext()) {
               Row row2 = (Row)iterator.next();
               JSONObject link = new JSONObject();
               link.put("LINK", rb.getString((String)row2.get("LINK")));
               link.put("DISPLAY_NAME", row2.get("DISPLAY_NAME"));
               linkArray.put(link);
            }

            data.put("links", linkArray);
            if (isFwDashboardRequest) {
               data.put("productDetails", productDetails);
            }
         }

         String parentAppName = CommonUtil.getParentAppName();
         if (!CommonUtil.isSameProduct(parentAppName) && CommonUtil.isProductIntegrated(parentAppName) && !isFwDashboardRequest) {
            JSONObject parentSettings = JumpToHandler.getProductSettings(parentAppName);
            parentSettings = parentSettings.getJSONObject(String.valueOf(parentSettings.keys().next()));
            String parentJumptoUrl = CommonUtil.getProductParamValue("PARENT_JUMPTO_URL");
            parentJumptoUrl = parentJumptoUrl + CommonUtil.getProductDisplayName(productId);
            parentSettings.put("API_URL", parentJumptoUrl);
            String url = CommonUtil.constructURL(parentSettings).toString();
            data.put("PRODUCT_NAME", CommonUtil.getProductName(productDetails.getLong("PRODUCT_ID")));
            data.put("URL", url);
            data.put("IS_CUSTOM_APP", productDetails.optString("IS_CUSTOM_APP", String.valueOf(false)));
            data.put("IS_INTEGRATED", CommonUtil.isProductIntegrated(productDetails.getLong("PRODUCT_ID")));
            data.put("TARGET", parentSettings.optString("TARGET"));
         }

         result.put("CONTAINER_NAME", "dashboard/dashboard-promotion");
         result.put("IS_CUSTOM", true);
         result.put("DATA", data);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception while processing promotional component", (Throwable)var18);
      }

      return result;
   }

   public static JSONObject getPromotionalComponent(Long productId) {
      JSONObject result = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject data = new JSONObject();
         JSONObject adsProductDetails = getProductDetails(productId, true);
         List tablesList = new ArrayList();
         tablesList.add("ADSLayoutTabsVsPromotion");
         tablesList.add("ADSLayoutTabsVsPromotionLinks");
         Criteria cri = new Criteria(Column.getColumn("ADSLayoutTabsVsPromotion", "PRODUCT_ID"), productId, 0);
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dataObject = CommonUtil.getPersistence().get(QueryConstructor.get(tablesList, isLeftJoins, cri));
         if (!dataObject.isEmpty()) {
            Row row1 = dataObject.getFirstRow("ADSLayoutTabsVsPromotion");
            data.put("description", row1.get("DESCRIPTION"));
            data.put("downloadLink", rb.getString(CommonUtil.getDownloadUrl(productId)));
            data.put("screenShotIcon", row1.get("SCREENSHOT_ICON"));
            data.put("buyNowLink", rb.getString((String)row1.get("BUY_NOW_LINK")));
            data.put("heading", row1.get("HEADING"));
            if (!adsProductDetails.optBoolean("IS_ACTIVATED", true)) {
               data.put("trynow", true);
            }

            Criteria linkCriteria = new Criteria(Column.getColumn("ADSLayoutTabsVsPromotionLinks", "PROMOTION_ID"), row1.get("PROMOTION_ID"), 0);
            Iterator iterator = dataObject.getRows("ADSLayoutTabsVsPromotionLinks", linkCriteria);
            JSONArray linkArray = new JSONArray();

            while (iterator.hasNext()) {
               Row row2 = (Row)iterator.next();
               JSONObject link = new JSONObject();
               link.put("LINK", rb.getString((String)row2.get("LINK")));
               link.put("DISPLAY_NAME", row2.get("DISPLAY_NAME"));
               linkArray.put(link);
            }

            data.put("links", linkArray);
            data.put("productDetails", adsProductDetails);
         }

         result.put("CONTAINER_NAME", "dashboard/dashboard-promotion");
         result.put("IS_CUSTOM", true);
         result.put("DATA", data);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while processing promotional component", (Throwable)var15);
      }

      return result;
   }

   public static JSONObject getAdditionalParams(Long tabId, HttpServletRequest request, JSONObject layoutParams) {
      try {
         HttpSession session = request.getSession();
         Criteria cri = new Criteria(Column.getColumn("ADSLayoutTabsVsParams", "TAB_ID"), tabId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSLayoutTabsVsParams", cri);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("ADSLayoutTabsVsParams");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String paramType = (String)row.get("PARAM_TYPE");
               String paramName = (String)row.get("PARAM_NAME");
               String paramValue = (String)row.get("PARAM_VALUE");
               if (paramType.equalsIgnoreCase("REQUEST")) {
                  layoutParams.put(paramName, request.getAttribute(paramValue));
               } else if (paramType.equalsIgnoreCase("SESSION")) {
                  layoutParams.put(paramName, session.getAttribute(paramValue));
               } else {
                  layoutParams.put(paramName, paramValue);
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Additional Params : ", (Throwable)var11);
      }

      return layoutParams;
   }

   public static boolean isDashboardRequest(JSONObject layoutParams) {
      boolean isDashboardRequest = false;
      if (layoutParams.has("layoutName")) {
         try {
            String layoutName = layoutParams.optString("layoutName", null);
            ArrayList<String> tableList = new ArrayList<>();
            tableList.add("ADSLayout");
            tableList.add("ADSLayoutGroup");
            Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
            DataObject dataObject = CommonUtil.getPersistence().get(tableList, criteria);
            if (!dataObject.containsTable("ADSLayoutGroup")) {
               isDashboardRequest = true;
            }
         } catch (DataAccessException var6) {
            LOGGER.log(Level.SEVERE, "Exception occurred while checking Dashboard request : ", (Throwable)var6);
         }
      } else if (layoutParams.optBoolean("isEmbedDashboard")) {
         isDashboardRequest = true;
      }

      return isDashboardRequest;
   }

   public static Long addLayout(String layoutName, Long userId) {
      Long layoutID = null;

      try {
         Criteria layoutCriteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
         layoutCriteria = layoutCriteria.and(new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0));
         layoutID = (Long)DBUtil.getColumnValue("ADSLayout", "LAYOUT_ID", layoutCriteria);
         if (layoutID == null) {
            DataObject dataobject = com.manageengine.ads.fw.common.util.CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("ADSLayout");
            r.set("LAYOUT_NAME", layoutName);
            r.set("USER_ID", userId);
            dataobject.addRow(r);
            CommonUtil.getPersistence().add(dataobject);
            layoutID = (Long)r.get("LAYOUT_ID");
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while adding layout : ", (Throwable)var6);
      }

      return layoutID;
   }
}
