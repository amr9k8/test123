package com.adventnet.sym.adsm.common.server.dbsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.PublisherImpl;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SSPPublisherImpl extends PublisherImpl {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private static Map<String, String> tableModuleMap = DBSyncModulesContainer.getTableModuleMap();

   public void addRow(Row row) throws Exception {
      int operation = row.getOperationIndex();
      String tableName = row.getOriginalTableName();
      if (tableName.equalsIgnoreCase("AaaLogin")) {
         if (operation == 3) {
            this.createRow("TechnicianSync", operation);
            String domainName = (String)row.get("DOMAINNAME");
            this.addColumn("IS_PRODUCT_USER", domainName.equals(CommonUtil.getApplicationDomainName()) ? "true" : "false", null);
            this.addColumn("NAME", (String)row.get("NAME"), null);
            this.addColumn("DOMAINNAME", domainName, null);
            this.addRowtoEvent();
         } else if (!CommonUtil.getApplicationDomainName().equalsIgnoreCase((String)row.get("DOMAINNAME"))) {
            super.addRow(row);
         }
      } else if (tableName.equalsIgnoreCase("ADMPUsersRoleMapping")) {
         this.handleTechnicianSync(row);
      } else if (tableName.equalsIgnoreCase("ADMPRoles")) {
         if (this.canSyncRole(row)) {
            super.addRow(row);
         }
      } else if (tableName.equalsIgnoreCase("ADSMDomainConfiguration")) {
         if (operation == 1) {
            String moduleName = tableModuleMap.get(tableName);
            List<Object> columnList = row.getColumns();
            this.createRow(moduleName, operation);

            for (Object columnName : columnList) {
               JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetails(tableName, columnName.toString());
               if (columnSyncDetails != null) {
                  JSONObject column = this.constructColumn(row, columnSyncDetails);
                  this.addColumn(column.optString("NAME", null), column.optString("VALUE", null), column.optString("ORIGINAL_VALUE", null));
               }
            }

            this.addColumn("DCList", getDCList(row.get("DOMAIN_NAME").toString()), null);
            this.addRowtoEvent();
         }
      } else {
         super.addRow(row);
      }
   }

   private boolean canSyncRole(Row row) {
      return (Long)row.get("ADMP_ROLE_ID") != 10000L;
   }

   private void handleTechnicianSync(Row row) throws Exception {
      if ((Long)row.get("ADMP_ROLE_ID") != 10000L) {
         int operation = row.getOperationIndex();
         String tableName = row.getOriginalTableName();
         String moduleName = tableModuleMap.get(tableName);
         this.createRow(moduleName, operation);
         Row aaaLoginRow = DBUtil.getFirstRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), (Long)row.get("LOGIN_ID"), 0));
         String domainName = (String)aaaLoginRow.get("DOMAINNAME");
         this.addColumn("IS_PRODUCT_USER", domainName.equals(CommonUtil.getApplicationDomainName()) ? "true" : "false", null);
         this.addColumn("NAME", (String)aaaLoginRow.get("NAME"), null);
         this.addColumn("DOMAINNAME", domainName, null);
         if (operation != 3) {
            JSONArray rolesArray = new JSONArray();
            Row roleNameRow = DBUtil.getFirstRow("ADMPRoles", new Criteria(Column.getColumn("ADMPRoles", "ADMP_ROLE_ID"), (Long)row.get("ADMP_ROLE_ID"), 0));
            rolesArray.put((String)roleNameRow.get("ADMP_ROLE_NAME"));
            Row aaaUserStatus = DBUtil.getFirstRow(
               "AaaUserStatus", new Criteria(Column.getColumn("AaaUserStatus", "USER_ID"), (Long)aaaLoginRow.get("USER_ID"), 0)
            );
            this.addColumn("TECHNICIAN_STATUS", (String)aaaUserStatus.get("STATUS"), null);
            this.addColumn("DelegationDetails", new JSONObject().toString(), "null");
            this.addColumn("RoleDetails", rolesArray.toString(), null);
         }

         this.addRowtoEvent();
      }
   }

   public void addRow(Row row, List<String> columnList) throws Exception {
      int operation = row.getOperationIndex();
      String tableName = row.getOriginalTableName();
      if (tableName.equalsIgnoreCase("ADMPUsersRoleMapping")) {
         this.handleTechnicianSync(row);
      } else if (!tableName.equalsIgnoreCase("ADSMDomainConfiguration")) {
         super.addRow(row, columnList);
      } else {
         String moduleName = tableModuleMap.get(tableName);

         for (String uniqueColumn : DBSyncModulesContainer.getUniqueTableColumnsForModule(moduleName)) {
            if (!columnList.contains(uniqueColumn)) {
               columnList.add(uniqueColumn);
            }
         }

         String[] authColumns = new String[]{"IS_AUTHENTICATION_REQUIRED", "USER_DISTINGUISHED_NAME", "PASSWORD"};
         boolean containsAuthChanges = false;

         for (String authColumn : authColumns) {
            if (columnList.contains(authColumn)) {
               containsAuthChanges = true;
               break;
            }
         }

         if (containsAuthChanges) {
            for (String authColumnx : authColumns) {
               if (!columnList.contains(authColumnx)) {
                  columnList.add(authColumnx);
               }
            }
         }

         this.createRow(moduleName, operation);

         for (String columnName : columnList) {
            JSONObject columnSyncDetails = DBSyncModulesContainer.getColumnSyncDetails(tableName, columnName);
            if (columnSyncDetails != null) {
               JSONObject column = this.constructColumn(row, columnSyncDetails);
               this.addColumn(column.optString("NAME", null), column.optString("VALUE", null), column.optString("ORIGINAL_VALUE", null));
            }
         }

         this.addColumn("DCList", getDCList(row.get("DOMAIN_NAME").toString()), null);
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

   private static String getDCList(String domainName) {
      String result = null;

      try {
         Properties domainProperties = DomainHandler.getConfiguredValuesForModify(domainName);

         for (String dc : (List)domainProperties.get("DOMAIN_CONTROLLER_LIST")) {
            if (result == null) {
               result = dc;
            } else {
               result = result + "," + dc;
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return result;
   }
}
