package com.manageengine.ads.fw.reports.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsUtil {
   public static JSONArray getReportsDataForGlobalSearch(Long userId) throws Exception {
      JSONArray resultArray = new JSONArray();
      SelectQuery select = new SelectQueryImpl(new Table("ADSReportTabs"));
      select.addSelectColumn(Column.getColumn(null, "*"));
      select.addJoin(new Join("ADSReportTabs", "ADSReportCategories", new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2));
      select.addJoin(new Join("ADSReportCategories", "ADSReports", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1));
      Criteria cri = new Criteria(Column.getColumn("ADSReportTabs", "LOGIN_ID"), userId, 0);
      cri = cri.and(new Criteria(Column.getColumn("ADSReportTabs", "IS_ENABLED"), true, 0));
      select.setCriteria(cri);
      DataObject reportsDO = CommonUtil.getPersistence().get(select);
      Iterator<?> it = reportsDO.getRows("ADSReportTabs");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         JSONObject subTabGlobalSearch = new JSONObject();
         String subTabName = (String)row.get("TAB_NAME");
         JSONArray categoryArray = new JSONArray();
         long tabId = (Long)row.get("TAB_ID");
         subTabGlobalSearch.put("DISPLAYNAME", subTabName);
         subTabGlobalSearch.put("TYPE", "SUBTAB");
         Iterator<?> categoryItr = reportsDO.getRows(
            "ADSReportCategories",
            new Criteria(Column.getColumn("ADSReportCategories", "PARENT_CATEGORY_ID"), null, 0)
               .and(new Criteria(Column.getColumn("ADSReportCategories", "TAB_ID"), tabId, 0))
         );
         String categoryDisplayName = "";
         formatReportsCategoryForGlobalSearch(reportsDO, categoryItr, categoryArray, categoryDisplayName, null);
         subTabGlobalSearch.put("LIST", categoryArray);
         subTabGlobalSearch.put("NAME", subTabName.toUpperCase());
         subTabGlobalSearch.put("PRIORITY_ORDER", row.get("PRIORITY_ID"));
         if (!categoryArray.isEmpty()) {
            resultArray.put(subTabGlobalSearch);
         }
      }

      return resultArray;
   }

   private static void formatReportsCategoryForGlobalSearch(
      DataObject reportsDO, Iterator categoryItr, JSONArray resultArray, String categoryDisplayName, Long categoryId
   ) throws DataAccessException {
      Boolean isChildCategory = false;

      while (categoryItr.hasNext()) {
         isChildCategory = true;
         Row categoryRow = (Row)categoryItr.next();
         if (categoryRow.get("PARENT_CATEGORY_ID") == null) {
            categoryDisplayName = (String)categoryRow.get("CATEGORY_NAME");
         } else {
            categoryDisplayName = categoryDisplayName + " - " + categoryRow.get("CATEGORY_NAME");
         }

         categoryId = (Long)categoryRow.get("CATEGORY_ID");
         Iterator<?> subCategoryItr = reportsDO.getRows(
            "ADSReportCategories", new Criteria(Column.getColumn("ADSReportCategories", "PARENT_CATEGORY_ID"), categoryId, 0)
         );
         formatReportsCategoryForGlobalSearch(reportsDO, subCategoryItr, resultArray, categoryDisplayName, categoryId);
         if (categoryRow.get("PARENT_CATEGORY_ID") != null) {
            categoryDisplayName = categoryDisplayName.replace(" - " + categoryRow.get("CATEGORY_NAME"), "");
         }
      }

      if (!isChildCategory) {
         JSONObject categoryGlobalSearch = new JSONObject();
         categoryGlobalSearch.put("DISPLAYNAME", categoryDisplayName);
         categoryGlobalSearch.put("NAME", categoryDisplayName.toUpperCase());
         categoryGlobalSearch.put("TYPE", "CATEGORY");
         JSONArray childArray = new JSONArray();
         categoryGlobalSearch.put("LIST", childArray);
         Iterator<?> childItr = reportsDO.getRows(
            "ADSReports",
            new Criteria(Column.getColumn("ADSReports", "CATEGORY_ID"), categoryId, 0)
               .and(new Criteria(Column.getColumn("ADSReports", "IS_SELECTED"), true, 0))
         );

         while (childItr.hasNext()) {
            Row row = (Row)childItr.next();
            JSONObject childGlobalSearch = new JSONObject();
            String reportName = (String)row.get("REPORT_NAME");
            Long reportId = (Long)row.get("REPORT_ID");
            Long productId = (Long)row.get("PRODUCT_ID");
            Long uniqueId = (Long)row.get("UNIQUE_ID");
            childGlobalSearch.put("DISPLAYNAME", reportName);
            childGlobalSearch.put("MODELID", reportId);
            childGlobalSearch.put("LINKTO", "reports");
            childGlobalSearch.put("ROUTE_NAME", row.get("ROUTE_NAME"));
            childGlobalSearch.put("TYPE", "CHILDMENU");
            childGlobalSearch.put("NAME", categoryDisplayName.toUpperCase() + "_" + reportName.toUpperCase());
            childGlobalSearch.put("PRODUCT_ID", productId);
            childGlobalSearch.put("UNIQUE_ID", uniqueId);
            childGlobalSearch.put("SEARCH_TAG", categoryDisplayName.replaceAll(" - ", ","));
            if (row.get("MENU_ID") != null) {
               childGlobalSearch.put("MENU_ID", row.get("MENU_ID"));
            }

            if (row.get("REPORT_URL") != null) {
               childGlobalSearch.put("REPORT_URL", row.get("REPORT_URL"));
            }

            childArray.put(childGlobalSearch);
         }

         if (!childArray.isEmpty()) {
            resultArray.put(categoryGlobalSearch);
         }
      }
   }
}
