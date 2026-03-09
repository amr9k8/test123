package com.manageengine.ads.fw.dbsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.reports.favourites.MyFavRepHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PublisherImpl extends Publisher {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   protected static Map<String, String> tableModuleMap = DBSyncModulesContainer.getTableModuleMap();

   @Override
   public void addRow(Row row) throws Exception {
      int operation = row.getOperationIndex();
      String tableName = row.getOriginalTableName();
      String moduleName = tableModuleMap.get(tableName);
      if (this.canPublish(moduleName)) {
         if (moduleName.equalsIgnoreCase("ADSProductAPIS")) {
            this.addProductApi(row);
         } else if (operation == 3) {
            this.createRow(moduleName, operation);

            for (String uniqueColumn : DBSyncModulesContainer.getUniqueTableColumnsForModule(moduleName)) {
               JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetails(tableName, uniqueColumn);
               if (columnSyncDetails != null) {
                  JSONObject column = this.constructColumn(row, columnSyncDetails);
                  this.addColumn(column.optString("NAME", null), column.optString("VALUE"), column.optString("ORIGINAL_VALUE"));
                  if (moduleName.equalsIgnoreCase("ADSMyFavCategory") && column.optString("NAME").equals("LOGIN_ID")) {
                     this.getLoginDetails(Long.valueOf(column.optString("VALUE", null)));
                  }

                  if (moduleName.equalsIgnoreCase("ADSMyFavReports") && column.optString("NAME").equals("CATEGORY_ID")) {
                     JSONObject json = MyFavRepHandler.getCategoryDetails(Long.valueOf(column.optString("VALUE", null)));
                     this.constructCategoryDetails(Long.valueOf(column.optString("VALUE", null)), 0L);
                     this.getLoginDetails(json.getLong("LOGIN_ID"));
                  }
               }
            }

            this.addRowtoEvent();
         } else if (operation == 1) {
            List<Object> columnList = row.getColumns();
            this.createRow(moduleName, operation);

            for (Object columnName : columnList) {
               JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetails(tableName, columnName.toString());
               if (columnSyncDetails != null) {
                  JSONObject columnx = this.constructColumn(row, columnSyncDetails);
                  if (moduleName.equalsIgnoreCase("ADSMailSettings") && columnx.optString("NAME").equalsIgnoreCase("SERVER_NAME")) {
                     this.constructMailCredentialObj(columnx);
                  } else {
                     this.addColumn(columnx.optString("NAME", null), columnx.optString("VALUE"), columnx.optString("ORIGINAL_VALUE"));
                     if (moduleName.equalsIgnoreCase("ADSMyFavReportParams") && columnx.optString("NAME").equals("FAV_REP_ID")) {
                        this.constructFavReportParams(columnx);
                     }

                     if (moduleName.equalsIgnoreCase("ADSMyFavCategory") && columnx.optString("NAME").equals("LOGIN_ID")) {
                        this.getLoginDetails(Long.valueOf(columnx.optString("VALUE", null)));
                     }

                     if (moduleName.equalsIgnoreCase("ADSMyFavReports") && columnx.optString("NAME").equals("CATEGORY_ID")) {
                        JSONObject json = MyFavRepHandler.getCategoryDetails(Long.valueOf(columnx.optString("VALUE", null)));
                        this.constructCategoryDetails(Long.valueOf(columnx.optString("VALUE", null)), 0L);
                        this.getLoginDetails(json.getLong("LOGIN_ID"));
                     }
                  }
               }
            }

            if (moduleName.equalsIgnoreCase("ProductSync")) {
               String productName = CommonUtil.getProductName();
               this.addColumn("PUBLISHER_PRODUCT_NAME", productName, productName);
            }

            this.addRowtoEvent();
         }
      }
   }

   @Override
   public void addRow(Row row, List<String> columnList) throws Exception {
      int operation = row.getOperationIndex();
      String tableName = row.getOriginalTableName();
      String moduleName = tableModuleMap.get(tableName);
      if (this.canPublish(moduleName)) {
         for (String uniqueColumn : DBSyncModulesContainer.getUniqueTableColumnsForModule(moduleName)) {
            if (!columnList.contains(uniqueColumn)) {
               columnList.add(uniqueColumn);
            }
         }

         this.createRow(moduleName, operation);

         for (String columnName : columnList) {
            JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetails(tableName, columnName);
            if (columnSyncDetails != null) {
               JSONObject column = this.constructColumn(row, columnSyncDetails);
               if (moduleName.equalsIgnoreCase("ADSMailSettings") && column.optString("NAME").equalsIgnoreCase("SERVER_NAME")) {
                  this.constructMailCredentialObj(column);
               } else {
                  this.addColumn(column.optString("NAME", null), column.optString("VALUE"), column.optString("ORIGINAL_VALUE"));
                  if (moduleName.equalsIgnoreCase("ADSMyFavCategory") && column.optString("NAME").equals("LOGIN_ID")) {
                     this.getLoginDetails(Long.valueOf(column.optString("VALUE", null)));
                  }

                  if (moduleName.equalsIgnoreCase("ADSMyFavReports") && column.optString("NAME").equals("CATEGORY_ID")) {
                     JSONObject json = MyFavRepHandler.getCategoryDetails(Long.valueOf(column.optString("VALUE", null)));
                     this.constructCategoryDetails(Long.valueOf(column.optString("VALUE", null)), Long.valueOf(column.optString("ORIGINAL_VALUE", null)));
                     this.getLoginDetails(json.getLong("LOGIN_ID"));
                  }
               }
            }
         }

         this.addRowtoEvent();
      }
   }

   protected JSONObject constructColumn(Row row, JSONObject columnSyncDetails) throws Exception {
      JSONObject result = new JSONObject();
      Object value = null;
      Object originalValue = row.getOriginalValue(columnSyncDetails.optString("COLUMN_NAME", null));
      if (columnSyncDetails != null) {
         value = row.get(columnSyncDetails.optString("COLUMN_NAME", null));
         String stringValue = value == null ? null : value.toString();
         value = DBSyncModulesContainer.getColumnValue(
            row.getOriginalTableName(), columnSyncDetails.optString("COLUMN_NAME", null), stringValue, columnSyncDetails
         );
         stringValue = originalValue == null ? null : originalValue.toString();
         originalValue = DBSyncModulesContainer.getColumnValue(
            row.getOriginalTableName(), columnSyncDetails.optString("COLUMN_NAME", null), stringValue, columnSyncDetails
         );
      }

      result.put("NAME", columnSyncDetails.optString("MODULE_COLUMN_NAME", null));
      if (value != null) {
         result.put("VALUE", value.toString());
      } else {
         result.put("VALUE", "null");
      }

      if (originalValue != null) {
         result.put("ORIGINAL_VALUE", originalValue.toString());
      } else {
         result.put("ORIGINAL_VALUE", "null");
      }

      return result;
   }

   private void addProductApi(Row row) {
      try {
         Long productId = (Long)row.get("PRODUCT_ID");
         if (!CommonUtil.isParentProduct() && !productId.equals(CommonUtil.getProductId())) {
            return;
         }

         int operation = row.getOperationIndex();
         Long apiId = (Long)row.get("API_ID");
         JSONObject apiDetails = RestAPIUtil.getAPIDetails(apiId);
         boolean isAllowedonDBSync = true;
         if (apiId != null) {
            if (apiDetails.has("IS_DB_SYNC_ENABLED")) {
               isAllowedonDBSync = apiDetails.getBoolean("IS_DB_SYNC_ENABLED");
            }

            this.createRow("ADSProductAPIS", operation);
            JSONArray columns = apiDetails.names();

            for (int i = 0; i < columns.length(); i++) {
               String columnName = columns.optString(i, null);
               if (columnName.equalsIgnoreCase("PRODUCT_ID")) {
                  this.addColumn("PRODUCT_NAME", CommonUtil.getProductName(productId.toString()), "");
               } else if (!columnName.equalsIgnoreCase("API_ID")) {
                  Object colDetails = apiDetails.get(columnName);
                  this.addColumn(columnName, colDetails.toString(), "");
               }
            }

            if (isAllowedonDBSync) {
               this.addRowtoEvent();
            }
         }
      } catch (Exception var11) {
         out.log(Level.INFO, "", (Throwable)var11);
      }
   }

   public void constructFavReportParams(JSONObject jsonRow) throws Exception {
      JSONObject json = new JSONObject();
      json.put(jsonRow.optString("NAME"), jsonRow.get("VALUE"));
      json = MyFavRepHandler.getReportDetails(json.getLong("FAV_REP_ID"));
      Iterator<String> jsonIterator = json.keys();

      while (jsonIterator.hasNext()) {
         String key = jsonIterator.next();
         this.addColumn(key, json.optString(key, null), null);
      }
   }

   public void getLoginDetails(long loginId) throws Exception {
      String tableName = "AaaLogin";
      Criteria crLoginId = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
      DataObject dataObj = CommonUtil.getPersistence().get(tableName, crLoginId);
      JSONObject json = new JSONObject();
      if (!dataObj.isEmpty()) {
         json.put("USERNAME", (String)dataObj.getRow(tableName).get("NAME"));
         json.put("DOMAIN_NAME", (String)dataObj.getRow(tableName).get("DOMAINNAME"));
         if (json.optString("DOMAIN_NAME").equals(CommonUtil.getApplicationDomainName())) {
            json.put("IS_PRODUCT_USER", true);
         } else {
            json.put("IS_PRODUCT_USER", false);
         }
      }

      Iterator<String> jsonIterator = json.keys();

      while (jsonIterator.hasNext()) {
         String key = jsonIterator.next();
         this.addColumn(key, json.optString(key, null), json.optString(key, null));
      }
   }

   private void constructCategoryDetails(Long categoryId, Long oldCategoryId) throws Exception {
      new JSONObject();
      String key = "CATEGORY_NAME";
      Long id = oldCategoryId == 0L ? categoryId : oldCategoryId;
      this.addColumn(key, MyFavRepHandler.getCategoryName(categoryId), MyFavRepHandler.getCategoryName(id));
   }

   protected boolean canPublish(String moduleName) {
      boolean canPublish = true;

      try {
         JSONObject moduleDetails = FeatureUtil.getDBSyncModuleDetails(moduleName);
         if (moduleDetails.has("IS_DB_SYNC_ENABLED")) {
            canPublish = moduleDetails.getBoolean("IS_DB_SYNC_ENABLED");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return canPublish;
   }

   private void constructMailCredentialObj(JSONObject column) throws Exception {
      boolean isModernMailSetting = MailHandler.isModernMailSettingConfigured();
      if (isModernMailSetting) {
         this.addColumn("SERVER_HOST_NAME", column.optString("VALUE"), column.optString("ORIGINAL_VALUE"));
         JSONObject json = MailHandler.constructMailCredentialDetails();
         Iterator<String> jsonIterator = json.keys();

         while (jsonIterator.hasNext()) {
            String key = jsonIterator.next();
            this.addColumn(key, json.optString(key, null), json.optString("ORIGINAL_VALUE"));
         }
      } else {
         this.addColumn(column.optString("NAME", null), column.optString("VALUE"), column.optString("ORIGINAL_VALUE"));
      }
   }
}
