package com.manageengine.ads.fw.reports.favourites;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class MyFavRepHandler {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public static void saveLayout(JSONObject json) throws Exception {
      DataObject dobjCat = null;
      DataObject dobjRep = null;
      ArrayList<Long> catNotToDelete = new ArrayList<>();
      ArrayList<Long> repNotToDelete = new ArrayList<>();
      Criteria selCriLogin = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), AuthUtil.getUserCredential().getLoginId(), 0);
      SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMyFavCategory"));
      sq.addSelectColumn(Column.getColumn("ADSMyFavCategory", "PRIORITY").maximum());
      Criteria crPriority = new Criteria(Column.getColumn("ADSMyFavCategory", "IS_DEFAULT"), true, 0);
      crPriority = crPriority.and(selCriLogin);
      sq.setCriteria(crPriority);
      long priority = getMaximumPriority(sq);
      dobjCat = CommonUtil.getPersistence().get("ADSMyFavCategory", (Criteria)null);
      dobjRep = CommonUtil.getPersistence().get("ADSMyFavReports", (Criteria)null);
      if (!dobjCat.isEmpty()) {
         for (int i = 0; i < json.length(); i++) {
            JSONObject rep = json.getJSONObject(String.valueOf(i));
            if (rep.getLong("priority") == 0L) {
               catNotToDelete.add(rep.getLong("catId"));
               Criteria catRow = new Criteria(Column.getColumn("ADSMyFavCategory", "CATEGORY_ID"), rep.getLong("catId"), 0);
               Row favCat = dobjCat.getRow("ADSMyFavCategory", catRow);
               if (!(Boolean)favCat.get("IS_DEFAULT")) {
                  favCat.set("PRIORITY", priority);
                  dobjCat.updateRow(favCat);
                  priority++;
               }
            }

            repNotToDelete.add(rep.getLong("id"));
            Criteria repRow = new Criteria(Column.getColumn("ADSMyFavReports", "FAV_REP_ID"), rep.getLong("id"), 0);
            Row favReport = dobjRep.getRow("ADSMyFavReports", repRow);
            favReport.set("CATEGORY_ID", rep.getLong("catId"));
            favReport.set("DISPLAY_NAME", rep.get("name"));
            favReport.set("PRIORITY", rep.getLong("priority") + 1L);
            favReport.set("REPORT_URL", (String)rep.get("url"));
            favReport.set("PRODUCT_ID", rep.getLong("productId"));
            dobjRep.updateRow(favReport);
         }

         List joinCatAndRep = new ArrayList();
         joinCatAndRep.add("ADSMyFavCategory");
         joinCatAndRep.add("ADSMyFavReports");
         DataObject myFavDO = null;
         boolean[] isLeftJoins = new boolean[joinCatAndRep.size()];
         Arrays.fill(isLeftJoins, true);
         myFavDO = CommonUtil.getPersistence()
            .get(
               QueryConstructor.get(
                  joinCatAndRep, isLeftJoins, new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), AuthUtil.getUserCredential().getLoginId(), 1)
               )
            );
         Iterator<Row> myFavIterator = myFavDO.getRows("ADSMyFavReports");

         while (myFavIterator.hasNext()) {
            Row repRow = myFavIterator.next();
            repNotToDelete.add((Long)repRow.get("FAV_REP_ID"));
         }

         myFavDO = CommonUtil.getPersistence()
            .get("ADSMyFavReports", new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), CommonUtil.getProductId(), 1));
         myFavIterator = myFavDO.getRows("ADSMyFavReports");

         while (myFavIterator.hasNext()) {
            Row repRow = myFavIterator.next();
            if (CommonUtil.getProductURL((Long)repRow.get("PRODUCT_ID")) == null) {
               repNotToDelete.add((Long)repRow.get("FAV_REP_ID"));
               catNotToDelete.add((Long)repRow.get("CATEGORY_ID"));
            }
         }

         CommonUtil.getPersistence()
            .delete(new Criteria(Column.getColumn("ADSMyFavReports", "FAV_REP_ID"), repNotToDelete.toArray(new Long[repNotToDelete.size()]), 9));
         CommonUtil.getPersistence().update(dobjRep);
         CommonUtil.getPersistence().update(dobjCat);
         CommonUtil.getPersistence()
            .delete(
               selCriLogin.and(new Criteria(Column.getColumn("ADSMyFavCategory", "IS_DEFAULT"), false, 0))
                  .and(new Criteria(Column.getColumn("ADSMyFavCategory", "CATEGORY_ID"), catNotToDelete.toArray(new Long[catNotToDelete.size()]), 9))
            );
         DBSynchronizer.syncWithSubscribers();
      }
   }

   public static void addReport(JSONObject json) throws Exception {
      Long priority = 0L;
      Long maxc = 0L;
      Long favReportId = 0L;
      Long loginId = 0L;
      new JSONObject();
      Criteria cri = new Criteria(Column.getColumn("ADSMyFavCategory", "CATEGORY_NAME"), json.get("Category"), 0);
      if (json.has("LoginId")) {
         loginId = (Long)json.get("LoginId");
      } else {
         loginId = AuthUtil.getUserCredential().getLoginId();
      }

      DataObject dataObj = CommonUtil.getPersistence()
         .get("ADSMyFavCategory", cri.and(new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), loginId, 0)));
      if (!dataObj.isEmpty()) {
         Row catRow = dataObj.getRow("ADSMyFavCategory");
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMyFavReports"));
         sq.addSelectColumn(Column.getColumn("ADSMyFavReports", "PRIORITY").maximum());
         Criteria crPriority = new Criteria(Column.getColumn("ADSMyFavReports", "CATEGORY_ID"), catRow.get("CATEGORY_ID"), 0);
         sq.setCriteria(crPriority);
         priority = getMaximumPriority(sq);
         DataObject myFavReportDO = CommonUtil.getPersistence().constructDataObject();
         Row favReport = new Row("ADSMyFavReports");
         favReport.set("CATEGORY_ID", catRow.get("CATEGORY_ID"));
         favReport.set("DISPLAY_NAME", json.get("ReportName"));
         favReport.set("PRODUCT_ID", CommonUtil.getProductId());
         favReport.set("PRIORITY", priority);
         favReport.set("REPORT_URL", json.get("ReportType"));
         myFavReportDO.addRow(favReport);
         JSONObject param = json.getJSONObject("Param");
         JSONArray excludedParams = (JSONArray)param.remove("exclude");
         Iterator keys = param.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            Row favReportParam = new Row("ADSMyFavReportParams");
            favReportParam.set("FAV_REP_ID", favReport.get("FAV_REP_ID"));
            favReportParam.set("PARAM_NAME", key);
            favReportParam.set("PARAM_VALUE", (String)param.get(key));
            String paramName = key;
            if (excludedParams != null) {
               for (int i = 0; i < excludedParams.length(); i++) {
                  if (paramName.equals(excludedParams.optString(i, null))) {
                     favReportParam.set("IS_EXCLUDED", true);
                     break;
                  }
               }
            }

            myFavReportDO.addRow(favReportParam);
         }

         CommonUtil.getPersistence().add(myFavReportDO);
         String className = "com.manageengine.ads.fw.reports.favourites.MyFavReportsImpl";
         String tableName = "ADSProductParams";
         Criteria crMyFav = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         crMyFav = crMyFav.and(new Criteria(Column.getColumn(tableName, "PARAM_NAME"), "MY_FAV_REPORT_IMPL_CLASS", 0));
         DataObject dobjMyFavRep = CommonUtil.getPersistence().get(tableName, crMyFav);
         if (!dobjMyFavRep.isEmpty()) {
            className = (String)dobjMyFavRep.getRow(tableName).get("PARAM_VALUE");
         }

         Class<?> cc = Class.forName(className);
         MyFavReports adsrh = (MyFavReports)cc.newInstance();
         favReportId = (Long)favReport.get("FAV_REP_ID");
         adsrh.postAddReport(favReportId);
         DBSynchronizer.syncWithSubscribers();
      }
   }

   public static void addCategory(JSONObject json) throws Exception {
      Long priority = 0L;
      SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMyFavCategory"));
      sq.setCriteria(new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), json.getLong("LoginId"), 0));
      sq.addSelectColumn(Column.getColumn("ADSMyFavCategory", "PRIORITY").maximum());
      priority = getMaximumPriority(sq);
      DataObject myFavReportDO = CommonUtil.getPersistence().constructDataObject();
      Row favCategory = new Row("ADSMyFavCategory");
      favCategory.set("CATEGORY_NAME", json.get("CategoryName"));
      favCategory.set("LOGIN_ID", json.getLong("LoginId"));
      favCategory.set("PRIORITY", priority);
      myFavReportDO.addRow(favCategory);
      CommonUtil.getPersistence().add(myFavReportDO);
      DBSynchronizer.syncWithSubscribers();
   }

   public static JSONArray getAllCategoryList() {
      JSONArray allCategory = getCategoryList(null);
      JSONArray myCategory = getCategoryList();
      if (allCategory.length() != myCategory.length()) {
         try {
            Set<String> categorySet = new HashSet<>();

            for (int i = 0; i < myCategory.length(); i++) {
               categorySet.add(myCategory.optString(i, null));
            }

            for (int i = 0; i < allCategory.length(); i++) {
               if (!categorySet.contains(allCategory.optString(i, null))) {
                  JSONObject params = new JSONObject();
                  params.put("LoginId", AuthUtil.getUserCredential().getLoginId());
                  params.put("CategoryName", allCategory.optString(i, null));
                  addCategory(params);
               }
            }
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception while adding new category.", (Throwable)var5);
         }
      }

      return allCategory;
   }

   public static JSONArray getCategoryList() {
      long loginID = AuthUtil.getUserCredential().getLoginId();
      return getCategoryList(loginID);
   }

   public static JSONArray getCategoryList(Long loginID) {
      Set<String> categoriesList = new HashSet<>();

      try {
         String tableName = "ADSMyFavCategory";
         Criteria criteria = null;
         if (loginID != null) {
            criteria = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), loginID, 0);
         }

         DataObject table = CommonUtil.getPersistence().get("ADSMyFavCategory", criteria);
         Iterator<Row> itr = table.getRows("ADSMyFavCategory");

         while (itr.hasNext()) {
            Row row = itr.next();
            categoriesList.add((String)row.get("CATEGORY_NAME"));
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Problem getting CategoryList from MyFavReports.getCategoryList");
      }

      return new JSONArray(categoriesList);
   }

   public static JSONObject getAllDataSource() {
      return getDataSource(null);
   }

   public static JSONObject getDataSource() {
      Long loginID = AuthUtil.getUserCredential().getLoginId();
      return getDataSource(loginID);
   }

   public static JSONObject getDataSource(Long loginID) {
      JSONObject dataSource = new JSONObject();
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSMyFavCategory");
      tableList.add("ADSMyFavReports");
      tableList.add("ADSMyFavReportParams");
      boolean[] isLeftJoins = new boolean[tableList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         setPriority();
         ArrayList<JSONObject> tempCat = new ArrayList<>();
         ArrayList<JSONObject> tempRep = new ArrayList<>();
         Criteria criteria = null;
         if (loginID != null) {
            criteria = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), loginID, 0);
         }

         DataObject myFavDO = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, criteria));
         Iterator<Row> myFavIterator = myFavDO.getRows("ADSMyFavCategory");

         while (myFavIterator.hasNext()) {
            JSONObject category = new JSONObject();
            Row catRow = myFavIterator.next();

            for (Object categoryColumn : catRow.getColumns()) {
               category.put((String)categoryColumn, catRow.get((String)categoryColumn));
            }

            Long categoryID = null;
            boolean categoryExists = false;
            if (loginID == null && category.has("CATEGORY_NAME")) {
               String categoryName = category.optString("CATEGORY_NAME", null);

               for (int i = 0; i < tempCat.size(); i++) {
                  JSONObject categoryObj = tempCat.get(i);
                  if (categoryName.equalsIgnoreCase(categoryObj.optString("CATEGORY_NAME", null))) {
                     categoryID = (Long)categoryObj.get("CATEGORY_ID");
                     categoryExists = true;
                     break;
                  }
               }
            }

            Criteria cri = new Criteria(Column.getColumn("ADSMyFavReports", "CATEGORY_ID"), catRow.get("CATEGORY_ID"), 0);
            if (!categoryExists) {
               DataObject doFavCat = CommonUtil.getPersistence().get("ADSMyFavReports", cri);
               if (!doFavCat.isEmpty()) {
                  tempCat.add(category);
               }
            }

            Iterator<Row> myFavRepIterator = myFavDO.getRows("ADSMyFavReports", cri);

            while (myFavRepIterator.hasNext()) {
               JSONObject report = new JSONObject();
               JSONObject param = new JSONObject();
               Row repRow = myFavRepIterator.next();
               List columnValues = repRow.getColumns();
               if (repRow.get("PRODUCT_ID").equals(CommonUtil.getProductId()) || CommonUtil.getProductURL((Long)repRow.get("PRODUCT_ID")) != null) {
                  for (Object columnValue : columnValues) {
                     if (columnValue.equals("REPORT_URL")) {
                        String productURL = CommonUtil.getProductURL((Long)repRow.get("PRODUCT_ID"));
                        productURL = productURL != null ? productURL + "/" : "";
                        report.put((String)columnValue, productURL + repRow.get("REPORT_URL"));
                     } else if (columnValue.equals("CATEGORY_ID") && categoryID != null) {
                        report.put((String)columnValue, categoryID);
                     } else {
                        report.put((String)columnValue, repRow.get((String)columnValue));
                     }
                  }

                  report.put("productName", CommonUtil.getProductName(String.valueOf(repRow.get("PRODUCT_ID"))));
                  report.put("isIntegrated", String.valueOf(CommonUtil.isProductIntegrated((Long)repRow.get("PRODUCT_ID"))));
                  Criteria criParam = new Criteria(Column.getColumn("ADSMyFavReportParams", "IS_EXCLUDED"), false, 0);
                  criParam = criParam.and(new Criteria(Column.getColumn("ADSMyFavReportParams", "FAV_REP_ID"), (Long)repRow.get("FAV_REP_ID"), 0));
                  Iterator<Row> myFavRepParmIterator = myFavDO.getRows("ADSMyFavReportParams", criParam);

                  while (myFavRepParmIterator.hasNext()) {
                     Row reportParam = myFavRepParmIterator.next();
                     param.put((String)reportParam.get("PARAM_NAME"), reportParam.get("PARAM_VALUE"));
                  }

                  param.put("favRepId", repRow.get("FAV_REP_ID"));
                  report.put("param", param);
                  tempRep.add(report);
               }
            }
         }

         dataSource.putOpt("catObj", tempCat);
         dataSource.putOpt("repObj", tempRep);
      } catch (Exception var23) {
         logger.log(Level.WARNING, "Problem getting dataSource from MyFavReports.getDataSource");
      }

      return dataSource;
   }

   public static void deleteReport(String reportId) throws Exception {
      List joinCatAndRep = new ArrayList();
      joinCatAndRep.add("ADSMyFavReports");
      joinCatAndRep.add("ADSMyFavReportParams");

      try {
         Criteria criProduct = new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Criteria criReport = new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_NAME"), "reportId", 0);
         criReport = criReport.and(new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_VALUE"), reportId, 0));
         DataObject cvDao = CommonUtil.getPersistence().get(joinCatAndRep, criProduct.and(criReport));
         Long favRepId = (Long)cvDao.getFirstRow("ADSMyFavReportParams").get("FAV_REP_ID");
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSMyFavReports", "FAV_REP_ID"), favRepId, 0));
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Problem deleting Report MyFavReports.deleteReport");
      }

      DBSynchronizer.syncWithSubscribers();
   }

   public static void deleteReport(long favReportID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMyFavReports", "FAV_REP_ID"), favReportID, 0);
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Problem deleting report with favourite report ID.");
      }

      DBSynchronizer.syncWithSubscribers();
   }

   public static Boolean isBookmarked(String reportId) {
      Boolean bookMarked = false;
      List joinCatAndRep = new ArrayList();
      joinCatAndRep.add("ADSMyFavCategory");
      joinCatAndRep.add("ADSMyFavReports");
      joinCatAndRep.add("ADSMyFavReportParams");

      try {
         Criteria criProduct = new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Criteria criReport = new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_VALUE"), reportId, 0);
         Criteria criReportId = new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_NAME"), "reportId", 0);
         DataObject cvDao = CommonUtil.getPersistence()
            .get(
               joinCatAndRep,
               criProduct.and(
                  criReport.and(criReportId).and(new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), AuthUtil.getUserCredential().getLoginId(), 0))
               )
            );
         if (!cvDao.isEmpty()) {
            bookMarked = true;
         } else {
            bookMarked = false;
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Not able to Check report Status(Bookmark or not) at MyFavReports.isBookmarked");
      }

      return bookMarked;
   }

   private static Long getMaximumPriority(SelectQuery sq) {
      Long priority = 0L;
      Long maxc = 0L;
      DataSet dataSet = null;
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            maxc = (Long)dataSet.getValue(1);
         }

         if (maxc != null) {
            priority = maxc + 1L;
         } else {
            priority = 1L;
         }

         return priority;
      } catch (Exception var20) {
         logger.log(Level.WARNING, "Priority cannot be set in  MyFavReports.getMaximumPriority");
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (SQLException var19) {
            var19.printStackTrace();
         }

         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var18) {
            var18.printStackTrace();
         }
      }

      return priority;
   }

   public static void renameReport(Long reportId, String oldReportName, String newReportName) throws Exception {
      List joinCatAndRep = new ArrayList();
      joinCatAndRep.add("ADSMyFavCategory");
      joinCatAndRep.add("ADSMyFavReports");
      joinCatAndRep.add("ADSMyFavReportParams");

      try {
         Criteria criProduct = new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Criteria criReport = new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_NAME"), "reportId", 0);
         criReport = criReport.and(new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_VALUE"), reportId, 0));
         criReport = criReport.and(new Criteria(Column.getColumn("ADSMyFavReports", "DISPLAY_NAME"), oldReportName, 0));
         criReport = criReport.and(new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), AuthUtil.getUserCredential().getLoginId(), 0));
         DataObject cvDao = CommonUtil.getPersistence().get(joinCatAndRep, criProduct.and(criReport));
         Long favRepId = (Long)cvDao.getFirstRow("ADSMyFavReportParams").get("FAV_REP_ID");
         cvDao = CommonUtil.getPersistence().get("ADSMyFavReports", new Criteria(Column.getColumn("ADSMyFavReports", "FAV_REP_ID"), favRepId, 0));
         if (!cvDao.isEmpty()) {
            Row repRow = cvDao.getRow("ADSMyFavReports");
            repRow.set("DISPLAY_NAME", newReportName);
            cvDao.updateRow(repRow);
            CommonUtil.getPersistence().update(cvDao);
         }
      } catch (Exception var9) {
         logger.log(Level.WARNING, "Problem renaming Report MyFavReports.renameReport");
      }

      DBSynchronizer.syncWithSubscribers();
   }

   public static JSONObject getReportDetails(Long reportId) throws Exception {
      String tableName = "ADSMyFavReports";
      JSONObject json = new JSONObject();
      Criteria crFavRepId = new Criteria(Column.getColumn(tableName, "FAV_REP_ID"), reportId, 0);
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, crFavRepId);
      if (!dataObj.isEmpty()) {
         json.put("CATEGORY_NAME", getCategoryName((Long)dataObj.getRow(tableName).get("CATEGORY_ID")));
         json.put("DISPLAY_NAME", (String)dataObj.getRow(tableName).get("DISPLAY_NAME"));
         json.put("PRODUCT_ID", (Long)dataObj.getRow(tableName).get("PRODUCT_ID"));
      }

      return json;
   }

   public static JSONObject getCategoryDetails(Long categoryId) throws Exception {
      String tableName = "ADSMyFavCategory";
      JSONObject json = new JSONObject();
      Criteria crFavRepId = new Criteria(Column.getColumn(tableName, "CATEGORY_ID"), categoryId, 0);
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, crFavRepId);
      if (!dataObj.isEmpty()) {
         json.put("CATEGORY_NAME", (String)dataObj.getRow(tableName).get("CATEGORY_NAME"));
         json.put("LOGIN_ID", (Long)dataObj.getRow(tableName).get("LOGIN_ID"));
         json.put("CATEGORY_ID", (Long)dataObj.getRow(tableName).get("CATEGORY_ID"));
         json.put("PRIORITY", (Long)dataObj.getRow(tableName).get("PRIORITY"));
         json.put("IS_DEFAULT", (Boolean)dataObj.getRow(tableName).get("IS_DEFAULT"));
      }

      return json;
   }

   public static JSONObject getReportId(JSONObject json) throws Exception {
      String tableName = "ADSMyFavReports";
      Criteria cr = new Criteria(Column.getColumn(tableName, "DISPLAY_NAME"), json.optString("DISPLAY_NAME", null), 0);
      cr = cr.and(new Criteria(Column.getColumn(tableName, "CATEGORY_ID"), getCategoryId(json.optString("CATEGORY_NAME", null), null), 0));
      cr = cr.and(new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), json.getLong("PRODUCT_ID"), 0));
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, cr);
      if (!dataObj.isEmpty()) {
         json.put("FAV_REP_ID", (Long)dataObj.getRow(tableName).get("FAV_REP_ID"));
      }

      return json;
   }

   public static JSONObject setCategoryDetails(JSONObject json) throws Exception {
      String tableName = "ADSMyFavCategory";
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.addSelectColumn(Column.getColumn(tableName, "PRIORITY").maximum());
      Criteria selCriLogin = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), json.getLong("LOGIN_ID"), 0);
      sq.setCriteria(selCriLogin);
      long priority = getMaximumPriority(sq);
      if (priority > json.getLong("PRIORITY")) {
         json.put("PRIORITY", priority);
      }

      return json;
   }

   public static Long getCategoryId(String categoryName, Long loginId) throws Exception {
      String tableName = "ADSMyFavCategory";
      Criteria crCategoryName = new Criteria(Column.getColumn(tableName, "CATEGORY_NAME"), categoryName, 0);
      if (loginId != null) {
         crCategoryName = crCategoryName.and(new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0));
      }

      DataObject dataObj = CommonUtil.getPersistence().get(tableName, crCategoryName);
      return !dataObj.isEmpty() ? (Long)dataObj.getRow(tableName).get("CATEGORY_ID") : 0L;
   }

   public static String getCategoryName(Long categoryId) throws Exception {
      String tableName = "ADSMyFavCategory";
      Criteria crCategoryId = new Criteria(Column.getColumn(tableName, "CATEGORY_ID"), categoryId, 0);
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, crCategoryId);
      return !dataObj.isEmpty() ? (String)dataObj.getRow(tableName).get("CATEGORY_NAME") : null;
   }

   public static void deleteMyFavReports(Long productId) {
      try {
         CommonUtil.getPersistenceLite().delete(new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), productId, 0));
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Problem Deleting All Reports on Removing Product");
      }
   }

   public static void setPriority() throws Exception {
      Criteria selCriLogin = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), AuthUtil.getUserCredential().getLoginId(), 0);
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMyFavCategory"));
      Criteria criDefCat = new Criteria(Column.getColumn("ADSMyFavCategory", "IS_DEFAULT"), true, 0);
      criDefCat = criDefCat.and(selCriLogin);
      query.setCriteria(criDefCat);
      query.addSelectColumn(Column.getColumn("ADSMyFavCategory", "*"));
      query.addSortColumn(new SortColumn("ADSMyFavCategory", "CATEGORY_ID", true));
      DataObject dobjCat = CommonUtil.getPersistenceLite().get(query);
      Long defPriority = 1L;

      for (Iterator<Row> myFavIterator = dobjCat.getRows("ADSMyFavCategory"); myFavIterator.hasNext(); defPriority = defPriority + 1L) {
         Row favCat = myFavIterator.next();
         favCat.set("PRIORITY", defPriority);
         dobjCat.updateRow(favCat);
      }

      CommonUtil.getPersistenceLite().update(dobjCat);
      query = new SelectQueryImpl(Table.getTable("ADSMyFavCategory"));
      criDefCat = new Criteria(Column.getColumn("ADSMyFavCategory", "IS_DEFAULT"), false, 0);
      criDefCat = criDefCat.and(selCriLogin);
      query.setCriteria(criDefCat);
      query.addSelectColumn(Column.getColumn("ADSMyFavCategory", "*"));
      query.addSortColumn(new SortColumn("ADSMyFavCategory", "PRIORITY", true));
      dobjCat = CommonUtil.getPersistenceLite().get(query);

      for (Iterator<Row> myFavIterator = dobjCat.getRows("ADSMyFavCategory"); myFavIterator.hasNext(); defPriority = defPriority + 1L) {
         Row favCat = myFavIterator.next();
         favCat.set("PRIORITY", defPriority);
         dobjCat.updateRow(favCat);
      }

      CommonUtil.getPersistenceLite().update(dobjCat);
   }

   public static Long getFavRepId(Long reportId, Long productId, Long loginId) throws Exception {
      productId = productId == null ? CommonUtil.getProductId() : productId;
      loginId = loginId == null ? AuthUtil.getUserCredential().getLoginId() : loginId;
      List joinCatAndRep = new ArrayList();
      joinCatAndRep.add("ADSMyFavCategory");
      joinCatAndRep.add("ADSMyFavReports");
      joinCatAndRep.add("ADSMyFavReportParams");
      boolean[] isLeftJoins = new boolean[joinCatAndRep.size()];
      Arrays.fill(isLeftJoins, true);
      Criteria criParam = new Criteria(Column.getColumn("ADSMyFavCategory", "LOGIN_ID"), loginId, 0);
      criParam = criParam.and(new Criteria(Column.getColumn("ADSMyFavReports", "PRODUCT_ID"), productId, 0));
      criParam = criParam.and(new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_NAME"), "reportId", 0));
      criParam = criParam.and(new Criteria(Column.getColumn("ADSMyFavReportParams", "PARAM_VALUE"), reportId, 0));
      DataObject cvDao = CommonUtil.getPersistence().get(QueryConstructor.get(joinCatAndRep, isLeftJoins, criParam));
      return cvDao.size("ADSMyFavReportParams") > 0 ? (Long)cvDao.getFirstRow("ADSMyFavReportParams").get("FAV_REP_ID") : null;
   }

   public static JSONObject getParamDetails(Long favRepId) throws Exception {
      JSONObject jsonParams = new JSONObject();
      String tableName = "ADSMyFavReportParams";
      Criteria criParam = new Criteria(Column.getColumn(tableName, "FAV_REP_ID"), favRepId, 0);
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, criParam);
      Iterator<Row> myFavRepParmIterator = dataObj.getRows(tableName, criParam);

      while (myFavRepParmIterator.hasNext()) {
         Row reportParam = myFavRepParmIterator.next();
         jsonParams.put((String)reportParam.get("PARAM_NAME"), (String)reportParam.get("PARAM_VALUE"));
      }

      return jsonParams;
   }
}
