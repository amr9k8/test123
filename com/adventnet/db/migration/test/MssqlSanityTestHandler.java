package com.adventnet.db.migration.test;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.ds.query.SelectQuery;
import java.sql.Connection;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MssqlSanityTestHandler implements SanityTestHandler {
   private static final Logger LOGGER = Logger.getLogger(MssqlSanityTestHandler.class.getName());

   @Override
   public void preInvokeForSelectSQL(SelectQuery sQuery) {
   }

   @Override
   public boolean isDiffIgnorable(String tableName, JSONObject diffObj) {
      DBMigrationUtil.DBType database = DBMigrationUtil.getDestDBType();
      if (database.equals("MSSQL")) {
         try (
            Connection destConnection = DBMigrationUtil.getDestConnection();
            ResultSet destTableColumns = destConnection.getMetaData().getColumns(null, null, tableName, null);
         ) {
            String dataType = "";

            while (destTableColumns.next()) {
               if (destTableColumns.getString("COLUMN_NAME").equals(diffObj.getString("columnname"))) {
                  dataType = destTableColumns.getString("TYPE_NAME");
                  break;
               }
            }

            if (dataType.equals("datetime")) {
               long diffMilliseconds = this.getDifferenceInMilliseconds(diffObj);
               return diffMilliseconds <= 3L && diffMilliseconds >= -3L;
            }
         } catch (Exception var43) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while comparing values of column, {0} of table, {1} in sanity test comparison.",
               new Object[]{diffObj.getString("columnname"), tableName}
            );
         }
      }

      return false;
   }

   private long getDifferenceInMilliseconds(JSONObject diffObj) {
      String srcValue = String.valueOf(diffObj.get("sourcevalue")).substring(0, 23);
      String destValue = String.valueOf(diffObj.get("destvalue"));
      DateTimeFormatter dtf = new DateTimeFormatterBuilder()
         .appendPattern("yyyy-MM-dd HH:mm:ss")
         .appendFraction(ChronoField.MILLI_OF_SECOND, 0, 3, true)
         .toFormatter();
      LocalDateTime srcLocalDateTime = LocalDateTime.parse(srcValue, dtf);
      LocalDateTime destLocalDateTime = LocalDateTime.parse(destValue, dtf);
      ZoneId zoneId = ZoneId.systemDefault();
      long srcColumnMilliseconds = srcLocalDateTime.atZone(zoneId).toInstant().toEpochMilli();
      long destColumnMilliseconds = destLocalDateTime.atZone(zoneId).toInstant().toEpochMilli();
      return srcColumnMilliseconds - destColumnMilliseconds;
   }
}
