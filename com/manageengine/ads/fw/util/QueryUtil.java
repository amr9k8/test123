package com.manageengine.ads.fw.util;

import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.File;
import java.io.FileInputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class QueryUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static boolean executeQuery(String query) throws Exception {
      String filePath = System.getProperty("SERVER_HOME") + File.separator + "conf" + File.separator + "database_params.conf";
      FileInputStream fis = null;
      Properties dbPro = new Properties();
      Connection conn = null;
      Statement stmt = null;

      try {
         fis = new FileInputStream(new File(filePath));
         dbPro.load(fis);
         String connectionURL = dbPro.getProperty("url");
         String userName = dbPro.getProperty("username");
         String pwd = dbPro.getProperty("password");
         String driverName = dbPro.getProperty("drivername");
         if (pwd != null && !pwd.equals("")) {
            pwd = CryptoUtil.decrypt(pwd);
         }

         out.log(Level.INFO, "URL: " + connectionURL);
         out.log(Level.INFO, "userName: " + userName);
         out.log(Level.INFO, "driverName: " + driverName);
         Class.forName(driverName).newInstance();
         conn = DriverManager.getConnection(connectionURL, userName, pwd);
         stmt = conn.createStatement();
         stmt.executeUpdate(query);
      } catch (Exception var13) {
         throw var13;
      } finally {
         if (fis != null) {
            fis.close();
         }

         if (conn != null && !conn.isClosed()) {
            conn.close();
         }

         if (stmt != null) {
            stmt.close();
         }
      }

      return true;
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql) throws Exception {
      return executeQuery(name, statement, sql, true);
   }

   public static ResultSet executeQuery(String name, Statement statement, String sql, Boolean esc) throws Exception {
      ResultSet resultSet = null;

      try {
         if (esc) {
            sql = escape(sql);
         }

         long queryTime = System.currentTimeMillis();
         resultSet = statement.executeQuery(sql);
         queryTime = System.currentTimeMillis() - queryTime;
         out.log(Level.FINE, "Time taken for executing query [{0}] for [{1}] time taken is [{2}]", new Object[]{sql, name, new Long(queryTime)});
         return resultSet;
      } catch (Exception var7) {
         out.log(Level.INFO, "QueryUtil.executeQuery exception - " + sql);
         throw new Exception(var7);
      }
   }

   private static String escape(String query) {
      return query.replaceAll("\"", "&quot;");
   }

   public static String mickeyCriteriaEscape(String critString, String... escapeString) {
      try {
         if (critString != null) {
            critString = critString.replaceAll("\\\\", "\\\\\\\\");
         }

         if (escapeString != null) {
            for (String value : escapeString) {
               if (value.equalsIgnoreCase("*")) {
                  critString = critString.replaceAll("\\*", "\\\\*");
               } else if (value.equalsIgnoreCase("?")) {
                  critString = critString.replaceAll("\\?", "\\\\?");
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return critString;
   }
}
