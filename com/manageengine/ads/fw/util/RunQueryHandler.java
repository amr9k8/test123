package com.manageengine.ads.fw.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.Thread.State;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.management.MBeanServer;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class RunQueryHandler {
   private static volatile RunQueryHandler instance = null;
   private static volatile Object hotspotMBean = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static HashMap<Long, HashMap<Long, String>> runQueryData;
   public static String superAdminParam = "PRODUCT_AUTHENTICATION_CLASS";
   public static final String RUNQUERY_TABLE = "ADSUsersVsRunQueryOperations";
   public static final String SQL_TASK_TABLE = "ADSRunQueryConf";
   public static HashMap<Long, String> enabledSqlTasks;
   private static HashMap<String, String> queryValidate = new HashMap<>();

   public static RunQueryHandler getInstance() {
      if (instance == null) {
         synchronized (RunQueryHandler.class) {
            if (instance == null) {
               instance = new RunQueryHandler();
            }
         }
      }

      return instance;
   }

   public RunQueryHandler() {
      enabledSqlTasks = fetchEnabledSqlTasks();
      runQueryData = this.fetchRunQueryData();
   }

   public static HashMap<Long, String> fetchEnabledSqlTasks() {
      HashMap<Long, String> sqlTasks = null;

      try {
         sqlTasks = new HashMap<>();
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryConf", "IS_ENABLED"), true, 0);
         DataObject dobj = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryConf", c);
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("ADSRunQueryConf");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long uniqueId = Long.parseLong(String.valueOf(r.get("UNIQUE_ID")));
               String sqlTask = String.valueOf(r.get("SQL_TASK"));
               sqlTasks.put(uniqueId, sqlTask);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "error in fetchEnabled Task : " + var7.getMessage());
      }

      return sqlTasks;
   }

   public static void setRunQueryData(HashMap<Long, HashMap<Long, String>> allowedTasks) {
      runQueryData = allowedTasks;
   }

   public static HashMap<Long, HashMap<Long, String>> getRunQueryData() {
      return runQueryData;
   }

   public static void validateQuery(String query, JSONObject result, HttpServletRequest request) throws Exception {
      List<String> sqlTasks = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         if (query == null) {
            throw new Exception("ads.common.runquery.query_box_empty");
         } else {
            if (request.getParameter("start") != null) {
               sqlTasks = getConfiguredRunQueryTasks(request);
            } else {
               sqlTasks = getConfiguredSQLTasks();
            }

            if (sqlTasks == null) {
               throw new Exception("ads.common.runquery.config_problem");
            } else {
               query = query.toUpperCase(Locale.ENGLISH);
               boolean isTaskAvail = false;
               String taskName = null;
               List list = new ArrayList<>(Arrays.asList(RunQueryAPI.eQTasks));
               list.addAll(Arrays.asList(RunQueryAPI.eUTasks));
               Object[] supportedTasks = list.toArray();

               for (Object taskObj : supportedTasks) {
                  String sqlTask = taskObj.toString();
                  boolean isEnabled = sqlTasks.contains(sqlTask);
                  if (isSQLTaskPresent(query, sqlTask)) {
                     if (isTaskAvail || isSQLTaskPresent(query.substring(1), sqlTask)) {
                        String[] queries = query.split(";", 2);
                        if (taskName == null || !taskName.equals("SELECT") || !sqlTask.equals("DESC") || queries[1].length() != 0) {
                           throw new Exception(rb.getString("ads.common.runquery.multiple_query"));
                        }

                        logger.log(Level.INFO, "Allowed The Combination of Select And DESC as in Order by command");
                     }

                     isTaskAvail = true;
                     if (isEnabled && Pattern.compile(queryValidate.get(sqlTask)).matcher(query.toUpperCase()).find()) {
                        taskName = sqlTask;
                     }
                  }
               }

               result.put("SQL_TASK", taskName);
               if (taskName == null) {
                  throw new Exception(rb.getString("ads.common.runquery.operation_not_permitted"));
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
         throw new Exception(var16.getMessage());
      }
   }

   private static boolean isSQLTaskPresent(String query, String sqlTask) {
      return query.contains(sqlTask);
   }

   private static List<String> getConfiguredSQLTasks() {
      List<String> sqlTasks = new ArrayList<>();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.enabledTasks, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSRunQueryParams");
            String vals = r.get("PARAM_VALUE") != null ? (String)r.get("PARAM_VALUE") : "SELECT";
            sqlTasks = Arrays.asList(vals.split("\\s*,\\s*"));
         } else {
            sqlTasks.add("SELECT");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return sqlTasks;
   }

   public static int executeUpdate(String query) throws Exception {
      int affectedRows = 0;
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.createStatement();
         affectedRows = stmt.executeUpdate(query);
      } catch (Exception var15) {
         logger.log(Level.INFO, "Problem while executing RunQuery() - executeUpdate method. SQL Query is " + query, (Throwable)var15);
         throw var15;
      } finally {
         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var14) {
               logger.log(Level.INFO, " ", (Throwable)var14);
            }
         }

         if (conn != null) {
            try {
               conn.close();
            } catch (Exception var13) {
               logger.log(Level.INFO, " ", (Throwable)var13);
            }
         }
      }

      return affectedRows;
   }

   public static JSONObject executeQuery(String query, HttpServletRequest request) throws Exception {
      Connection conn = null;
      ResultSet rs = null;
      Statement stmt = null;
      JSONObject returnedRows = new JSONObject();
      Vector dataVector = new Vector();
      Vector headerVector = new Vector();
      Vector headerTableNameVector = new Vector();
      returnedRows.putOpt("header", headerVector);
      returnedRows.putOpt("headerTableName", headerTableNameVector);
      returnedRows.putOpt("tabular", dataVector);
      int rowCount = 500;
      int rowsReturned = 0;
      int totalRows = 0;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         if (request.getParameter("start") != null) {
            int start = Integer.parseInt(request.getParameter("start"));
            int range = Integer.parseInt(request.getParameter("range"));
            totalRows = getQueryCount(query, rb);
            query = constructQuery(query, start, range);
         }

         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.createStatement();
         rs = stmt.executeQuery(query);
         ResultSetMetaData rsMetaData = rs.getMetaData();
         int columnCount = rsMetaData.getColumnCount();
         boolean[] isPasswordField = new boolean[columnCount];

         for (int i = 1; i <= columnCount; i++) {
            String header = rsMetaData.getColumnLabel(i).trim();
            headerVector.addElement(header);
            isPasswordField[i - 1] = header.equalsIgnoreCase("password");
            String headerTableName = rsMetaData.getTableName(i).trim();
            headerTableNameVector.addElement(headerTableName);
         }

         while (rs.next()) {
            if (rowsReturned > rowCount) {
               logger.log(
                  Level.INFO, "Number of rows exceeds " + rowCount + ". Please use limit to ensure that no more than " + rowCount + " rows are returned"
               );
               throw new Exception("Number of rows exceeds " + rowCount + ". Please use limit to ensure that no more than " + rowCount + " rows are returned");
            }

            Vector tempVect = new Vector();

            for (int ii = 1; ii <= columnCount; ii++) {
               if (isPasswordField[ii - 1]) {
                  tempVect.addElement("***********");
               } else {
                  String str = rs.getString(ii);
                  tempVect.addElement(str);
               }
            }

            dataVector.addElement(tempVect);
            rowsReturned++;
         }
      } catch (Exception var32) {
         logger.log(
            Level.INFO,
            "Problem while executing RunQuery() - executeUpdate method. SQL Query is " + query + " Problem: " + var32.getMessage(),
            (Throwable)var32
         );
         throw var32;
      } finally {
         if (rs != null) {
            try {
               rs.close();
            } catch (Exception var31) {
               logger.log(Level.INFO, " ", (Throwable)var31);
            }
         }

         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var30) {
               logger.log(Level.INFO, " ", (Throwable)var30);
            }
         }

         if (conn != null) {
            try {
               conn.close();
            } catch (Exception var29) {
               logger.log(Level.INFO, " ", (Throwable)var29);
            }
         }
      }

      returnedRows.put("NO_OF_ROWS", totalRows);
      return returnedRows;
   }

   public static void setQueryConfig(boolean stat) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.runQueryConfig, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         Row r = !dO.isEmpty() ? dO.getRow("ADSRunQueryParams") : new Row("ADSRunQueryParams");
         if (!dO.isEmpty()) {
            r.set("PARAM_VALUE", String.valueOf(stat));
            dO.updateRow(r);
         } else {
            r.set("PARAM_NAME", RunQueryAPI.runQueryConfig);
            r.set("PARAM_VALUE", String.valueOf(stat));
            dO.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean getQueryConfig() throws Exception {
      boolean val = true;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.runQueryConfig, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSRunQueryParams");
            val = Boolean.parseBoolean((String)r.get("PARAM_VALUE"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return val;
   }

   public static void setSQLoperations(String[] task) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.enabledTasks, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         Row r = !dO.isEmpty() ? dO.getRow("ADSRunQueryParams") : new Row("ADSRunQueryParams");
         String vals = r.get("PARAM_VALUE") != null ? (String)r.get("PARAM_VALUE") : "";
         List<String> items = Arrays.asList(vals.split("\\s*,\\s*"));

         for (String s : task) {
            if (Arrays.asList(RunQueryAPI.eUTasks).contains(s.trim().toUpperCase()) || Arrays.asList(RunQueryAPI.eQTasks).contains(s.trim().toUpperCase())) {
               vals = items.contains(s.trim().toUpperCase()) ? vals : (vals + "," + s.trim().toUpperCase()).replaceAll("^,", "");
            }
         }

         if (!dO.isEmpty()) {
            r.set("PARAM_VALUE", vals);
            dO.updateRow(r);
         } else {
            r.set("PARAM_NAME", RunQueryAPI.enabledTasks);
            r.set("PARAM_VALUE", vals);
            dO.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void delSQLoperations(String[] del) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.enabledTasks, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         Row r = dO.getRow("ADSRunQueryParams");
         String vals = r.get("PARAM_VALUE") != null ? (String)r.get("PARAM_VALUE") : "";
         List<String> items = new ArrayList<>(Arrays.asList(vals.split("\\s*,\\s*")));

         for (String s : del) {
            items.remove(s.toUpperCase());
         }

         vals = items.toString().replaceAll("[\\[\\]]|(?<=,)\\s+", "");
         r.set("PARAM_VALUE", vals);
         dO.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void setAuthConstraint(boolean stat) throws Exception {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.authConfig, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSRunQueryParams");
            r.set("PARAM_VALUE", String.valueOf(stat));
            dO.updateRow(r);
         } else {
            Row r = new Row("ADSRunQueryParams");
            r.set("PARAM_VALUE", String.valueOf(stat));
            r.set("PARAM_NAME", RunQueryAPI.authConfig);
            dO.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean getAuthConstraint() throws Exception {
      boolean status = false;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSRunQueryParams", "PARAM_NAME"), RunQueryAPI.authConfig, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSRunQueryParams", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSRunQueryParams");
            status = Boolean.parseBoolean((String)r.get("PARAM_VALUE"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return status;
   }

   private static List<String> getConfiguredRunQueryTasks(HttpServletRequest request) {
      List<String> sqlTasks = new ArrayList<>();

      try {
         new HashMap();
         HashMap<Long, String> e = getInstance().getRunQueryTask(request);
         sqlTasks = new ArrayList<>(e.values());
      } catch (Exception var3) {
         var3.printStackTrace();
         logger.log(Level.INFO, "Error Occured At getConfiguredRunQueryTasks " + var3.getMessage());
      }

      return sqlTasks;
   }

   public HashMap<Long, HashMap<Long, String>> fetchRunQueryData() {
      HashMap<Long, HashMap<Long, String>> runQueryTableData = null;

      try {
         runQueryTableData = new HashMap<>();
         DataObject dobj = CommonUtil.getPersistence(new boolean[0]).get("ADSUsersVsRunQueryOperations", (Criteria)null);
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("ADSUsersVsRunQueryOperations");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long userId = Long.parseLong(String.valueOf(r.get("USER_ID")));
               Long taskId = Long.valueOf(String.valueOf(r.get("SQL_TASK_ID")));
               if (enabledSqlTasks.containsKey(taskId)) {
                  if (runQueryTableData.containsKey(userId)) {
                     runQueryTableData.get(userId).put(taskId, enabledSqlTasks.get(taskId));
                  } else {
                     HashMap<Long, String> allowedTaskMap = new HashMap<>();
                     allowedTaskMap.put(taskId, enabledSqlTasks.get(taskId));
                     runQueryTableData.put(userId, allowedTaskMap);
                  }
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, var8.getMessage());
      }

      return runQueryTableData;
   }

   public boolean isRunQueryEnabled(HttpServletRequest request, HttpServletResponse response) {
      boolean status = false;

      try {
         Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         Long userId = Long.parseLong(String.valueOf(prop.get("USER_ID")));
         if (runQueryData.containsKey(userId)) {
            status = true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error In isRunQueryEnabled" + var7);
      }

      return status;
   }

   public HashMap<Long, String> getRunQueryTask(HttpServletRequest request) {
      HashMap<Long, String> allowedTasks = new HashMap<>();

      try {
         Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         Long userId = Long.parseLong(String.valueOf(prop.get("USER_ID")));
         if (runQueryData.containsKey(userId)) {
            allowedTasks = runQueryData.get(userId);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error Occured In GetRunQueryTask " + var6);
      }

      return allowedTasks;
   }

   public static String getSystemArch() {
      String arch = System.getenv("PROCESSOR_ARCHITECTURE");
      String serverArch = System.getenv("PROCESSOR_ARCHITEW6432");
      return (arch == null || !arch.endsWith("64")) && (serverArch == null || !serverArch.endsWith("64")) ? "32" : "64";
   }

   public static JSONObject executeQueryHandler(String query, HttpServletRequest request) throws Exception {
      JSONObject result = new JSONObject();

      try {
         result.put("QUERY", query);
         validateQuery(query, result, request);
         String sqlTask = result.optString("SQL_TASK").toUpperCase(Locale.ENGLISH);
         if (Arrays.asList(RunQueryAPI.eQTasks).contains(sqlTask)) {
            result.put("ROWS", executeQuery(query, request));
            JSONObject rows = result.getJSONObject("ROWS");
            Vector header = (Vector)rows.get("header");
            Vector tabular = (Vector)rows.get("tabular");
            Vector headername = (Vector)rows.get("headerTableName");
            Vector tab = new Vector();

            for (int i = 0; i < tabular.size(); i++) {
               new Vector();
               Vector temp = (Vector)tabular.get(i);
               tab.addElement(new JSONArray(temp));
            }

            rows.put("header", new JSONArray(header));
            rows.put("tabular", new JSONArray(tab));
            rows.put("headerTableName", new JSONArray(headername));
            result.put("ROWS", rows);
         } else if (Arrays.asList(RunQueryAPI.eUTasks).contains(sqlTask)) {
            result.put("ROWS_AFFECTED", executeUpdate(query));
         }
      } catch (Exception var11) {
         result.put("eSTATUS", var11.getMessage());
      }

      return result;
   }

   public static int getQueryCount(String query, ADSResourceBundle rb) throws Exception {
      Connection conn = null;
      ResultSet rs = null;
      Statement stmt = null;
      int orderByIndex = -1;
      String order = "order";
      String countQuery = query;
      int queryLength = query.length();
      int totalRows = 0;
      String temp = "";
      String dbName = CommonUtil.getDBServerName();

      try {
         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.createStatement();
         if ((orderByIndex = checkPattern(query, "\\s+order\\s+by\\s+\\S+")) != -1) {
            String str = "";
            String tempQuery = query;
            int k = 0;

            while (true) {
               int j = tempQuery.indexOf(order);
               if (j == -1) {
                  break;
               }

               j += order.length();
               tempQuery = tempQuery.substring(j);
               str = tempQuery.trim().split(" ")[0];
               if (str.equals("by")) {
                  String s = query.substring(orderByIndex).trim().split(" ")[0];
                  if (s.equalsIgnoreCase("ASC") || s.equalsIgnoreCase("DESC")) {
                     orderByIndex += s.length();
                  }

                  if (orderByIndex < queryLength) {
                     temp = query.substring(orderByIndex + 1);
                  }

                  countQuery = query.substring(0, j + k - order.length()) + temp;
                  break;
               }

               k = j;
            }

            if (dbName.equals("mssql") && checkPattern(query, "\\s+offset\\s+\\S+\\s+rows") != -1) {
               countQuery = query;
            }
         }

         countQuery = "select count(*) from(" + countQuery + ") myNewTable";
         rs = stmt.executeQuery(countQuery);
         totalRows = rs.next() ? Integer.parseInt(rs.getString(1)) : 0;
      } catch (Exception var33) {
         stmt.executeQuery(query);
      } finally {
         if (rs != null) {
            try {
               rs.close();
            } catch (Exception var32) {
               logger.log(Level.INFO, " ", (Throwable)var32);
            }
         }

         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var31) {
               logger.log(Level.INFO, " ", (Throwable)var31);
            }
         }

         if (conn != null) {
            try {
               conn.close();
            } catch (Exception var30) {
               logger.log(Level.INFO, " ", (Throwable)var30);
            }
         }
      }

      return totalRows;
   }

   public static String constructQuery(String query, int start, int range) {
      String limitstr = "limit";
      String offsetstr = "offset";
      String fetch = "fetch";
      String next = "next";
      String top = "top";
      int offsetValue = 0;
      int limitValue = 0;
      int queryLength = query.length();
      boolean limitflag = false;
      boolean offsetflag = false;
      String dbName = CommonUtil.getDBServerName();
      int index = -1;

      try {
         if (start < 0) {
            start = 0;
         }

         int limit = range;
         query = query.toLowerCase();
         if (dbName.equals("postgres") && (index = query.indexOf(limitstr)) != -1) {
            String str = query.substring(index + limitstr.length());
            if (checkPattern(query, "\\s+limit\\s+") != -1) {
               str = str.trim();
               str = str.split(" ")[0];
               int limitval = Integer.parseInt(str);
               if (limitval < range) {
                  limit = limitval;
               } else if (start < limitval) {
                  int temp = limitval - start;
                  limit = temp < range ? temp : range;
               }

               int j = checkPattern(query, "\\s+limit\\s+" + str);
               String offsetQuery = "";
               if (j < queryLength) {
                  offsetQuery = query.substring(j + 1);
               }

               query = query.substring(0, index) + " limit " + limit + " " + offsetQuery;
               limitflag = true;
            }
         }

         if ((index = query.indexOf(offsetstr)) != -1) {
            String str = query.substring(index + offsetstr.length());
            if (checkPattern(query, "\\s+offset\\s+") != -1) {
               str = str.trim();
               str = str.split(" ")[0];
               int offsetval = Integer.parseInt(str);
               start += offsetval;
               int j = checkPattern(query, "\\s+offset\\s+" + str);
               String limitquery = "";
               if (j < queryLength) {
                  limitquery = query.substring(j + 1);
               }

               query = query.substring(0, index) + " offset " + start + " " + limitquery;
               offsetflag = true;
            }
         }

         if (dbName.equals("mssql")) {
            if (checkPattern(query, "\\s+fetch\\s+next\\s+") != -1 || checkPattern(query, "\\s+fetch\\s+first\\s+") != -1) {
               int n = checkPattern(query, "\\s+fetch\\s+next\\s+") != -1
                  ? checkPattern(query, "\\s+fetch\\s+next\\s+")
                  : checkPattern(query, "\\s+fetch\\s+first\\s+");
               index = query.indexOf(fetch);
               String str = "";
               if (n < queryLength) {
                  str = query.substring(n);
               }

               String value = str.split(" ")[0];
               int limitvalx = Integer.parseInt(value);
               if (limitvalx < limit) {
                  limit = limitvalx;
               } else if (start < limitvalx) {
                  int temp = limitvalx - start;
                  limit = temp < limit ? temp : limit;
               }

               int j = n + value.length();
               String limitquery = "";
               if (j < queryLength && j != -1) {
                  limitquery = query.substring(j + 1);
               }

               query = query.substring(0, index) + "  fetch next " + limit + " " + limitquery;
               limitflag = true;
            }

            if ((index = query.indexOf(top)) != -1) {
               String strx = query.substring(index + top.length());
               if (checkPattern(query, "\\s+top\\s+") != -1) {
                  strx = strx.trim();
                  strx = strx.split(" ")[0];
                  int limitvalxx = Integer.parseInt(strx);
                  if (limitvalxx < limit) {
                     limit = limitvalxx;
                  } else if (start < limitvalxx) {
                     int temp = limitvalxx - start;
                     limit = temp < limit ? temp : limit;
                  }

                  int j = checkPattern(query, "\\s+top\\s+" + strx);
                  query = query.substring(0, index) + query.substring(j + 1);
               }
            }
         }

         if (!offsetflag) {
            if (dbName.equals("postgres")) {
               query = query + " offset " + start;
            } else {
               if (checkPattern(query, "\\s+order\\s+by\\s+") == -1) {
                  query = query + " ORDER BY (SELECT @@version)";
               }

               query = query + " offset " + start + " ROWS";
               query = query + " FETCH NEXT " + limit + " ROWS ONLY";
            }
         }

         if (!limitflag && dbName.equals("postgres")) {
            query = query + " limit " + limit;
         }

         if (offsetflag && dbName.equals("mssql") && checkPattern(query, "\\bfetch\\s+next\\b") == -1) {
            query = query + " FETCH NEXT " + limit + " ROWS ONLY";
         }
      } catch (Exception var23) {
         logger.log(Level.INFO, "Exception at Query limit check" + var23);
      }

      return query;
   }

   public static int checkPattern(String query, String pattern) {
      int end = -1;
      Pattern r = Pattern.compile(pattern, 2);
      Matcher m = r.matcher(query);
      if (m.find()) {
         end = m.end();
      }

      return end;
   }

   public static JSONArray getMachineDetails(ADSResourceBundle rb) {
      JSONArray rows = new JSONArray();

      try {
         Properties system = System.getProperties();
         JSONObject keys = new JSONObject();
         keys.put("user.name", rb.getString("ads.common.runquery.machine_details.user.name"));
         keys.put("user.language", rb.getString("ads.common.runquery.machine_details.user.language"));
         keys.put("os.name", rb.getString("ads.common.runquery.machine_details.os.name"));
         keys.put("os.version", rb.getString("ads.common.runquery.machine_details.os.version"));
         JSONObject ud = new JSONObject();
         ud.put("key", rb.getString("ads.common.runquery.machine_details.user.dir"));
         String userDir = String.valueOf(system.get("user.dir"));
         int index = userDir.indexOf("\\bin") != -1 ? userDir.indexOf("\\bin") : userDir.length();
         userDir = userDir.substring(0, index);
         ud.put("val", userDir);
         rows.put(ud);
         String[] key = JSONUtil.getJSONKeys(keys);

         for (int i = 0; i < key.length; i++) {
            JSONObject row = new JSONObject();
            row.put("key", keys.optString(key[i], null));
            row.put("val", system.get(key[i]));
            rows.put(row);
         }

         JSONObject pa = new JSONObject();
         pa.put("key", rb.getString("ads.common.runquery.machine_details.system_arch"));
         pa.put("val", getSystemArch());
         rows.put(pa);
         JSONObject hostName = new JSONObject();
         hostName.put("key", rb.getString("ads.common.runquery.machine_details.host_name"));
         hostName.put("val", InetAddress.getLocalHost().getHostName());
         rows.put(hostName);
      } catch (Exception var10) {
         logger.log(Level.INFO, var10.getMessage());
      }

      return rows;
   }

   public static JSONArray getBuildDetails(ADSResourceBundle rb) {
      JSONArray rows = new JSONArray();

      try {
         new Properties();
         Properties e = CommonUtil.getProductDetails();
         if (CommonUtil.getBuildNumber() != null) {
            JSONObject buildNo = new JSONObject();
            buildNo.put("key", rb.getString("ads.common.runquery.machine_details.build_number"));
            buildNo.put("val", CommonUtil.getBuildNumber());
            rows.put(buildNo);
         }

         if (e.getProperty("product.build_type") != null) {
            JSONObject bt = new JSONObject();
            bt.put("key", rb.getString("ads.common.runquery.machine_details.build_type"));
            bt.put("val", String.valueOf(e.getProperty("product.build_type")));
            rows.put(bt);
         }

         if (CommonUtil.getDBServerName() != null) {
            JSONObject db = new JSONObject();
            db.put("key", rb.getString("ads.common.runquery.machine_details.database"));
            db.put("val", CommonUtil.getDBServerName());
            rows.put(db);
         }

         if (CommonUtil.getBuildArchitecture() != null) {
            JSONObject ba = new JSONObject();
            ba.put("key", rb.getString("ads.common.runquery.machine_details.product_processor_arch"));
            ba.put("val", CommonUtil.getBuildArchitecture());
            rows.put(ba);
         }

         if (e.getProperty("product.default_locale") != null) {
            JSONObject dl = new JSONObject();
            dl.put("key", rb.getString("ads.common.runquery.machine_details.product_default_locale"));
            dl.put("val", String.valueOf(e.getProperty("product.default_locale")));
            rows.put(dl);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, var4.getMessage());
      }

      return rows;
   }

   public static JSONObject heapDumpHandler(HttpServletRequest request) throws Exception {
      JSONObject ret = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         if (hotspotMBean == null) {
            String HOTSPOT_BEAN_NAME = "com.sun.management:type=HotSpotDiagnostic";
            Class clazz = Class.forName("com.sun.management.HotSpotDiagnosticMXBean");
            MBeanServer server = ManagementFactory.getPlatformMBeanServer();
            hotspotMBean = ManagementFactory.newPlatformMXBeanProxy(server, HOTSPOT_BEAN_NAME, clazz);
         }

         String fName = "java_pid_manual_" + System.currentTimeMillis() + ".hprof";
         String fileName = System.getProperty("server.home") + File.separator + "logs" + File.separator + fName;
         boolean live = true;
         Class clazz = Class.forName("com.sun.management.HotSpotDiagnosticMXBean");
         Method m = clazz.getMethod("dumpHeap", String.class, boolean.class);
         m.invoke(hotspotMBean, fileName, live);
         ret.put("success", true);
         ret.put("message", rb.getString("ads.admin.heap_dump_successfull"));
         request.getSession().setAttribute("logFile", fName);
         request.getSession().setAttribute("logType", "binary");
      } catch (Exception var8) {
         var8.printStackTrace();
         ret.put("message", "Error : " + var8.getMessage());
      }

      return ret;
   }

   public static JSONObject threadDumpHandler(HttpServletRequest request) throws Exception {
      JSONObject ret = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String fName = "";
         StringBuilder dump = new StringBuilder();
         Long time = System.currentTimeMillis();
         SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss  yyyy:MM:dd");
         String lastmod = format.format(new Date(time));
         dump.append("$ Log is generated at " + lastmod);
         ThreadMXBean threadmxbean = ManagementFactory.getThreadMXBean();
         ThreadInfo[] threadinfos = threadmxbean.getThreadInfo(threadmxbean.getAllThreadIds(), Integer.MAX_VALUE);

         for (ThreadInfo threadinfo : threadinfos) {
            dump.append("\n\nThread Name:");
            dump.append('"');
            dump.append(threadinfo.getThreadName());
            dump.append("\" ");
            dump.append("\nThread ID:");
            dump.append('"');
            dump.append(threadinfo.getThreadId());
            dump.append("\" ");
            dump.append("\n java.lang.Thread.State: ");
            State sta = threadinfo.getThreadState();
            dump.append(sta);
            StackTraceElement[] stacktraceElements = threadinfo.getStackTrace();

            for (StackTraceElement stacktraceElement : stacktraceElements) {
               dump.append("\n       at ");
               dump.append(stacktraceElement);
            }

            String lockOwnername = threadinfo.getLockOwnerName() != null ? threadinfo.getLockOwnerName() : "-";
            String lockName = threadinfo.getLockName() != null ? threadinfo.getLockName() : "-";
            dump.append("\n Lock Owner Name:" + lockOwnername);
            dump.append("\n Lock Name:" + lockName);
            dump.append("\n\n");
         }

         fName = "Thread_Dump_" + time + ".txt";
         FileWriter write = new FileWriter(System.getProperty("server.home") + File.separator + "logs" + File.separator + fName, false);
         write.write(dump.toString());
         write.close();
         ret.put("success", true);
         ret.put("message", rb.getString("ads.admin.thread_dump_successfull"));
         request.getSession().setAttribute("logFile", fName);
         request.getSession().setAttribute("logType", "text");
      } catch (Exception var20) {
         ret.put("message", var20.getMessage().toString().replace("\n", ""));
         var20.printStackTrace();
      }

      return ret;
   }

   public static void downloadLogFile(String fName, String type, HttpServletResponse response) {
      OutputStream outStream = null;
      InputStream in = null;

      try {
         String logFile = System.getProperty("server.home") + File.separator + "logs" + File.separator + fName;
         in = new BufferedInputStream(new FileInputStream(logFile));
         byte[] buffer = new byte[4096];
         if (type.equals("text")) {
            response.setContentType("text/plain");
         } else {
            response.setContentType("application/octet-stream");
         }

         response.setHeader("Content-Disposition", "attachment; filename=" + fName);
         outStream = response.getOutputStream();

         int length;
         while ((length = in.read(buffer)) > 0) {
            outStream.write(buffer, 0, length);
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, var20.getMessage());
      } finally {
         if (outStream != null) {
            try {
               outStream.close();
            } catch (Exception var19) {
               logger.log(Level.INFO, " ", (Throwable)var19);
            }
         }

         if (in != null) {
            try {
               in.close();
            } catch (Exception var18) {
               logger.log(Level.INFO, " ", (Throwable)var18);
            }
         }
      }
   }

   public static boolean isSuperAdmin(HttpServletRequest request) {
      boolean isAdmin = false;

      try {
         String className = CommonUtil.getProductParamValue(superAdminParam);
         ADSProductAuthenticator authenticator = className == null
            ? new ADSProductAuthenticator()
            : (ADSProductAuthenticator)Class.forName(className).newInstance();
         isAdmin = authenticator.isProductSuperAdmin(request);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in Checking isSuperAdmin");
      }

      return isAdmin;
   }

   static {
      queryValidate.put("SELECT", "SELECT\\s+\\S+(\\s\\S+)*\\s+(FROM)\\s\\D+");
      queryValidate.put("INSERT", "INSERT\\s+(INTO)\\s+\\D+(VALUES)\\D+");
      queryValidate.put("UPDATE", "UPDATE\\s+[A-Z]+\\s+(SET)\\s+\\D+");
      queryValidate.put("DELETE", "DELETE\\s+(FROM)\\s+[A-Z]+($|\\s+(WHERE)\\s+[A-Z]+)");
   }
}
