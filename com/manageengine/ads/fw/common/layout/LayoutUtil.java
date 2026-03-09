package com.manageengine.ads.fw.common.layout;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LayoutUtil {
   private static final Logger LOGGER = Logger.getLogger(LayoutUtil.class.getName());
   public static HashMap<Long, JSONObject> productsMap = new HashMap<>();

   public static void loadADSLayoutDetails() {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSProducts"));
         Join productVsTypeJoint = new Join("ADSProducts", "ADSProductsVsTypes", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1);
         Join productVsParamJoint = new Join("ADSProducts", "ADSProductParams", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 2);
         Join productVsMinBuildVersionJoin = new Join(
            "ADSProducts", "ADSTabTemplatesVsProductMapping", new String[]{"PRODUCT_ID"}, new String[]{"POINT_PRODUCT_ID"}, 1
         );
         Join productTypeJoint = new Join("ADSProductsVsTypes", "ADSProductTypes", new String[]{"PRODUCT_TYPE"}, new String[]{"PRODUCT_TYPE"}, 2);
         selectQuery.addSelectColumn(Column.getColumn("ADSProducts", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSProductsVsTypes", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSProductTypes", "*"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabTemplatesVsProductMapping", "*"));
         selectQuery.addJoin(productVsParamJoint);
         selectQuery.addJoin(productVsMinBuildVersionJoin);
         selectQuery.addJoin(productVsTypeJoint);
         selectQuery.addJoin(productTypeJoint);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Iterator<Row> productRows = dataObject.getRows("ADSProducts");

            while (productRows.hasNext()) {
               JSONObject adsProduct = new JSONObject();
               Row productRow = productRows.next();
               Long productID = (Long)productRow.get("PRODUCT_ID");
               String productName = (String)productRow.get("PRODUCT_NAME");
               String productDisplayName = (String)productRow.get("DISPLAY_NAME");
               adsProduct.put("DISPLAY_NAME", productDisplayName);
               adsProduct.put("PRODUCT_ID", productID);
               adsProduct.put("PRODUCT_NAME", productName);
               Row productVsTypeRow = dataObject.getRow("ADSProductTypes", new Criteria(Column.getColumn("ADSProductsVsTypes", "PRODUCT_ID"), productID, 0));
               Row productVsMinVersionRow = dataObject.getRow(
                  "ADSTabTemplatesVsProductMapping", new Criteria(Column.getColumn("ADSTabTemplatesVsProductMapping", "POINT_PRODUCT_ID"), productID, 0)
               );
               if (productVsMinVersionRow != null) {
                  adsProduct.put("MIN_BUILD_VERSION", productVsMinVersionRow.get("MIN_BUILD_VERSION"));
               }

               if (productVsTypeRow != null) {
                  String productType = (String)productVsTypeRow.get("DESCRIPTION");
                  adsProduct.put("PRODUCT_TYPE", productType);
                  adsProduct.put("PRODUCT_TYPE_ID", productVsTypeRow.get("PRODUCT_TYPE"));
               }

               productsMap.put(productID, adsProduct);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while loading product details", (Throwable)var15);
      }
   }

   public static boolean isLayoutNameMatches(Long userId, String layoutName) {
      boolean isLayoutNameMatchesWithUserID = false;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "USER_ID"), userId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("ADSLayout", c);
         if (!dataObj.isEmpty()) {
            isLayoutNameMatchesWithUserID = true;
         } else {
            isLayoutNameMatchesWithUserID = false;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Layout Name not matches with the User Id", (Throwable)var5);
      }

      return isLayoutNameMatchesWithUserID;
   }

   public static boolean isContainerIdMatches(Long loginLayoutId, Long containerId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSLayoutContainers", "CONTAINER_ID"), containerId, 0);
         Iterator it = DBUtil.getRows("ADSLayoutContainers", c);

         while (it.hasNext()) {
            Row mappingRow = (Row)it.next();
            Long layoutId = (Long)mappingRow.get("LAYOUT_ID");
            if (layoutId != 0L && !loginLayoutId.equals(layoutId)) {
               return false;
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Container Id not matches with the Layout Id", (Throwable)var6);
      }

      return true;
   }

   public static boolean isLayoutIdFromComplianceRequest(String layoutID) {
      try {
         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSLayout");
         tableList.add("ADSLayoutGroup");
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_ID"), Long.parseLong(layoutID), 0);
         DataObject dataObject = CommonUtil.getPersistence().get(tableList, c);
         if (dataObject.containsTable("ADSLayoutGroup")) {
            return true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " Layoutid is not received from compliance request ", (Throwable)var4);
      }

      return false;
   }

   public static boolean isLayoutNameFromComplianceRequest(String layoutName) {
      try {
         ArrayList<String> tableList = new ArrayList<>();
         tableList.add("ADSLayout");
         tableList.add("ADSLayoutGroup");
         Criteria c = new Criteria(Column.getColumn("ADSLayout", "LAYOUT_NAME"), layoutName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get(tableList, c);
         if (dataObject.containsTable("ADSLayoutGroup")) {
            return true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " LayoutName is not received from compliance request ", (Throwable)var4);
      }

      return false;
   }

   public static String getLayoutNameFromRequestParams(JSONObject params) {
      String layoutName = "";
      String[] layoutId = new String[]{"LAYOUT_ID"};
      String[] tabId = new String[]{"TAB_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayout"));
      selectQuery.addJoin(new Join("ADSLayout", "ADSLayoutTabs", layoutId, layoutId, 1));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ADSTabVsContainer", tabId, tabId, 1));
      Criteria criteria = null;

      try {
         if (params.has("containerId")) {
            criteria = new Criteria(Column.getColumn("ADSTabVsContainer", "CONTAINER_ID"), params.optLong("containerId"), 0);
         } else if (params.has("tabId")) {
            criteria = new Criteria(Column.getColumn("ADSLayoutTabs", "TAB_ID"), params.optLong("tabId"), 0);
         }

         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayout", "LAYOUT_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabs", "TAB_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabVsContainer", "TAB_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSTabVsContainer", "CONTAINER_ID"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Row row = dataObject.getRow("ADSLayout");
         layoutName = (String)row.get("LAYOUT_NAME");
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting layout name ", (Throwable)var8);
      }

      return layoutName;
   }

   public static JSONObject getLayoutTabParams(long tabId) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutTabsVsParams"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabsVsParams", "TAB_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabsVsParams", "PARAM_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSLayoutTabsVsParams", "PARAM_VALUE"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSLayoutTabsVsParams", "TAB_ID"), tabId, 0));
      DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
      JSONObject params = null;
      if (!dataObject.isEmpty()) {
         params = new JSONObject();
         Iterator<?> iterator = dataObject.getRows("ADSLayoutTabsVsParams");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            params.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
         }
      }

      return params;
   }

   static {
      try {
         loadADSLayoutDetails();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while loading product details", (Throwable)var1);
      }
   }
}
