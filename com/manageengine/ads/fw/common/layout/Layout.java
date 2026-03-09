package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class Layout implements LayoutConstants {
   private static final Logger LOGGER = Logger.getLogger(Layout.class.getName());

   public JSONObject getLayoutNamesBasedOnGroup(Long userId, String layoutGroupName) {
      JSONObject layoutData = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         Criteria layoutGroupNameCriteria = null;
         if (layoutGroupName != null && !layoutGroupName.equals("")) {
            layoutGroupNameCriteria = new Criteria(Column.getColumn("ADSLayoutGroup", "LAYOUT_GROUP_NAME"), layoutGroupName, 0);
            c = c.and(layoutGroupNameCriteria);
            c = c.and(new Criteria(Column.getColumn("ADSLayout", "PRIORITY_ID"), -1, 5));
         } else {
            c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), 1L, 0));
         }

         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSLayout");
         tableList.add("ADSLayoutGroup");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         if (dO.isEmpty()) {
            c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), null, 0);
            if (layoutGroupNameCriteria != null) {
               c = c.and(layoutGroupNameCriteria);
            }

            dO = CommonUtil.getPersistence().get(tableList, c);
            if (dO.isEmpty() && layoutGroupNameCriteria != null) {
               dO = CommonUtil.getPersistence().get(tableList, layoutGroupNameCriteria);
            }
         }

         Iterator<Row> layoutRows = dO.getRows("ADSLayout");

         while (layoutRows.hasNext()) {
            JSONObject layoutJSONObject = new JSONObject();
            Row layoutRow = layoutRows.next();

            for (String col : layoutRow.getColumns()) {
               layoutJSONObject.put(col, layoutRow.get(col));
            }

            layoutData.put(layoutRow.get("PRIORITY_ID").toString(), layoutJSONObject);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var14);
      }

      return layoutData;
   }

   public JSONObject getDataModel(Long userId, String layoutName) {
      JSONObject layoutDataModel = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_GROUP_ID"), null, 0));
         Criteria layoutNameCriteria = null;
         if (layoutName != null && !layoutName.equals("")) {
            layoutNameCriteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
            c = c.and(layoutNameCriteria);
         }

         DataObject dO = CommonUtil.getPersistence().get("ADSLayout", c);
         if (dO.isEmpty()) {
            c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), null, 0);
            if (layoutNameCriteria != null) {
               c = c.and(layoutNameCriteria);
            }

            dO = CommonUtil.getPersistence().get("ADSLayout", c);
            if (dO.isEmpty() && layoutNameCriteria != null) {
               dO = CommonUtil.getPersistence().get("ADSLayout", layoutNameCriteria);
            } else if (dO.isEmpty()) {
               c = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), 1L, 0);
               dO = CommonUtil.getPersistence().get("ADSLayout", c);
            }
         }

         Row layoutRow = dO.getRow("ADSLayout");

         for (String col : layoutRow.getColumns()) {
            layoutDataModel.put(col, layoutRow.get(col));
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var11);
      }

      return layoutDataModel;
   }

   public JSONObject getLayoutDetails(String userId, String layoutName, String locale) {
      JSONObject layoutDetails = new JSONObject();

      try {
         LayoutBean layout = new LayoutBean();
         ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(I18NUtil.getLocale(locale)) : I18N.getInstance().getBundle();
         JSONObject layoutDataModel = layout.getLayout(Long.parseLong(userId), layoutName);
         Long refreshInterval = layoutDataModel.has("REFRESH_INTERVAL") ? (Long)layoutDataModel.get("REFRESH_INTERVAL") : null;
         JSONObject refreshData = new JSONObject();
         refreshData.put("IS_REFRESH_NEEDED", refreshInterval != null);
         refreshData.put("REFRESH_INTERVAL", refreshInterval);
         layoutDetails.put("REFRESH_DATA", refreshData);
         layoutDetails.put("LAYOUT", layoutDataModel);
         Long layoutId = layoutDataModel.getLong("LAYOUT_ID");
         Long tabId = TabsHandler.getTabIdWithLowestPriority(layoutId);
         JSONObject tabDetails = layout.getTabs(layoutId);
         layoutDetails.put("TABS", getOrderedJSONArray(tabDetails));
         JSONObject tabContainerDataModel = layout.getTabContainers(tabId);
         JSONObject rhsContainerDataModel = layout.getRHSContainers(layoutId);
         JSONObject headerContainerDataModel = layout.getHeaderContainers(tabId);
         Iterator iterator = tabContainerDataModel.keys();

         while (iterator.hasNext()) {
            String iden = (String)iterator.next();
            JSONObject conDetails = (JSONObject)tabContainerDataModel.get(iden);
            Long conId = conDetails.getLong("CONTAINER_ID");
            JSONObject containerData = layout.getContainer(conId);
            JSONObject conOptions = layout.getContainerOptions(conId);
            JSONObject conMenus = layout.getContainerMenus(conId, rb);
            conDetails.put("OPTIONS", conOptions);
            conDetails.put("MENUS", getOrderedJSONArray(conMenus));
            conDetails.put(
               "NAME",
               containerData.optBoolean("IS_TRANSLATION_NEEDED", true)
                  ? rb.getString(containerData.optString("CONTAINER_NAME", null))
                  : containerData.optString("CONTAINER_NAME", null)
            );
            conDetails.put("WIDTH", containerData.optString("WIDTH", "0"));
            conDetails.put("HEIGHT", containerData.optString("HEIGHT", "0"));
         }

         JSONObject lhsData = new JSONObject();
         lhsData.put("IS_CUSTOM", "false");
         lhsData.put("DATA", getOrderedContainers(tabContainerDataModel));
         layoutDetails.put("LHSDATA", lhsData);
         Iterator iteratorx = rhsContainerDataModel.keys();

         while (iteratorx.hasNext()) {
            String iden = (String)iteratorx.next();
            JSONObject conDetails = (JSONObject)rhsContainerDataModel.get(iden);
            Long conId = conDetails.getLong("CONTAINER_ID");
            JSONObject containerData = layout.getContainer(conId);
            JSONObject conOptions = layout.getContainerOptions(conId);
            JSONObject conMenus = layout.getContainerMenus(conId, rb);
            conDetails.put("OPTIONS", conOptions);
            conDetails.put("MENUS", getOrderedJSONArray(conMenus));
            conDetails.put(
               "NAME",
               containerData.optBoolean("IS_TRANSLATION_NEEDED", true)
                  ? rb.getString(containerData.optString("CONTAINER_NAME", null))
                  : containerData.optString("CONTAINER_NAME", null)
            );
            conDetails.put("WIDTH", containerData.optString("WIDTH", "0"));
            conDetails.put("HEIGHT", containerData.optString("HEIGHT", "0"));
         }

         JSONObject rhsData = new JSONObject();
         rhsData.put("IS_CUSTOM", "false");
         rhsData.put("DATA", getOrderedContainers(rhsContainerDataModel));
         layoutDetails.put("RHSDATA", rhsData);
         Iterator iteratorxx = headerContainerDataModel.keys();

         while (iteratorxx.hasNext()) {
            String iden = (String)iteratorxx.next();
            JSONObject conDetails = (JSONObject)headerContainerDataModel.get(iden);
            Long conId = conDetails.getLong("CONTAINER_ID");
            JSONObject containerData = layout.getContainer(conId);
            JSONObject conOptions = layout.getContainerOptions(conId);
            JSONObject conMenus = layout.getContainerMenus(conId, rb);
            conDetails.put("OPTIONS", conOptions);
            conDetails.put("MENUS", getOrderedJSONArray(conMenus));
            conDetails.put(
               "NAME",
               containerData.optBoolean("IS_TRANSLATION_NEEDED", true)
                  ? rb.getString(containerData.optString("CONTAINER_NAME", null))
                  : containerData.optString("CONTAINER_NAME", null)
            );
            conDetails.put("WIDTH", containerData.optString("WIDTH", "0"));
            conDetails.put("HEIGHT", containerData.optString("HEIGHT", "0"));
         }

         JSONObject headerData = new JSONObject();
         rhsData.put("IS_CUSTOM", "false");
         rhsData.put("DATA", getOrderedContainers(headerContainerDataModel));
         layoutDetails.put("HEADERDATA", headerData);
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var25);
      }

      return layoutDetails;
   }

   private static JSONArray getOrderedJSONArray(JSONObject jsonData) {
      JSONArray result = new JSONArray();

      try {
         int index = 0;
         int currentLength = 0;

         for (int dataLength = jsonData.length(); currentLength < dataLength; currentLength++) {
            while (!jsonData.has(index + "")) {
               index++;
            }

            result.put(jsonData.getJSONObject(index + ""));
            index++;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var5);
      }

      return result;
   }

   private static JSONArray getOrderedContainers(JSONObject containers) {
      JSONArray result = new JSONArray();

      try {
         int currentWidth = 0;
         int currentCount = 0;
         int length = containers.length();
         int index = 0;
         JSONArray containerRow = new JSONArray();

         while (currentCount < length) {
            while (!containers.has(index + "")) {
               index++;
            }

            int width = containers.getJSONObject(index + "").getInt("WIDTH");
            if (currentWidth + width <= 100) {
               containerRow.put(containers.getJSONObject(index + ""));
               currentWidth += width;
               currentCount++;
               index++;
            } else {
               result.put(containerRow);
               currentWidth = width;
               containerRow = new JSONArray();
               containerRow.put(containers.getJSONObject(index + ""));
               currentCount++;
               index++;
            }
         }

         if (containerRow.length() != 0) {
            result.put(containerRow);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var8);
      }

      return result;
   }

   public static JSONObject updateEmbedWidgetDetails(JSONObject params) {
      JSONObject result = new JSONObject();
      Long UniqueId = -1L;
      Long refreshTime = 120L;
      String locale = "en_US";
      String accessToken = null;

      try {
         if (params.has("UNIQUE_ID")) {
            UniqueId = params.getLong("UNIQUE_ID");
            Criteria c = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "UNIQUE_ID"), params.getLong("UNIQUE_ID"), 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSEmbedWidgetDetails", c);
            Row r = dO.getFirstRow("ADSEmbedWidgetDetails");
            if (params.optBoolean("IS_REGENERATE_URL")) {
               accessToken = generateAccessToken();
               r.set("ACCESS_TOKEN", accessToken);
               refreshTime = (Long)r.get("REFRESH_INTERVAL");
            } else {
               refreshTime = params.getLong("REFRESH_INTERVAL");
               if (refreshTime >= 60L && refreshTime <= 1440L) {
                  r.set("REFRESH_INTERVAL", refreshTime);
               }

               accessToken = (String)r.get("ACCESS_TOKEN");
            }

            dO.updateRow(r);
            CommonUtil.getPersistenceLite().update(dO);
         } else {
            if (params.has("locale")) {
               locale = params.optString("locale", null);
            }

            Criteria c = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "CONTAINER_ID"), params.getLong("containerId"), 0);
            c = c.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "USER_ID"), params.getLong("userId"), 0));
            if (params.has("domainName")) {
               c = c.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "DOMAIN_NAME"), params.optString("domainName", null), 0));
            }

            c = c.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "TAB_ID"), params.getLong("tabId"), 0));
            c = c.and(new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "LOCALE"), locale, 0));
            DataObject dO = CommonUtil.getPersistence().get("ADSEmbedWidgetDetails", c);
            if (dO.isEmpty()) {
               accessToken = generateAccessToken();
               Row r = new Row("ADSEmbedWidgetDetails");
               r.set("CONTAINER_ID", params.getLong("containerId"));
               r.set("USER_ID", params.getLong("userId"));
               if (params.has("domainName")) {
                  r.set("DOMAIN_NAME", params.optString("domainName", null));
               }

               r.set("LOCALE", locale);
               r.set("GRAPH_TYPE", params.optString("type", null));
               r.set("DURATION", params.optString("duration", null));
               r.set("CONTAINER_NAME", params.optString("name", null));
               r.set("TAB_ID", params.getLong("tabId"));
               r.set("REFRESH_INTERVAL", 120L);
               r.set("ACCESS_TOKEN", accessToken);
               dO.addRow(r);
               CommonUtil.getPersistence().add(dO);
               r = dO.getFirstRow("ADSEmbedWidgetDetails");
               UniqueId = (Long)r.get("UNIQUE_ID");
            } else {
               Row r = dO.getFirstRow("ADSEmbedWidgetDetails");
               UniqueId = (Long)r.get("UNIQUE_ID");
               refreshTime = (Long)r.get("REFRESH_INTERVAL");
               accessToken = (String)r.get("ACCESS_TOKEN");
            }
         }

         result.put("ID", UniqueId);
         result.put("REFRESH_INTERVAL", refreshTime);
         result.put("ACCESS_TOKEN", accessToken);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var9);
      }

      return result;
   }

   public static JSONObject getEmbedWidgetDetails(Long id) {
      JSONObject result = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "UNIQUE_ID"), id, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSEmbedWidgetDetails", c);
         result = JSONUtil.getTableFirstRowAsJSON(dO, "ADSEmbedWidgetDetails");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var4);
      }

      return result;
   }

   private static String getCurrentDomainNameFromDB(Criteria c, JSONObject params) {
      Long rowCount = DBUtil.getCount("ADSEmbedDashboardDetails", c);
      String newDomainNameFromRequest = params.optString("domainName", null);
      String currentDomainNameFromDB = null;

      try {
         DataObject dob = CommonUtil.getPersistence().get("ADSEmbedDashboardDetails", c);
         if (rowCount > 1L) {
            Iterator it = dob.getRows("ADSEmbedDashboardDetails");

            while (it.hasNext()) {
               Row allRows = (Row)it.next();
               String domainName = (String)allRows.get("DOMAIN_NAME");
               boolean isBothDomainJson = JSONUtil.isJSONValid(newDomainNameFromRequest) && JSONUtil.isJSONValid(domainName);
               if (isBothDomainJson) {
                  JSONObject currentDomain = new JSONObject(domainName);
                  JSONObject newDomain = new JSONObject(newDomainNameFromRequest);
                  if (JSONUtil.isSubset(currentDomain, newDomain) || JSONUtil.isSubset(newDomain, currentDomain)) {
                     currentDomainNameFromDB = domainName;
                  } else if (newDomainNameFromRequest.equals(domainName)) {
                     currentDomainNameFromDB = domainName;
                  }
               } else if (newDomainNameFromRequest.equals(domainName)) {
                  currentDomainNameFromDB = domainName;
               } else if (JSONUtil.isJSONValid(newDomainNameFromRequest)) {
                  JSONObject newDomain = new JSONObject(newDomainNameFromRequest);

                  for (String key : newDomain.keySet()) {
                     String value = newDomain.getString(key);
                     if (domainName.equals(value)) {
                        currentDomainNameFromDB = domainName;
                     }
                  }
               } else if (JSONUtil.isJSONValid(newDomainNameFromRequest)) {
                  JSONObject currentDomain = new JSONObject(domainName);

                  for (String keyx : currentDomain.keySet()) {
                     String value = currentDomain.getString(keyx);
                     if (newDomainNameFromRequest.equals(value)) {
                        currentDomainNameFromDB = domainName;
                     }
                  }
               }
            }
         } else {
            Row r = dob.getFirstRow("ADSEmbedDashboardDetails");
            currentDomainNameFromDB = (String)r.get("DOMAIN_NAME");
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var14);
      }

      return currentDomainNameFromDB;
   }

   public static JSONObject updateEmbedDashboardDetails(JSONObject params) {
      Long uniqueId = -1L;
      Long refreshTime = 120L;
      String locale = "en_US";
      String accessToken = null;
      JSONObject result = new JSONObject();

      try {
         if (params.has("UNIQUE_ID")) {
            uniqueId = params.getLong("UNIQUE_ID");
            Criteria c = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "UNIQUE_ID"), params.getLong("UNIQUE_ID"), 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSEmbedDashboardDetails", c);
            Row r = dO.getFirstRow("ADSEmbedDashboardDetails");
            if (params.optBoolean("IS_REGENERATE_URL")) {
               accessToken = generateAccessToken();
               r.set("ACCESS_TOKEN", accessToken);
               refreshTime = (Long)r.get("REFRESH_INTERVAL");
            } else {
               refreshTime = params.getLong("REFRESH_INTERVAL");
               if (refreshTime >= 60L && refreshTime <= 1440L) {
                  r.set("REFRESH_INTERVAL", refreshTime);
               }

               accessToken = (String)r.get("ACCESS_TOKEN");
            }

            dO.updateRow(r);
            CommonUtil.getPersistenceLite().update(dO);
         } else {
            if (params.has("locale")) {
               locale = params.optString("locale", null);
            }

            Criteria c = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "USER_ID"), params.getLong("userId"), 0);
            c = c.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "TAB_ID"), params.getLong("tabId"), 0));
            c = c.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "LOCALE"), locale, 0));
            DataObject dobWithoutDomainCriteria = CommonUtil.getPersistence().get("ADSEmbedDashboardDetails", c);
            Criteria cr = c.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "DOMAIN_NAME"), params.optString("domainName", null), 0));
            DataObject dobWithDomainCriteria = CommonUtil.getPersistence().get("ADSEmbedDashboardDetails", cr);
            if (!dobWithoutDomainCriteria.isEmpty()) {
               Row r = dobWithoutDomainCriteria.getFirstRow("ADSEmbedDashboardDetails");
               String currentDomainNameFromDB = getCurrentDomainNameFromDB(c, params);
               if (currentDomainNameFromDB == null) {
                  currentDomainNameFromDB = (String)r.get("DOMAIN_NAME");
               }

               String newDomainNameFromRequest = params.optString("domainName", null);
               boolean isBothDomainJson = JSONUtil.isJSONValid(newDomainNameFromRequest) && JSONUtil.isJSONValid(currentDomainNameFromDB);
               boolean isBothDomainSame = currentDomainNameFromDB.equals(newDomainNameFromRequest);
               if (isBothDomainJson && isBothDomainSame) {
                  Row row = dobWithDomainCriteria.getFirstRow("ADSEmbedDashboardDetails");
                  uniqueId = (Long)row.get("UNIQUE_ID");
                  refreshTime = (Long)row.get("REFRESH_INTERVAL");
                  accessToken = (String)row.get("ACCESS_TOKEN");
               } else if (isBothDomainJson && !isBothDomainSame) {
                  JSONObject newDomain = new JSONObject(newDomainNameFromRequest);
                  JSONObject currentDomain = new JSONObject(currentDomainNameFromDB);
                  if (!JSONUtil.isSubset(currentDomain, newDomain) && !JSONUtil.isSubset(newDomain, currentDomain)) {
                     accessToken = generateAccessToken();
                     DataObject dObj = CommonUtil.getPersistence().constructDataObject();
                     Row ro = new Row("ADSEmbedDashboardDetails");
                     ro.set("TAB_ID", params.getLong("tabId"));
                     ro.set("USER_ID", params.getLong("userId"));
                     if (params.has("domainName")) {
                        ro.set("DOMAIN_NAME", params.optString("domainName", null));
                     }

                     ro.set("LOCALE", locale);
                     ro.set("REFRESH_INTERVAL", 120L);
                     ro.set("ACCESS_TOKEN", accessToken);
                     dObj.addRow(ro);
                     CommonUtil.getPersistence().update(dObj);
                     ro = dObj.getFirstRow("ADSEmbedDashboardDetails");
                     uniqueId = (Long)ro.get("UNIQUE_ID");
                  } else {
                     Criteria cri = c.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "DOMAIN_NAME"), currentDomainNameFromDB, 0));
                     Row ro = DBUtil.getRowFromTable("ADSEmbedDashboardDetails", cri);
                     ro.set("DOMAIN_NAME", newDomainNameFromRequest);
                     dobWithoutDomainCriteria.updateRow(ro);
                     CommonUtil.getPersistenceLite().update(dobWithoutDomainCriteria);
                     accessToken = (String)ro.get("ACCESS_TOKEN");
                  }
               } else if (isBothDomainSame || !JSONUtil.isJSONValid(newDomainNameFromRequest) && !JSONUtil.isJSONValid(currentDomainNameFromDB)) {
                  if (!isBothDomainJson) {
                     if (!dobWithDomainCriteria.isEmpty()) {
                        Row row = dobWithDomainCriteria.getFirstRow("ADSEmbedDashboardDetails");
                        uniqueId = (Long)row.get("UNIQUE_ID");
                        refreshTime = (Long)row.get("REFRESH_INTERVAL");
                        accessToken = (String)row.get("ACCESS_TOKEN");
                     } else {
                        accessToken = generateAccessToken();
                        DataObject dObj = CommonUtil.getPersistence().constructDataObject();
                        Row ro = new Row("ADSEmbedDashboardDetails");
                        ro.set("TAB_ID", params.getLong("tabId"));
                        ro.set("USER_ID", params.getLong("userId"));
                        if (params.has("domainName")) {
                           ro.set("DOMAIN_NAME", params.optString("domainName", null));
                        }

                        ro.set("LOCALE", locale);
                        ro.set("REFRESH_INTERVAL", 120L);
                        ro.set("ACCESS_TOKEN", accessToken);
                        dObj.addRow(ro);
                        CommonUtil.getPersistence().update(dObj);
                        ro = dObj.getFirstRow("ADSEmbedDashboardDetails");
                        uniqueId = (Long)ro.get("UNIQUE_ID");
                     }
                  } else {
                     uniqueId = (Long)r.get("UNIQUE_ID");
                     refreshTime = (Long)r.get("REFRESH_INTERVAL");
                     accessToken = (String)r.get("ACCESS_TOKEN");
                  }
               } else {
                  Criteria cri = c.and(new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "DOMAIN_NAME"), currentDomainNameFromDB, 0));
                  Row ro = DBUtil.getRowFromTable("ADSEmbedDashboardDetails", cri);
                  ro.set("DOMAIN_NAME", newDomainNameFromRequest);
                  dobWithoutDomainCriteria.updateRow(ro);
                  CommonUtil.getPersistenceLite().update(dobWithoutDomainCriteria);
                  accessToken = (String)ro.get("ACCESS_TOKEN");
               }
            } else {
               accessToken = generateAccessToken();
               Row rx = new Row("ADSEmbedDashboardDetails");
               rx.set("TAB_ID", params.getLong("tabId"));
               rx.set("USER_ID", params.getLong("userId"));
               if (params.has("domainName")) {
                  rx.set("DOMAIN_NAME", params.optString("domainName", null));
               }

               rx.set("LOCALE", locale);
               rx.set("REFRESH_INTERVAL", 120L);
               rx.set("ACCESS_TOKEN", accessToken);
               dobWithoutDomainCriteria.addRow(rx);
               CommonUtil.getPersistence().add(dobWithoutDomainCriteria);
               rx = dobWithoutDomainCriteria.getFirstRow("ADSEmbedDashboardDetails");
               uniqueId = (Long)rx.get("UNIQUE_ID");
            }
         }

         result.put("ID", uniqueId);
         result.put("REFRESH_INTERVAL", refreshTime);
         result.put("ACCESS_TOKEN", accessToken);
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var19);
      }

      return result;
   }

   public static void updateLayoutRefreshInterval(Long layoutId, Long refreshInterval) {
      try {
         if (refreshInterval <= 0L) {
            refreshInterval = null;
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
         DataObject dataObject = CommonUtil.getPersistenceLite().get("ADSLayout", criteria);
         Row row = dataObject.getRow("ADSLayout");
         row.set("REFRESH_INTERVAL", refreshInterval);
         dataObject.updateRow(row);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var5);
      }
   }

   public static Long getLayoutRefreshInterval(Long layoutId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
      DataObject dataObject = CommonUtil.getPersistenceLite().get("ADSLayout", criteria);
      Row row = dataObject.getRow("ADSLayout");
      return row != null ? (Long)row.get("REFRESH_INTERVAL") : null;
   }

   public static JSONObject getEmbedDashboardDetails(Long id) {
      JSONObject result = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "UNIQUE_ID"), id, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSEmbedDashboardDetails", c);
         result = JSONUtil.getTableFirstRowAsJSON(dO, "ADSEmbedDashboardDetails");
         Locale locale = UserHandler.getUserAdapter().getLocale(result.getLong("USER_ID"));
         ADSResourceBundle rb = locale != null ? I18N.getInstance().getBundle(locale) : I18N.getInstance().getBundle();
         String tabName = TabsHandler.getTabName(result.getLong("TAB_ID"), rb);
         result.put("TAB_NAME", tabName);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var7);
      }

      return result;
   }

   public static String getLayoutName(Long layoutId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), layoutId, 0);
      DataObject dataObject = CommonUtil.getPersistence().get("ADSLayout", criteria);
      if (!dataObject.isEmpty()) {
         String layoutName = (String)dataObject.getRow("ADSLayout").get("LAYOUT_NAME");
         return I18N.getInstance().getBundle().handleGetObject(layoutName).toString();
      } else {
         return null;
      }
   }

   public static String generateAccessToken() {
      String accessToken = null;

      try {
         accessToken = UUID.randomUUID().toString().replace("-", "");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var2);
      }

      return accessToken;
   }

   public static JSONObject getEmbedDashboard(String accessToken) {
      JSONObject result = new JSONObject();

      try {
         Criteria dashboardCriteria = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "ACCESS_TOKEN"), accessToken, 0);
         Row row = DBUtil.getRowFromTable("ADSEmbedDashboardDetails", dashboardCriteria);
         if (row != null && !EmbedDashboardUtils.isLinkExpired((Long)row.get("EXPIRY_ON"))) {
            Long UniqueId = (Long)row.get("UNIQUE_ID");
            Long refreshTime = (Long)row.get("REFRESH_INTERVAL");
            String locale = (String)row.get("LOCALE");
            result.put("UNIQUE_ID", UniqueId);
            result.put("REFRESH_INTERVAL", refreshTime);
            result.put("LOCALE", locale);
            result.put("USER_ID", (Long)row.get("USER_ID"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var7);
      }

      return result;
   }

   public static JSONObject getEmbedWidget(String accessToken) {
      JSONObject result = new JSONObject();

      try {
         Criteria widgetCriteria = new Criteria(Column.getColumn("ADSEmbedWidgetDetails", "ACCESS_TOKEN"), accessToken, 0);
         Row row = DBUtil.getRowFromTable("ADSEmbedWidgetDetails", widgetCriteria);
         if (row != null && !EmbedDashboardUtils.isLinkExpired((Long)row.get("EXPIRY_ON"))) {
            Long UniqueId = (Long)row.get("UNIQUE_ID");
            Long refreshTime = (Long)row.get("REFRESH_INTERVAL");
            String locale = (String)row.get("LOCALE");
            result.put("UNIQUE_ID", UniqueId);
            result.put("REFRESH_INTERVAL", refreshTime);
            result.put("LOCALE", locale);
            result.put("USER_ID", (Long)row.get("USER_ID"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occured at Layout : ", (Throwable)var7);
      }

      return result;
   }
}
