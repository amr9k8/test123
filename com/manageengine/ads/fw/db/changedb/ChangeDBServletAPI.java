package com.manageengine.ads.fw.db.changedb;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangeDBServletAPI {
   private static Logger out = Logger.getLogger(ChangeDBServletAPI.class.getName());
   private static volatile ChangeDBServletAPI instance = null;
   static List<String> classpathList = null;
   static String productHome = null;
   static ADSResourceBundle rb = null;
   static Properties defaultDataBaseParams = new Properties();

   private ChangeDBServletAPI() {
   }

   public static ChangeDBServletAPI getInstance() {
      if (instance == null) {
         synchronized (ChangeDBServletAPI.class) {
            if (instance == null) {
               instance = new ChangeDBServletAPI();
            }
         }
      }

      return instance;
   }

   public String changeDB(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = null;
         if (request.getParameter("params") != null) {
            params = new JSONObject(request.getParameter("params"));
         }

         ChangeDBHandler.changeDataBase(params);
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, "exception");
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      CommonUtil.setResponseText(response, "Success");
      request.setAttribute("RESPONSE", "success");
      return "success";
   }

   public String checkBCP(HttpServletRequest request, HttpServletResponse response) {
      try {
         String result = ChangeDBHandler.checkBCPFiles();
         CommonUtil.setResponseText(response, result);
         request.setAttribute("RESPONSE", result);
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, "exception");
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return "success";
   }

   public String preValidate(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject output = ChangeDBHandler.preValidate();
         CommonUtil.setResponseJSON(response, output.toString());
         request.setAttribute("RESPONSE", output.toString());
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, "exception");
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return "success";
   }

   public String postValidate(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject output = ChangeDBHandler.postValidate();
         CommonUtil.setResponseJSON(response, output.toString());
         request.setAttribute("RESPONSE", output.toString());
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, "exception");
         out.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return "success";
   }

   public String getMSSQLSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String host = request.getParameter("HOST_NAME");
      JSONObject output = ChangeDBHandler.getServerInstances(host);
      JSONArray data = new JSONArray(request.getParameter("PRODUCTS"));
      JSONArray id = new JSONArray();

      for (int ii = 0; ii < data.length(); ii++) {
         JSONObject product = data.getJSONObject(ii);
         if (product.getBoolean("IS_ENABLED")) {
            id.put(product.getLong("ID"));
         }
      }

      output.put("BCP", ChangeDBHandler.checkBCP(id));
      CommonUtil.setResponseJSON(response, output.toString());
      return null;
   }

   public String getDBSettings(HttpServletRequest request, HttpServletResponse response) throws IOException {
      JSONObject dbSettings = ChangeDBHandler.getDBSettings();
      CommonUtil.setResponseText(response, dbSettings.toString());
      return null;
   }

   public String testConnection(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String host = request.getParameter("HOST");
      String serverType = request.getParameter("SERVER");
      String port = request.getParameter("PORT");
      boolean isWinAuthType = Boolean.parseBoolean(request.getParameter("AUTHENTICATION"));
      String user = request.getParameter("USERNAME");
      String pwd = request.getParameter("PASSWORD");
      String instance = request.getParameter("INSTANCE");
      String domainName = request.getParameter("DOMAIN");
      String isEmber = request.getParameter("isEmber");
      if (isEmber != null && isEmber.equalsIgnoreCase("true")) {
         rb = I18N.getInstance().getBundle();
         ChangeDBServer.setADSResourceBundle(rb);
      }

      JSONObject output = ChangeDBHandler.testConnection(host, serverType, port, isWinAuthType, user, pwd, instance, domainName);
      CommonUtil.setResponseText(response, output.toString());
      return null;
   }

   public void configurePreCheck(HttpServletRequest request, HttpServletResponse response) {
      try {
         List requestItem = null;
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         JSONObject uploadedFiles = new JSONObject();
         this.configurePreCheck(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), uploadedFiles);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public String configurePreCheck(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject uploadedFiles) throws Exception {
      JSONObject settings = new JSONObject();
      String userName = "";
      String domainName = "";
      String password = "";

      try {
         if (requestParams.optString("isEmber", null) != null && requestParams.optString("isEmber").equalsIgnoreCase("true")) {
            rb = I18N.getInstance().getBundle();
            settings.put("isEmber", requestParams.optString("isEmber", null));
         }

         settings.put("HOST", requestParams.optString("HOST", null));
         settings.put("SERVER", requestParams.optString("SERVER", null));
         settings.put("PORT", requestParams.optString("PORT"));
         settings.put("AUTHENTICATION_TYPE", requestParams.optString("AUTHENTICATION"));
         settings.put("IS_MIGRATION_ENABLED", requestParams.optString("MIGRATE"));
         settings.put("PRODUCT_DETAILS", requestParams.optString("PRODUCTS"));
         String authenticationMode = requestParams.optString("AUTHENTICATION_MODE");
         if (requestParams.has("USERNAME")) {
            userName = requestParams.optString("USERNAME", null);
            if (authenticationMode.equals("windows") && requestParams.optString("SERVER").equals("mssql")) {
               settings.put("AUTHENTICATION_TYPE", "true");
               String[] credentials = userName.split("\\\\");
               userName = credentials[1];
               domainName = credentials[0];
            }
         }

         if (requestParams.has("PASSWORD")) {
            password = requestParams.optString("PASSWORD", null);
         }

         settings.put("PASSWORD", password);
         settings.put("SERVER_INSTANCES", requestParams.optString("INSTANCE", null));
         settings.put("USERNAME", userName);
         settings.put("DOMAIN", domainName);
      } catch (Exception var11) {
      }

      JSONObject output = ChangeDBHandler.configurePreCheck(settings);
      CommonUtil.setResponseText(response, output.toString());
      return null;
   }

   public String configureDB(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String host = request.getParameter("HOST");
      String serverType = request.getParameter("SERVER");
      String port = request.getParameter("PORT");
      boolean isWinAuthType = Boolean.parseBoolean(request.getParameter("AUTHENTICATION"));
      String user = request.getParameter("USERNAME");
      String password = request.getParameter("PASSWORD");
      String instance = request.getParameter("INSTANCE");
      String domainName = request.getParameter("DOMAIN");
      boolean restartRequired = Boolean.parseBoolean(request.getParameter("RESTART_REQUIRED"));
      JSONArray products = new JSONArray(request.getParameter("PRODUCTS"));
      JSONObject output = ChangeDBHandler.configureDB(
         products, serverType, host, port, instance, isWinAuthType, domainName, user, password, false, restartRequired
      );
      CommonUtil.setResponseText(response, output.toString());
      return null;
   }
}
