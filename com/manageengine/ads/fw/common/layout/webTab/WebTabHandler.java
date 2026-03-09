package com.manageengine.ads.fw.common.layout.webTab;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.layout.customization.TabsHandler;
import com.manageengine.ads.fw.common.layout.customization.WidgetsHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WebTabHandler {
   private static final Logger LOGGER = Logger.getLogger(WebTabHandler.class.getName());

   public static JSONObject addTabDetails(JSONObject params) throws Exception {
      Long tabId = null;
      Long layoutId = null;
      JSONObject responseObj = new JSONObject();
      JSONObject containerParams = params.getJSONObject("CONTAINER_PARAMS");
      String tabName = params.optString("TAB_NAME");
      WebTabAdapter tabAdapter = (WebTabAdapter)ObjectFactory.getInstance().getImpl("WEB_TAB_ADAPTER_IMPL");
      Long actionId = tabAdapter.addActionsForWebTab(params);
      DataObject dataobject = CommonUtil.getPersistence().constructDataObject();
      Row r = new Row("ADSLayout");
      r.set("LAYOUT_NAME", tabName);
      dataobject.addRow(r);
      CommonUtil.getPersistence().add(dataobject);
      layoutId = (Long)r.get("LAYOUT_ID");
      r.set("LAYOUT_NAME", tabName + "_" + layoutId);
      dataobject.updateRow(r);
      CommonUtil.getPersistence().update(dataobject);
      tabId = TabsHandler.addTab(layoutId, tabName);
      dataobject = CommonUtil.getPersistence().constructDataObject();
      r = new Row("FwWebTabs");
      r.set("LAYOUT_ID", layoutId);
      r.set("ACTION_ID", actionId);
      r.set("TAB_NAME", tabName);
      r.set("IS_CUSTOMIZABLE", Boolean.TRUE);
      r.set("IS_DEFAULT", Boolean.FALSE);
      dataobject.addRow(r);
      CommonUtil.getPersistence().add(dataobject);
      responseObj.put("TAB_ID", tabId);
      responseObj.put("LAYOUT_ID", layoutId);
      containerParams.put("TAB_ID", tabId);
      containerParams.put("LAYOUT_ID", layoutId);
      Long containerId = WidgetsHandler.addContainer(containerParams);
      return responseObj;
   }

   public static Long getActionTypeID(String actionTypeName) throws DataAccessException, BaseStatusCode {
      DataObject dataObject = CommonUtil.getPersistence()
         .get("ADSActionTypes", new Criteria(Column.getColumn("ADSActionTypes", "TYPE_NAME"), actionTypeName, 0));
      if (!dataObject.isEmpty()) {
         Row actionTypeRow = dataObject.getFirstRow("ADSActionTypes");
         return (Long)actionTypeRow.get("TYPE_ID");
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static void removeWebTab(JSONObject params) throws DataAccessException {
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSActions");
      deleteQuery.addJoin(new Join("ADSActions", "FwWebTabs", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
      deleteQuery.setCriteria(new Criteria(Column.getColumn("FwWebTabs", "LAYOUT_ID"), params.optLong("layoutId"), 0));
      CommonUtil.getPersistence().delete(deleteQuery);
      deleteQuery = new DeleteQueryImpl("ADSLayout");
      deleteQuery.setCriteria(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), params.optLong("layoutId"), 0));
      CommonUtil.getPersistence().delete(deleteQuery);
   }

   public static void setTabOrder(JSONArray tabDetails) throws BaseStatusCode, DataAccessException {
      JSONObject currentWebTabs = new JSONObject();

      for (int i = 0; i < tabDetails.length(); i++) {
         JSONObject container = tabDetails.getJSONObject(i);
         currentWebTabs.put(String.valueOf(container.getLong("TAB_ID")), container.getLong("PRIORITY_ID"));
      }

      List<String> tableList = new ArrayList<>();
      tableList.add("FwWebTabs");
      tableList.add("ADSActions");
      DataObject dObj = CommonUtil.getPersistence()
         .get(QueryConstructor.get(tableList, new Criteria(Column.getColumn("FwWebTabs", "IS_CUSTOMIZABLE"), Boolean.TRUE, 0)));

      for (int i = 0; i < tabDetails.length(); i++) {
         JSONObject object = tabDetails.getJSONObject(i);
         Long tabId = Long.parseLong(String.valueOf(object.get("TAB_ID")));
         Long priority = Long.parseLong(String.valueOf(object.get("PRIORITY_ID")));
         Row rowData = dObj.getRow("FwWebTabs", new Criteria(Column.getColumn("FwWebTabs", "TAB_ID"), tabId, 0));
         if (rowData == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         Row actionRow = dObj.getRow("ADSActions", rowData);
         actionRow.set("PRIORITY", priority);
         dObj.updateRow(actionRow);
      }

      CommonUtil.getPersistence().update(dObj);
   }

   public static void updateTabDetails(JSONObject params) throws DataAccessException {
      UpdateQuery updateQuery = new UpdateQueryImpl("FwWebTabs");
      Criteria criteria = new Criteria(Column.getColumn("FwWebTabs", "TAB_ID"), params.optLong("tabId"), 0);
      criteria = criteria.and(new Criteria(Column.getColumn("FwWebTabs", "IS_DEFAULT"), Boolean.FALSE, 0));
      updateQuery.setCriteria(criteria);
      updateQuery.setUpdateColumn("IS_ENABLED", params.optBoolean("tabStatus"));
      updateQuery.setUpdateColumn("TAB_NAME", params.optString("tabName"));
      CommonUtil.getPersistence().update(updateQuery);
   }

   public static Integer getMaximumTabPriority() {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("FwWebTabs"));
         query.addJoin(new Join("FwWebTabs", "ADSActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
         query.addSelectColumn(Column.getColumn("FwWebTabs", "TAB_ID"));
         query.addSelectColumn(Column.getColumn("ADSActions", "ACTION_NAME"));
         query.addSelectColumn(Column.getColumn("ADSActions", "ACTION_ID"));
         query.addSelectColumn(Column.getColumn("ADSActions", "PRIORITY"));
         DataObject dobj = CommonUtil.getPersistence().get(query);
         dobj.sortRows("ADSActions", new SortColumn[]{new SortColumn("ADSActions", "PRIORITY", Boolean.FALSE)});
         return Integer.parseInt(String.valueOf(dobj.getFirstRow("ADSActions").get("PRIORITY")));
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting total web tabs count", (Throwable)var2);
         return 0;
      }
   }

   public static boolean hasEditAccess(Long layoutId) {
      try {
         WebTabAdapter tabAdapter = (WebTabAdapter)ObjectFactory.getInstance().getImpl("WEB_TAB_ADAPTER_IMPL");
         return tabAdapter.isAllowedToEditWebTab(layoutId);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting total web tabs count", (Throwable)var2);
         return Boolean.FALSE;
      }
   }
}
