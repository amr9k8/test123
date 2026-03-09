package com.adventnet.sym.adsm.common.server.util;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryUtil {
   private static Logger logger = Logger.getLogger(QueryUtil.class.getName());

   private static String escape(String query) {
      return query.replaceAll("\"", "&quot;");
   }

   public static String mySqlCritEscape(String critString) {
      if (critString == null) {
         return null;
      } else {
         if (critString.contains("\\") || critString.contains("%") || critString.contains("*") || critString.contains("[") || critString.contains("]")) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\\\\\\\\\")
               .replaceAll("%", "\\\\\\\\%")
               .replaceAll("\\*", "\\\\*")
               .replaceAll("\\[", "\\\\[")
               .replaceAll("\\]", "\\\\]")
               .replaceAll("_", "\\\\\\\\_");
         }

         return StrUtil.queryEscape(critString);
      }
   }

   public static String criteriaEscape(String critString) {
      if (critString == null) {
         return null;
      } else {
         if (critString.contains("\\")
            || critString.contains("%")
            || critString.contains("*")
            || critString.contains("[")
            || critString.contains("]")
            || critString.contains("_")) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\")
               .replaceAll("%", "\\\\%")
               .replaceAll("\\*", "\\\\*")
               .replaceAll("\\[", "\\\\[")
               .replaceAll("\\]", "\\\\]")
               .replaceAll("\\_", "\\\\_");
         }

         return StrUtil.queryEscape(critString);
      }
   }

   public static String mickeyCriteriaEscape(String critString) {
      try {
         if (critString != null) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\").replaceAll("\\*", "\\\\*").replaceAll("\\?", "\\\\?");
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return critString;
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql) throws Exception {
      return executeQuery(name, statement, sql, true);
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql, Boolean esc) throws Exception {
      ResultSet resultSet = null;

      try {
         long queryTime = System.currentTimeMillis();
         if (esc) {
            sql = escape(sql);
         }

         logger.log(Level.FINE, "Executing query [{0}] for [{1}]", new Object[]{sql, name});
         resultSet = statement.executeQuery(sql);
         queryTime = System.currentTimeMillis() - queryTime;
         logger.log(Level.FINE, "Time taken for executing query [{0}] for [{1}] time taken is [{2}]", new Object[]{sql, name, new Long(queryTime)});
         return resultSet;
      } catch (Exception var7) {
         logger.log(Level.INFO, "executeQuery exception... SQL is " + sql);
         var7.printStackTrace();
         throw new Exception(var7);
      }
   }

   public static int executeUpdate(String name, Statement stmt, String sql) throws Exception {
      int count = 0;

      try {
         long intime2 = System.currentTimeMillis();
         logger.log(Level.FINE, "Executing query [{0}] for [{1}]", new Object[]{sql, name});
         boolean result = stmt.execute(sql);
         if (!result) {
            count = stmt.getUpdateCount();
         }

         intime2 = System.currentTimeMillis() - intime2;
         logger.log(Level.INFO, "Time taken for executing query [{0}] for [{1}] time taken is [{2}]", new Object[]{sql, name, new Long(intime2)});
         return count;
      } catch (Exception var7) {
         logger.log(Level.INFO, "executeUpdate exception... SQL is " + sql);
         var7.printStackTrace();
         throw new Exception(var7);
      }
   }
}
