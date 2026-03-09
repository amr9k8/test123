package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.Row;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuditReportHandler {
   private static Logger logger = Logger.getLogger(AuditReportHandler.class.getName());

   public static SelectQuery metaDataQuery(long fromTime, long toTime, String tableName) {
      logger.log(Level.INFO, "FromTime : " + fromTime + ". ToTime : " + toTime);
      SelectQuery stQuery = new SelectQueryImpl(new Table("SSPMETATABLE"));
      Criteria sCrit = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), fromTime, 4);
      sCrit = sCrit.and(new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), toTime, 6));
      Criteria eCrit = new Criteria(Column.getColumn("SSPMETATABLE", "END_TIME"), fromTime, 4);
      eCrit = eCrit.and(new Criteria(Column.getColumn("SSPMETATABLE", "END_TIME"), toTime, 6));
      Criteria common = new Criteria(Column.getColumn("SSPMETATABLE", "START_TIME"), 0, 0);
      Criteria fCrit = sCrit.or(eCrit).or(common);
      fCrit = fCrit.and(new Criteria(Column.getColumn("SSPMETATABLE", "TABLE_NAME"), tableName, 0, false));
      stQuery.setCriteria(fCrit);
      stQuery.addSelectColumn(Column.getColumn("SSPMETATABLE", "*"));
      return stQuery;
   }

   public static boolean isAuditTableExist(String tableName) {
      boolean exist = true;

      try {
         new Row(tableName);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in checkTable. " + tableName + " does not exist !");
         exist = false;
      }

      return exist;
   }

   public static boolean isFilterEnabled(long compare, long filter) {
      try {
         if ((compare & filter) == compare) {
            return true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static String constructingCriteria(long filterAsBit, long[] filters, String[] actions, String criteria) {
      String query = "";

      for (int i = 0; i < filters.length; i++) {
         if (isFilterEnabled(filters[i], filterAsBit)) {
            if (query.equals("")) {
               query = criteria + "'" + actions[i] + "'";
            } else {
               query = query + " OR " + criteria + "'" + actions[i] + "'";
            }
         }
      }

      return query;
   }

   public static String constructCondition(long filterAsBit) {
      String criteria = "";
      if (isFilterEnabled(512L, filterAsBit) && isFilterEnabled(1024L, filterAsBit)) {
         criteria = "";
      } else if (isFilterEnabled(512L, filterAsBit)) {
         criteria = " AND ERROR_MESSAGE IN ('adssp.common.text.success','ads.push_notification.pn_sent_success_txt')";
      } else if (isFilterEnabled(1024L, filterAsBit)) {
         criteria = " AND ERROR_MESSAGE NOT IN ('adssp.common.text.success','ads.push_notification.pn_sent_success_txt')";
      }

      return criteria;
   }

   public static String generateReportQuery(long filterAsBit, long[] filters, String[] actions, String criteria) {
      String squery = "";

      for (int i = 0; i < filters.length; i++) {
         if (isFilterEnabled(filters[i], filterAsBit)) {
            if (filters[i] == 4194304L) {
               if (isFilterEnabled(8388608L, filterAsBit) && isFilterEnabled(16777216L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[i] + "',";
                  squery = squery + criteria + "'" + actions[++i] + "',";
               } else if (isFilterEnabled(8388608L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[i] + "',";
               } else if (isFilterEnabled(16777216L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[++i] + "',";
               }
            } else {
               squery = squery + criteria + "'" + actions[i] + "',";
            }
         }
      }

      return squery;
   }
}
