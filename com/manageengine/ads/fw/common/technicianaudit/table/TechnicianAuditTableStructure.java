package com.manageengine.ads.fw.common.technicianaudit.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureProviderImpl;
import com.manageengine.ads.fw.common.technicianaudit.fields.TechnicianAuditFieldHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TechnicianAuditTableStructure extends ClientTableStructureProviderImpl {
   private static final Logger LOGGER = Logger.getLogger(TechnicianAuditTableStructure.class.getName());
   private static final List<String> SEARCH_EXCLUDE_FIELDS = Arrays.asList(
      ObjectFactory.getServiceProperty("ads.technician_audit.search_exclude_fields", "username,time").split(",")
   );
   private static final List<String> TRUNCATABLE_FIELDS = Arrays.asList(
      ObjectFactory.getServiceProperty("ads.technician_audit.truncatable_fields", "").split(",")
   );
   private static final String TIME_FIELD = ObjectFactory.getServiceProperty("ads.technician_audit.time_field", "time");

   @Override
   protected SelectQuery getTableStrucutureQuery(TableUniqueIdentifier tableIdentifier) {
      Criteria criteria = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableIdentifier.getTableName(), 0);
      SelectQueryImpl tableDetailsQuery = new SelectQueryImpl(Table.getTable("ADSUITableDetails"));
      tableDetailsQuery.addSelectColumn(Column.getColumn("ADSUITableDetails", "*"));
      tableDetailsQuery.setCriteria(criteria);
      return tableDetailsQuery;
   }

   @Override
   protected JSONArray customizeColumnDefinition(TableUniqueIdentifier tableIdentifier, DataObject dataObject) throws BaseStatusCode {
      JSONArray columns = new JSONArray();

      try {
         String[] columnNames = TechnicianAuditFieldHandler.getSelectedFields(UserHandler.getUserId());

         for (int index = 0; index < columnNames.length; index++) {
            String columnName = columnNames[index].toUpperCase();
            JSONObject column = new JSONObject();
            column.put("COLUMNNAME", columnName);
            column.put("DISPLAY_NAME", columnName);
            column.put("COLUMN_DISPLAY_TYPE", "Fixed");
            column.put("COLUMN_TABLENAME", "ADSTechnicianAuditTable");
            JSONObject customExpression = new JSONObject();
            if (!SEARCH_EXCLUDE_FIELDS.contains(columnName.toLowerCase())) {
               customExpression.put("SEARCH", new JSONObject().put("IS_SEARCHABLE", true));
            }

            if (TRUNCATABLE_FIELDS.contains(columnName.toLowerCase())) {
               customExpression.put("TOOLTIP_TRUNCATE", 50);
               customExpression.put("IGNORE_TRUNCATE_FOR_TOOLTIP", true);
            }

            column.put("CUSTOMEXPRESSION", customExpression.length() > 0 ? customExpression.toString() : "");
            column.put("INDEX", index);
            column.put("CLASS", "fw-break-all");
            column.put("ISHTML", 0);
            column.put("ISINDICATOR", 0);
            column.put("ISSORTABLE", TIME_FIELD.equals(columnName.toLowerCase()) ? 1 : 0);
            column.put("IS_PSEUDO", false);
            column.put("IS_EXPORTABLE", false);
            columns.put(column);
         }

         return columns;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var9);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
