package com.adventnet.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.adventnet.persistence.xml.DVHandlerTemplate;
import com.adventnet.persistence.xml.DynamicValueHandler;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.zoho.conf.Configuration;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MigrationSqlExecutor {
   private static final Logger LOGGER = Logger.getLogger(MigrationSqlExecutor.class.getName());
   private static RelationalAPI relAPI = RelationalAPI.getInstance();
   public static final int INSTALL = 1;
   public static final int REVERT = 2;
   public static final int PREINSTALL = 3;
   public static final int SLEEP = 4;
   private static String dvhPatternStr = "'DVH::\\S*::[^']*::DVH'";
   private static Pattern dp = Pattern.compile(dvhPatternStr);
   private static Matcher dm = null;
   private static String uvhPatternStr = "'UVG::\\S*::UVH@\\S*'";
   private static Pattern up = Pattern.compile(uvhPatternStr);
   private static Matcher um = null;
   private static final long MAXQUERYNO = 10000000L;

   public static void installDDLs(String sqlFileStr) throws Exception {
      installDDLs(sqlFileStr, 0);
   }

   public static void installDDLs(String sqlFileStr, int startpoint) throws Exception {
      if (sqlFileStr != null && new File(sqlFileStr).exists()) {
         executeInstallDDLs(getDDLsList(sqlFileStr), 1, startpoint == 0 ? 0 : startpoint - 1);
      } else {
         throw new IllegalArgumentException("DDL sqlFile [" + sqlFileStr + "] cannot be null or invalid File");
      }
   }

   public static void installDDLs(StringBuilder sb) throws Exception {
      installDDLs(sb, 0);
   }

   public static void installDDLs(StringBuilder sb, int startpoint) throws Exception {
      executeInstallDDLs(getDDLsList(sb), 1, startpoint == 0 ? 0 : startpoint - 1);
   }

   public static void revertDDLs(String sqlFileStr) throws Exception {
      revertDDLs(sqlFileStr, 0);
   }

   public static void revertDDLs(String sqlFileStr, int startpoint) throws Exception {
      if (sqlFileStr != null && new File(sqlFileStr).exists()) {
         executeRevertDDLs(getDDLsList(sqlFileStr), 2, startpoint);
      } else {
         throw new IllegalArgumentException("DDL sqlFile [" + sqlFileStr + "] cannot be null or invalid File");
      }
   }

   public static void revertDDLs(StringBuilder sb) throws Exception {
      revertDDLs(sb, 0);
   }

   public static void revertDDLs(StringBuilder sb, int startpoint) throws Exception {
      executeRevertDDLs(getDDLsList(sb), 2, startpoint);
   }

   public static void revertDMLs(String revertSQLFileName) throws Exception {
      if (revertSQLFileName != null && new File(revertSQLFileName).exists()) {
         executeForDOChanges(revertSQLFileName, 2, null);
      } else {
         throw new IllegalArgumentException("DML sqlFile [" + revertSQLFileName + "] cannot be null or invalid File");
      }
   }

   public static void installDMLs(String sqlFileStr, String revertSQLFileName) throws Exception {
      if (sqlFileStr == null || !new File(sqlFileStr).exists()) {
         throw new IllegalArgumentException("DML sqlFile cannot be null or invalid File");
      } else if (revertSQLFileName == null) {
         throw new IllegalArgumentException("revertSQLFileName should not be null");
      } else {
         File revSqlFile = new File(revertSQLFileName);
         File parentDir = revSqlFile.getParentFile();
         if (!parentDir.isDirectory()) {
            parentDir.mkdirs();
         }

         revSqlFile.createNewFile();
         LOGGER.log(Level.INFO, "An empty file created for generating the revert DML SQLs :: [{0}]", revertSQLFileName);
         executeForDOChanges(sqlFileStr, 1, revertSQLFileName);
      }
   }

   private static void executeQuery(Statement s, String query, boolean throwException) throws Exception {
      try {
         LOGGER.log(Level.INFO, "Executing the SQL :: [{0}]", query);
         if (query.equals("SELECT 1")) {
            return;
         }

         s.execute(query);
      } catch (Exception var4) {
         if (throwException) {
            LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
            throw var4;
         }

         LOGGER.log(Level.SEVERE, "PREINSTALL Exception Ignored :: [{0}]", var4.getMessage());
      }
   }

   private static void executeForDOChanges(String sqlFileStr, int operationType, String revertSQLFileName) throws Exception {
      LOGGER.log(Level.INFO, "Entered executeForDOChanges method");
      Properties patternVsValue = new Properties();
      Connection c = null;
      Statement s = null;
      BufferedReader reader = null;
      InputStream is = null;
      StringBuilder revertBuffer = new StringBuilder();

      try {
         String line = null;
         is = new FileInputStream(new File(sqlFileStr));
         reader = new BufferedReader(new InputStreamReader(is));
         DataAccess.getTransactionManager().begin();
         c = relAPI.getConnection();
         s = c.createStatement();

         try {
            while ((line = reader.readLine()) != null) {
               line = trimSQL(line);
               if (line != null) {
                  int currentOperationType = getOperationType(line);
                  line = removeOperationType(line);
                  if (operationType == 1) {
                     line = replaceDVHInSQL(patternVsValue, line);
                     line = replaceUVHInSQL(patternVsValue, line);
                  }

                  if (currentOperationType == operationType) {
                     executeQuery(s, line, true);
                  }

                  if (operationType == 1 && currentOperationType == 2) {
                     revertBuffer.append("\nREVERT   $ ");
                     revertBuffer.append(line);
                  }
               }
            }

            if (operationType == 1) {
               MigrationSqlGenerator.generateSql(revertBuffer, revertSQLFileName, true);
               LOGGER.log(Level.INFO, "revertSQLs has been successfully generated in this file :: [{0}]", revertSQLFileName);
            }

            DataAccess.getTransactionManager().commit();
         } catch (Exception var14) {
            DataAccess.getTransactionManager().rollback();
            throw var14;
         }
      } finally {
         safeClose(c, s, is);
      }
   }

   protected static void safeClose(Connection c, Statement s, InputStream is) {
      if (s != null) {
         try {
            s.close();
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
         }
      }

      if (c != null) {
         try {
            c.close();
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
         }
      }

      if (is != null) {
         try {
            is.close();
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
         }
      }
   }

   protected static String trimSQL(String line) {
      line = line.trim();
      if (line.length() != 0 && !line.startsWith("#") && !line.startsWith("--")) {
         if (line.endsWith(";")) {
            line = line.substring(0, line.length() - 1);
         }

         return line;
      } else {
         return null;
      }
   }

   protected static int getOperationType(String line) {
      if (line.startsWith("PREINSTALL")) {
         return 3;
      } else if (line.startsWith("INSTALL")) {
         return 1;
      } else if (line.startsWith("REVERT")) {
         return 2;
      } else if (line.startsWith("SLEEP")) {
         return 4;
      } else {
         throw new IllegalArgumentException("Unable to resolve the operationType for the line :: [" + line + "]");
      }
   }

   private static String removeOperationType(String line) {
      return line.substring(line.indexOf(36) + 1).trim();
   }

   private static String replaceDVHInSQL(Properties patternVsValue, String sql) throws Exception {
      String tableName = sql.substring(sql.indexOf(96) + 1);
      tableName = tableName.substring(0, tableName.indexOf(96));

      for (dm = dp.matcher(sql); dm.find(); dm = dp.matcher(sql)) {
         String dvhString = sql.substring(dm.start() + 1, dm.end() - 1);
         String dvhValue = getValueForDVHString(patternVsValue, tableName, dvhString);
         sql = dm.replaceFirst(dvhValue);
      }

      return sql;
   }

   private static String getValueForDVHString(Properties patternVsValue, String tableName, String dvhString) throws Exception {
      dvhString = dvhString.replaceAll("&quote;", "'");
      String retStr = patternVsValue.getProperty(dvhString);
      if (retStr == null) {
         String[] s = dvhString.split("::");
         String columnName = s[1];
         String attributeValue = s[2];
         Object returnValue = null;
         DVHandlerTemplate dvt = DynamicValueHandlerRepositry.getDVHandlerTemplate(tableName, columnName);
         if (dvt != null) {
            DynamicValueHandler handler = dvt.getDynamicValueHandler();
            if (handler != null) {
               returnValue = handler.getColumnValue(dvt.getTableName(), dvt.getColumnName(), dvt.getConfiguredAttributes(), attributeValue);
            }
         }

         retStr = "'" + returnValue + "'";
         patternVsValue.put(dvhString, retStr);
      }

      return retStr;
   }

   private static String replaceUVHInSQL(Properties patternVsValue, String sql) throws Exception {
      for (um = up.matcher(sql); um.find(); um = up.matcher(sql)) {
         String uvhString = sql.substring(um.start() + 1, um.end() - 1);
         String uvhValue = getValueForUVHString(patternVsValue, uvhString);
         sql = um.replaceFirst(uvhValue);
      }

      return sql;
   }

   private static String getValueForUVHString(Properties patternVsValue, String uvhString) throws Exception {
      String retStr = patternVsValue.getProperty(uvhString);
      if (retStr != null) {
         return retStr;
      } else {
         String[] s = uvhString.split("::");
         String genName = s[1];
         SequenceGenerator seqGen = SequenceGeneratorRepository.getOrCreate(genName, "BIGINT");
         retStr = String.valueOf(seqGen.nextValue());
         patternVsValue.setProperty(uvhString, retStr);
         return retStr;
      }
   }

   private static List[] getDDLsList(String sqlFileStr) throws Exception {
      LOGGER.log(Level.INFO, "Entered getDDLsList method   ");
      InputStream is = null;
      List[] sqlsForDDLs = null;

      try {
         is = new FileInputStream(new File(sqlFileStr));
         sqlsForDDLs = getDDLsList(new InputStreamReader(is));
      } finally {
         safeClose(null, null, is);
      }

      return sqlsForDDLs;
   }

   private static List[] getDDLsList(Reader reader) throws Exception {
      List[] sqlsForDDLs = new ArrayList[5];
      sqlsForDDLs[0] = new ArrayList();
      sqlsForDDLs[1] = new ArrayList();
      sqlsForDDLs[2] = new ArrayList();
      sqlsForDDLs[3] = new ArrayList();
      sqlsForDDLs[4] = new ArrayList();
      BufferedReader buffreader = new BufferedReader(reader);
      String line = null;

      while ((line = buffreader.readLine()) != null) {
         line = trimSQL(line);
         if (line != null) {
            int curOperation = getOperationType(line);
            switch (curOperation) {
               case 1:
                  sqlsForDDLs[1].add(line);
                  break;
               case 2:
                  sqlsForDDLs[2].add(line);
                  break;
               case 3:
                  sqlsForDDLs[0].add(line);
                  break;
               case 4:
                  sqlsForDDLs[3].add(line);
                  sqlsForDDLs[4].add(line);
            }
         }
      }

      return sqlsForDDLs;
   }

   private static List[] getDDLsList(StringBuilder sb) throws Exception {
      LOGGER.log(Level.INFO, "Entered getDDLsList method   ");
      return getDDLsList(new StringReader(sb.toString()));
   }

   private static void executeInstallDDLs(List[] ddlSQLs, int operation, int startpoint) throws Exception {
      if (ddlSQLs != null && (ddlSQLs[0].isEmpty() || ddlSQLs[0].size() == ddlSQLs[1].size() || startpoint <= 0)) {
         Connection c = null;
         Statement s = null;
         String sleep_time = null;
         String line = null;

         try {
            c = relAPI.getConnection();
            s = c.createStatement();
            if (!ddlSQLs[0].isEmpty() && startpoint != 9999999L) {
               for (int index = ddlSQLs[0].size() - 1; index >= (startpoint == 0 ? 0 : startpoint); index--) {
                  line = (String)ddlSQLs[0].get(index);
                  line = removeOperationType(line);
                  line = line.replace("${querynumber}", String.valueOf(index));
                  executeQuery(s, line, false);
               }
            }

            if (!ddlSQLs[1].isEmpty() && startpoint != 9999999L) {
               for (int index = startpoint; index < ddlSQLs[1].size(); index++) {
                  line = (String)ddlSQLs[1].get(index);
                  line = removeOperationType(line);
                  line = line.replace(
                     "${querynumber}",
                     String.valueOf(
                        ddlSQLs[1].size() != index + 1
                           ? index + 1
                           : (Configuration.getString("isu.successvalue.old", "true").equalsIgnoreCase("true") ? 0L : 10000000L)
                     )
                  );
                  executeQuery(s, line, true);
                  if (!ddlSQLs[3].isEmpty()) {
                     sleep_time = (String)ddlSQLs[3].get(index);
                     operation = getOperationType(sleep_time);
                     sleep_time = removeOperationType(sleep_time);
                     int sleep_millisecond = sleep_time != null ? Integer.parseInt(sleep_time) : 0;
                     Thread.sleep(sleep_millisecond);
                  }
               }
            }
         } finally {
            safeClose(c, s, null);
         }
      } else {
         throw new IllegalArgumentException(" PREINSTALL and INSTALL queries should be same size when given a startpoint ");
      }
   }

   private static void executeRevertDDLs(List[] ddlSQLs, int operation, int startpoint) throws Exception {
      if (ddlSQLs[2] == null) {
         throw new IllegalArgumentException("sqlForDDLs list cannot be null or empty");
      } else {
         Connection c = null;
         Statement s = null;
         String sleep_time = null;
         String line = null;

         try {
            c = relAPI.getConnection();
            s = c.createStatement();

            for (int index = startpoint != 10000000L && (!Configuration.getString("isu.successvalue.old", "true").equalsIgnoreCase("true") || startpoint != 0)
                  ? startpoint - 1
                  : ddlSQLs[2].size() - 1;
               index >= 0;
               index--
            ) {
               line = (String)ddlSQLs[2].get(index);
               line = removeOperationType(line);
               line = line.replace("${querynumber}", String.valueOf(index));
               executeQuery(s, line, true);
               if (!ddlSQLs[4].isEmpty()) {
                  sleep_time = (String)ddlSQLs[4].get(index);
                  operation = getOperationType(sleep_time);
                  sleep_time = removeOperationType(sleep_time);
                  int sleep_millisecond = sleep_time != null ? Integer.parseInt(sleep_time) : 0;
                  Thread.sleep(sleep_millisecond);
               }
            }
         } finally {
            safeClose(c, s, null);
         }
      }
   }
}
