package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.DataSet;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.logging.Logger;

public class DBUtil {
   private static Logger logger = Logger.getLogger(DBUtil.class.getName());
   private static String[] noBackupTables = new String[]{"ADSMUserReportResult"};

   public static void closeQuietly(Connection conn, DataSet dataSet) {
      if (dataSet != null) {
         try {
            dataSet.close();
         } catch (Exception var4) {
            var4.printStackTrace();
         }
      }

      if (conn != null) {
         try {
            conn.close();
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }
   }

   public static Object convert(String value) {
      return convert(value, 2000);
   }

   public static Object convert(String value, int type) {
      if (type == 4 || type == -6) {
         return Integer.parseInt(value);
      } else if (type == -5) {
         return Long.parseLong(value);
      } else {
         return type == 16 ? Boolean.parseBoolean(value) : value;
      }
   }

   public static Object convert(String value, String type) throws Exception {
      return type.equals("BOOLEAN") && value.equals("1") ? Boolean.TRUE : MetaDataUtil.convert(value, type);
   }

   public static ArrayList<String> getExcludedTableList() {
      ArrayList<String> excludeList = new ArrayList<>();

      for (String table : noBackupTables) {
         excludeList.add(table);
      }

      return excludeList;
   }
}
