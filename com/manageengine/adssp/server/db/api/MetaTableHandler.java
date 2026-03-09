package com.manageengine.adssp.server.db.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.audit.AuditOperation;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class MetaTableHandler {
   private static final Logger LOGGER = Logger.getLogger(MetaTableHandler.class.getName());

   public static void addMetaTableRow(String tableName, String newTableName, Statement statement, String uniqueColumnName) {
      ResultSet resultSet = null;

      try {
         String columnName = AuditOperation.AUDIT_TABLES.getTimeColumn(tableName);
         String selectQuery = "SELECT MIN("
            + columnName
            + ") AS START_TIME, MAX("
            + columnName
            + ") AS END_TIME, MIN("
            + uniqueColumnName
            + ") AS START_INDEX, MAX("
            + uniqueColumnName
            + ") AS END_INDEX FROM "
            + newTableName;
         resultSet = QueryUtil.executeQuery("Get Start End Values", statement, selectQuery);
         Long startTime = 0L;
         Long endTime = 0L;
         Long startIndex = 0L;

         Long endIndex;
         for (endIndex = 0L; resultSet.next(); endIndex = resultSet.getLong("END_INDEX")) {
            startTime = resultSet.getLong("START_TIME");
            endTime = resultSet.getLong("END_TIME");
            startIndex = resultSet.getLong("START_INDEX");
         }

         String insertQuery = "INSERT INTO SSPMETATABLE values('"
            + tableName
            + "',"
            + startTime
            + ","
            + endTime
            + ","
            + startIndex
            + ","
            + endIndex
            + ",'"
            + newTableName
            + "')";
         statement.executeUpdate(insertQuery);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in addMetaTableRow " + var15.getMessage(), (Throwable)var15);
      } finally {
         DBUtil.closeQuietly(null, resultSet);
      }
   }

   public static List<String> getLookUpTableNames(JSONObject properties) {
      List<String> tableNameList = new ArrayList<>();

      try {
         String tableName = properties.getString("TABLE_NAME");
         Long fromTime = properties.getLong("FROM_TIME");
         Long toTime = properties.getLong("TO_TIME");
         JSONArray columns = properties.getJSONArray("COLUMNS");
         DataObject dObj = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, tableName));
         if (!dObj.isEmpty()) {
            Iterator Itr = dObj.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               Criteria primaryCriteria = null;

               for (int i = 0; i < columns.length(); i++) {
                  JSONObject currentColumn = columns.getJSONObject(i);
                  String columnName = currentColumn.getString("COLUMN_NAME");
                  Object columnValue = currentColumn.get("COLUMN_VALUE");
                  int comparator = currentColumn.getInt("COMPARATOR");
                  if (primaryCriteria == null) {
                     primaryCriteria = new Criteria(new Column(lookUpTableName, columnName), columnValue, comparator);
                  } else {
                     primaryCriteria = primaryCriteria.and(new Criteria(new Column(lookUpTableName, columnName), columnValue, comparator));
                  }
               }

               DataObject dataObject = DBUtil.getPersistence().get(lookUpTableName, primaryCriteria);
               if (!dataObject.isEmpty()) {
                  tableNameList.add(lookUpTableName);
               }
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getLookUpTableNames: " + var16);
      }

      return tableNameList;
   }
}
