package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ReportQueue;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;

public class DBObjectUtil {
   public static void addOrUpdate(String baseTableName, String keyColumnName, ArrayList guidList, Hashtable tableRowMap, Hashtable relationalMap) {
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         String[] guids = new String[guidList.size()];

         for (int i = 0; i < guidList.size(); i++) {
            guids[i] = (String)guidList.get(i);
         }

         Column col = new Column(baseTableName, keyColumnName);
         Criteria crit = new Criteria(col, guids, 8);
         ReportQueue.reportLogger.log(Level.INFO, "Checking the old Values for the table to the SIDs Count " + guidList.size());
         DataObject baseDataObj = CommonUtil.getPersistenceLite().get(baseTableName, crit);
         add(baseDataObj, baseTableName, tableRowMap);
         processTables(baseTableName, keyColumnName, guids, tableRowMap);
         processRTTables(keyColumnName, guids, relationalMap);
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var18) {
         }
      }
   }

   public static void processTables(String baseTableName, String keyColumnName, String[] guids, Hashtable h) {
      try {
         Enumeration e = h.keys();

         while (e.hasMoreElements()) {
            String tableName = (String)e.nextElement();
            if (!tableName.equalsIgnoreCase(baseTableName)) {
               Criteria crit = new Criteria(new Column(tableName, keyColumnName), guids, 8);
               DataObject dataObj = CommonUtil.getPersistenceLite().get(tableName, crit);
               add(dataObj, tableName, h);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void processRTTables(String keyColumnName, String[] guids, Hashtable h) {
      try {
         Enumeration e = h.keys();

         while (e.hasMoreElements()) {
            String tableName = (String)e.nextElement();
            Criteria crit = new Criteria(new Column(tableName, keyColumnName), guids, 8);
            CommonUtil.getPersistenceLite().delete(crit);
            DataObject obj = CommonUtil.getPersistenceLite().constructDataObject();
            ArrayList list = (ArrayList)h.get(tableName);

            for (int i = 0; i < list.size(); i++) {
               Row r = (Row)list.get(i);
               Row row = obj.getRow(tableName, r);
               if (row == null) {
                  obj.addRow(r);
               }
            }

            ReportQueue.reportLogger.log(Level.INFO, "Adding the new Values to the table " + tableName);
            CommonUtil.getPersistenceLite().add(obj);
            ReportQueue.reportLogger.log(Level.INFO, "After adding the new Values to the table" + tableName);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void add(DataObject obj, String tableName, Hashtable h) {
      try {
         ArrayList list = (ArrayList)h.get(tableName);

         for (int i = 0; i < list.size(); i++) {
            Row r = (Row)list.get(i);
            Row oldRow = obj.getRow(tableName, r);
            if (tableName.equals("ADSMUserCustomDetails")) {
               for (Object columnName : r.getColumns()) {
                  try {
                     MetaDataUtil.convert(r.get(columnName.toString()).toString(), r.getColumnType(columnName.toString()));
                  } catch (Exception var11) {
                     r.set(columnName.toString(), null);
                     ReportQueue.reportLogger.log(Level.FINE, "Error in converting value to corresponding type for Column " + columnName.toString());
                  }
               }
            }

            if (oldRow == null) {
               updateLLT(r, tableName);
               obj.addRow(r);
            } else {
               updateRowValues(oldRow, r, tableName);
               obj.updateRow(oldRow);
            }
         }

         ReportQueue.reportLogger.log(Level.INFO, "Adding the new Values to the table " + tableName);
         CommonUtil.getPersistenceLite().update(obj);
         ReportQueue.reportLogger.log(Level.INFO, "After adding the new Values to the table" + tableName);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void updateLLT(Row newRow, String tableName) {
      try {
         int[] changedColumns = newRow.getChangedColumnIndex();
         int lastLogonIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIME");
         int lastLogonTimestampIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIMESTAMP");
         int domainControllerIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("DOMAIN_CONTROLLER_NAME");
         if (changedColumns != null) {
            for (int i = 0; i < changedColumns.length; i++) {
               if (changedColumns[i] == lastLogonIndex || changedColumns[i] == lastLogonTimestampIndex) {
                  long newLLT = (Long)newRow.get(lastLogonIndex);
                  long newLLTS = (Long)newRow.get(lastLogonTimestampIndex);
                  String dcLatest = (String)newRow.get("DOMAIN_CONTROLLER_NAME");
                  if (newLLT < newLLTS) {
                     newLLT = newLLTS;
                  }

                  newRow.set(lastLogonIndex, new Long(newLLT));
                  newRow.set(lastLogonTimestampIndex, new Long(newLLT));
                  newRow.set("DOMAIN_CONTROLLER_NAME", dcLatest);
                  break;
               }
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void updateRowValues(Row oldRow, Row newRow, String tableName) {
      try {
         int[] changedColumns = newRow.getChangedColumnIndex();
         int lastLogonIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIME");
         int lastLogonTimestampIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("LAST_LOGON_TIMESTAMP");
         int domainControllerIndex = MetaDataUtil.getTableDefinitionByName(tableName).getColumnIndex("DOMAIN_CONTROLLER_NAME");

         for (int i = 0; i < changedColumns.length; i++) {
            if (changedColumns[i] == lastLogonIndex || changedColumns[i] == lastLogonTimestampIndex) {
               checkNewValues(oldRow, newRow, lastLogonIndex, lastLogonTimestampIndex);
            } else if (changedColumns[i] != domainControllerIndex) {
               Object obj = newRow.get(changedColumns[i]);
               oldRow.set(changedColumns[i], obj);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void checkNewValues(Row oldRow, Row newRow, int lastLogonIndex, int lastLogonTimestampIndex) {
      long oldVal = (Long)oldRow.get(lastLogonIndex);
      long newLLT = (Long)newRow.get(lastLogonIndex);
      long newLLTS = (Long)newRow.get(lastLogonTimestampIndex);
      String dcLatest = (String)newRow.get("DOMAIN_CONTROLLER_NAME");
      String dcOldest = (String)oldRow.get("DOMAIN_CONTROLLER_NAME");
      if (newLLT < newLLTS) {
         newLLT = newLLTS;
      }

      if (newLLT < oldVal) {
         newLLT = oldVal;
      } else {
         oldRow.set("DOMAIN_CONTROLLER_NAME", dcLatest);
      }

      oldRow.set(lastLogonIndex, new Long(newLLT));
      oldRow.set(lastLogonTimestampIndex, new Long(newLLT));
   }
}
