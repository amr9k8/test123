package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.Arrays;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RunQueryAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile RunQueryAPI instance = null;
   public static String[] eQTasks = new String[]{"SELECT", "DESC", "SHOW"};
   public static String[] eUTasks = new String[]{"INSERT", "CREATE", "DELETE", "DROP", "UPDATE", "ALTER"};
   public static String runQueryConfig = "ENABLE_RUN_QUERY";
   public static String authConfig = "ALLOW_ALL_USERS";
   public static String enabledTasks = "SQL_TASKS";

   private RunQueryAPI() {
   }

   public static RunQueryAPI getInstance() {
      if (instance == null) {
         synchronized (RunQueryAPI.class) {
            if (instance == null) {
               instance = new RunQueryAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (request.getParameter("EXECUTE") != null) {
            String sqlQuery = request.getParameter("QUERY").trim();
            logger.log(Level.INFO, "Inside RunQuery() - SQL Query is " + sqlQuery);
            JSONObject result = new JSONObject();
            result.put("QUERY", sqlQuery);

            try {
               RunQueryHandler.validateQuery(sqlQuery, result, request);
               String sqlTask = result.optString("SQL_TASK").toUpperCase(Locale.ENGLISH);
               if (Arrays.asList(eQTasks).contains(sqlTask)) {
                  result.put("ROWS", RunQueryHandler.executeQuery(sqlQuery, request));
               } else if (Arrays.asList(eUTasks).contains(sqlTask)) {
                  result.put("ROWS_AFFECTED", RunQueryHandler.executeUpdate(sqlQuery));
               }
            } catch (Exception var6) {
               result.put("ERROR_MESSAGE", var6.getMessage());
            }

            request.setAttribute("RESULT", result);
         }

         JSONObject config = new JSONObject();
         Boolean isSuperAdmin = true;
         config.put("CONFIGENABLED", RunQueryHandler.getQueryConfig());
         if (!RunQueryHandler.getAuthConstraint()) {
            isSuperAdmin = RunQueryHandler.isSuperAdmin(request);
         }

         config.put("AUTHCONSTRAINT", isSuperAdmin);
         request.setAttribute("CONFIG", config);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return "page";
   }

   @Deprecated
   public String executeRunQuery(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String isExecuteQueryEnabled = CommonUtil.getProductParamValue("ENABLE_RUNQUERY");
      if ("true".equalsIgnoreCase(isExecuteQueryEnabled)) {
         JSONObject result = null;
         String sqlQuery = request.getParameter("QUERY").trim();
         result = RunQueryHandler.executeQueryHandler(sqlQuery, request);
         CommonUtil.setResponseJSON(response, result.toString());
      }

      return null;
   }

   public String getMachineDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject ret = new JSONObject();
      boolean isSuperAdmin = false;

      try {
         isSuperAdmin = RunQueryHandler.isSuperAdmin(request);
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray machineDetails = RunQueryHandler.getMachineDetails(rb);
         JSONArray buildDetails = RunQueryHandler.getBuildDetails(rb);
         JSONArray rows = new JSONArray();

         for (int i = 0; i < machineDetails.length(); i++) {
            rows.put(machineDetails.getJSONObject(i));
         }

         for (int j = 0; j < buildDetails.length(); j++) {
            rows.put(buildDetails.getJSONObject(j));
         }

         ret.put("rows", rows);
         ret.put("isSuperAdmin", isSuperAdmin);
      } catch (Exception var10) {
         logger.log(Level.INFO, "" + var10);
         var10.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, ret.toString());
      return null;
   }

   public String createHeapDump(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject ret = null;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      boolean isSuperAdmin = false;

      try {
         isSuperAdmin = RunQueryHandler.isSuperAdmin(request);
         if (!isSuperAdmin) {
            throw new Exception(rb.getString("ads.common.admin_privil"));
         }

         ret = RunQueryHandler.heapDumpHandler(request);
      } catch (Exception var7) {
         logger.log(Level.INFO, var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, ret.toString());
      return null;
   }

   public String createThreadDump(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject ret = null;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      boolean isSuperAdmin = false;

      try {
         isSuperAdmin = RunQueryHandler.isSuperAdmin(request);
         if (!isSuperAdmin) {
            throw new Exception(rb.getString("ads.common.admin_privil"));
         }

         ret = RunQueryHandler.threadDumpHandler(request);
      } catch (Exception var7) {
         logger.log(Level.INFO, var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, ret.toString());
      return "test";
   }

   public String getLog(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String fName = (String)request.getSession().getAttribute("logFile");
      String type = (String)request.getSession().getAttribute("logType");
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      boolean isSuperAdmin = false;

      try {
         isSuperAdmin = RunQueryHandler.isSuperAdmin(request);
         if (!isSuperAdmin) {
            throw new Exception(rb.getString("ads.common.admin_privil"));
         }

         RunQueryHandler.downloadLogFile(fName, type, response);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error " + var8);
      }

      return null;
   }

   public String getRunQueryStatus(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject js = new JSONObject();
      boolean status = RunQueryHandler.getInstance().isRunQueryEnabled(request, response);
      js.put("status", status);
      CommonUtil.setResponseJSON(response, js.toString());
      return null;
   }
}
