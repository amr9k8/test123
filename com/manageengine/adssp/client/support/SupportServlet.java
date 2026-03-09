package com.manageengine.adssp.client.support;

import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.support.ProductEnvDetails;
import com.manageengine.adssp.server.support.logsupload.BonitasUpload;
import com.manageengine.adssp.server.support.logsupload.LogsUploadListener;
import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class SupportServlet {
   private static final Logger LOGGER = Logger.getLogger(SupportServlet.class.getName());
   private static String forumURL = "https://pitstop.manageengine.com/portal/api/communityTopics?portalId=edbsndda8617b893341bd1b77a449d99b88366b0a94f90974bdbdd9169acfd8f13c28&from=1&limit=10&categoryId=24000259278015";
   private static String announcementURL = "https://pitstop.manageengine.com/portal/api/communityTopics?portalId=edbsndda8617b893341bd1b77a449d99b88366b0a94f90974bdbdd9169acfd8f13c28&from=1&limit=5&categoryId=24000259278015&type=ANNOUNCEMENT";
   private static volatile SupportServlet instance = null;

   public static SupportServlet getInstance() {
      if (instance == null) {
         synchronized (SupportServlet.class) {
            if (instance == null) {
               instance = new SupportServlet();
            }
         }
      }

      return instance;
   }

   private SupportServlet() {
   }

   public void getProductDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject json = new JSONObject();
         Properties props = CommonUtil.getProductDetails();
         JSONObject productDetails = JSONUtil.getJSONObject(props);
         json.put("PRODUCT_BUILD_NO", productDetails.optString("product.build_number"));
         json.put("PRODUCT_VERSION", productDetails.optString("product.version"));
         LicenseManager licenseMgr = LicenseManager.getInstance();
         boolean isFreeTool = licenseMgr.isFreeTool();
         String supportType = licenseMgr.getLicenseProperty("SupportType", "Type");
         String country = licenseMgr.getLicenseProperty("LicenseDetails", "country");
         json.put("IS_FREE_TOOL", isFreeTool);
         json.put("IS_PREMIUM_SUPPORT", !StringUtil.isEmpty(supportType) && "Premium".equals(supportType));
         json.put("COUNTRY", !StringUtil.isEmpty(country) ? country : "United States");
         CommonUtil.setResponseJSON(response, json.toString());
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public void loadFeeds(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String feedType = request.getParameter("TYPE");
      String feedURL = "";
      if (feedType.equals("FORUM")) {
         feedURL = forumURL;
      }

      if (feedType.equals("ANNOUNCEMENT")) {
         feedURL = announcementURL;
      }

      String feedLink = "https://pitstop.manageengine.com/portal/community/topic/";
      JSONObject returnFeedObj = new JSONObject();
      InputStream stream = null;

      try {
         URLConnection connection = ADSURLConnection.openADSURLConnection(feedURL);
         stream = connection.getInputStream();
         BufferedReader rd = new BufferedReader(new InputStreamReader(stream, Charset.forName("UTF-8")));
         String jsonString = readAll(rd);
         JSONObject feedData = new JSONObject(jsonString);
         JSONArray feedArray = feedData.optJSONArray("data");
         int maxFeedCount = feedType.equals("FORUM") ? 10 : feedArray.length();
         JSONArray requiredFeeds = new JSONArray();

         for (int i = 0; i < maxFeedCount; i++) {
            JSONObject obj = feedArray.getJSONObject(i);
            JSONObject reqData = new JSONObject();
            reqData.put("title", obj.opt("subject"));
            reqData.put("author", obj.optJSONObject("creator").optString("name"));
            reqData.put("link", feedLink + obj.optString("permalink", null));
            reqData.put("publishedDate", obj.opt("createdTime"));
            requiredFeeds.put(reqData);
         }

         returnFeedObj.put("FEEDS", requiredFeeds);
         CommonUtil.setResponseJSON(response, returnFeedObj.toString());
      } catch (Exception var21) {
         CommonUtil.setResponseJSON(response, returnFeedObj.toString());
         var21.printStackTrace();
      } finally {
         stream.close();
      }
   }

   public void compressLogs(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestJSONObject = new JSONObject();
      JSONObject responseJSONObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestJSONObject);
         if (this.isInvalidRequest(requestJSONObject)) {
            throw new Exception();
         }

         if (!ADSSPRoleHandler.isDefaultAdmin(requestJSONObject.getLong("ADMP_SESSION_LOGIN_ID"))) {
            responseJSONObject = new JSONObject().put("eSTATUS", "adssp.support.permission_denied");
         } else if (!LogsUploadListener.isRunning()) {
            LogsUploadListener.initiateUpload(requestJSONObject);
            LogsUploadListener.getLastUploadStatus(responseJSONObject);
         } else {
            responseJSONObject.put("eSTATUS", "adssp.support.upload_process_running_on_another_session");
         }
      } catch (Exception var6) {
         responseJSONObject.put("eSTATUS", "adssp.support.wrong_file");
         LOGGER.log(Level.SEVERE, "Exception while executing LogsUploadListener.compressLog " + var6.getMessage(), (Throwable)var6);
      }

      CommonUtil.setResponseJSON(response, responseJSONObject.toString());
   }

   public void getLastUploadStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         LogsUploadListener.getLastUploadStatus(responseObject);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in SupportServlet.getLastUploadStatus ::" + var5.getMessage(), (Throwable)var5);
         responseObject.put("eSTATUS", !StringUtil.isEmpty(var5.getMessage()) ? var5.getMessage() : "adssp.common.text.unexpected_error");
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getLoggersList(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject log = new JSONObject();
      JSONObject requestJSONObject = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestJSONObject);

      try {
         JSONArray loggersListUIValue = new JSONArray();

         for (int index = 0; index < LogsUploadUtil.loggersListOption.length(); index++) {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("CLIENT_VALUE", LogsUploadUtil.loggersListOption.getJSONObject(index).getString(String.valueOf(index)));
            jsonObject.put("SERVER_VALUE", index);
            loggersListUIValue.put(jsonObject);
         }

         log.put("LOGGERS_LIST", loggersListUIValue);
         LogsUploadListener.getPreviousUploadFailureStatus(log);
      } catch (Exception var8) {
         log.put("eSTATUS", "adssp.support.error_getting_loggerslist");
         LOGGER.log(Level.SEVERE, "Exception while executing getLoggersList " + var8.getMessage(), (Throwable)var8);
      }

      log.put("README_URL", BonitasUpload.readMeUrl);
      CommonUtil.setResponseJSON(response, log.toString());
   }

   public static void askMeLater(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         Long time = System.currentTimeMillis() + 864000000L;
         CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "PRODUCT_RATING_LATER_TIME", time.toString());
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isRated() throws Exception {
      return CommonUtil.getProductParamValue("PRODUCT_RATING") != null;
   }

   public static void getSystemParams(HttpServletRequest request, HttpServletResponse response) {
      new JSONArray();

      try {
         JSONArray paramslist = ADSSPPersUtil.getAllSystemParams();
         CommonUtil.setResponseJSON(response, paramslist.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getSystemParams : " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void updateSystemParams(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();
      List<String> allowedParams = Arrays.asList(ADSSPPersUtil.ALLOWED_PARAMS);

      try {
         boolean updated = false;
         Enumeration<String> paramNames = request.getParameterNames();

         while (paramNames.hasMoreElements()) {
            String name = paramNames.nextElement();
            if (allowedParams.contains(name)) {
               String value = request.getParameter(name);
               if (!StringUtil.isEmpty(value)) {
                  ADSSPPersUtil.updateSyMParameter(name.trim(), value.trim());
                  updated = true;
                  break;
               }
            }
         }

         if (updated) {
            status.put("sSTATUS", "adssp.support.system_params.add_update.success");
         } else {
            status.put("eSTATUS", "adssp.common.text.no_valid_params");
         }
      } catch (Exception var11) {
         status.put("eSTATUS", "adssp.common.text.unexpected_error");
         LOGGER.log(Level.SEVERE, "Exception in updateSystemParams : " + var11.getMessage(), (Throwable)var11);
      } finally {
         CommonUtil.setResponseJSON(response, status.toString());
      }
   }

   public static void getProductEnvDetails(HttpServletRequest request, HttpServletResponse response) {
      new JSONObject();

      try {
         JSONObject envDetails = ProductEnvDetails.getProductEnvDetails();
         CommonUtil.setResponseJSON(response, envDetails.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getProductDetails :" + var4.getMessage());
      }
   }

   public static void exportEnvDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject status = new JSONObject();

      try {
         ProductEnvDetails.exportEnvDetails();
         status.put("sSTATUS", "adssp.support.env_details.export_success");
      } catch (Exception var7) {
         status.put("eSTATUS", "adssp.common.text.unexpected_error");
         LOGGER.log(Level.SEVERE, "Exception in exportEnvDetails : " + var7.getMessage(), (Throwable)var7);
      } finally {
         CommonUtil.setResponseJSON(response, status.toString());
      }
   }

   private static String readAll(Reader rd) throws IOException {
      StringBuilder sb = new StringBuilder();

      int cp;
      while ((cp = rd.read()) != -1) {
         sb.append((char)cp);
      }

      return sb.toString();
   }

   private boolean isInvalidRequest(JSONObject requestJSONObject) throws Exception {
      requestJSONObject.put("USER_CONSENT", Boolean.parseBoolean(requestJSONObject.optString("USER_CONSENT")));
      requestJSONObject.put("SELECTED_LOGGERS", new JSONArray(requestJSONObject.optString("SELECTED_LOGGERS")));
      requestJSONObject.put("END_TIME", TimeZoneUtil.getDateLong(requestJSONObject.optLong("END_TIME")));
      requestJSONObject.put(
         "START_TIME",
         TimeZoneUtil.getDateLong(
            requestJSONObject.opt("START_TIME") != null && requestJSONObject.opt("START_TIME") != "0" ? requestJSONObject.optLong("START_TIME") : 0L
         )
      );
      return !StrUtil.isValidEmailID(requestJSONObject.optString("FROM_ADDRESS"))
         || requestJSONObject.optJSONArray("SELECTED_LOGGERS").isEmpty()
         || requestJSONObject.optLong("END_TIME") <= 0L
         || requestJSONObject.optLong("START_TIME") < 0L;
   }
}
