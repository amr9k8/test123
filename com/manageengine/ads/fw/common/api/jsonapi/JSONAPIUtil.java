package com.manageengine.ads.fw.common.api.jsonapi;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JSONAPIUtil extends JSONAPIConstants {
   private static final Logger LOGGER = Logger.getLogger(JSONAPIUtil.class.getName());
   public static final String SINGLE_RESOURCE_URL_REGEX = "(.+/)([\\w-.]+)";
   public static final Pattern SINGLE_RESOURCE_URL_PATTERN = Pattern.compile("(.+/)([\\w-.]+)");
   public static final String ACTION_URL_REGEX = "(.+/)([\\w-.]+)(/.+)";
   public static final Pattern ACTION_URL_PATTERN = Pattern.compile("(.+/)([\\w-.]+)(/.+)");

   public static JSONObject getRequest(HttpServletRequest request) throws Exception {
      if (request.getMethod().toUpperCase().equals("GET")) {
         JSONObject req = new JSONObject();

         try {
            Enumeration<String> parameterNames = request.getParameterNames();
            if (parameterNames.hasMoreElements()) {
               while (parameterNames.hasMoreElements()) {
                  String parameterName = parameterNames.nextElement();
                  req.put(parameterName, request.getParameter(parameterName));
               }
            } else {
               req = getRequestStreamObject(request);
            }
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, ":: Exception in the getRequest ::", (Throwable)var4);
         }

         return req;
      } else {
         return getRequestStreamObject(request);
      }
   }

   public static JSONObject getRequestStreamObject(HttpServletRequest request) throws Exception {
      StringBuffer jb = new StringBuffer();

      try {
         BufferedReader reader = request.getReader();

         String line;
         while ((line = reader.readLine()) != null) {
            jb.append(line);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getRequestStreamObject ::", (Throwable)var5);
      }

      try {
         if (jb.length() > 0) {
            return new JSONObject(jb.toString());
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getRequestStreamObject ::", (Throwable)var4);
         throw new Exception("ads.statuscode.displaytext.invalidparams");
      }

      return new JSONObject();
   }

   public static JSONObject getResourceObject(String type, String id, JSONObject attributes) throws Exception {
      return getResourceObject(type, id, attributes, null);
   }

   public static JSONObject getResourceObject(String type, String id, JSONObject attributes, JSONObject relationships) throws Exception {
      JSONObject data = new JSONObject();
      data.put("type", type);
      data.put("id", id);
      data.put("attributes", attributes);
      data.put("relationships", relationships);
      return data;
   }

   public static JSONObject getResourceObject(JSONObject data) throws Exception {
      JSONObject resObj = new JSONObject();
      resObj.put("data", data);
      return resObj;
   }

   public static JSONObject getResourceObject(JSONArray data) throws Exception {
      JSONObject resObj = new JSONObject();
      resObj.put("data", data);
      return resObj;
   }

   public static JSONObject getResourceObject(JSONArray data, JSONObject meta) throws Exception {
      JSONObject resObj = new JSONObject();
      resObj.put("data", data);
      resObj.put("meta", meta);
      return resObj;
   }

   public static JSONObject getResourceIdentifierObject(String type, String id) throws Exception {
      return getResourceObject(type, id, null, null);
   }

   public static JSONObject getResourceObject(String type, String id) throws Exception {
      return getResourceObject(type, id, null, null);
   }

   public static JSONObject getErrorObject(String errMsg) throws Exception {
      JSONObject errObj = new JSONObject();
      errObj.put("detail", errMsg);
      errObj.put("source", new JSONObject().put("pointer", DATA_PATH));
      return errObj;
   }

   public static JSONObject getErrorObject(String attr, String errMsg) {
      JSONObject errObj = new JSONObject();

      try {
         errObj.put("detail", errMsg);
         errObj.put("source", new JSONObject().put("pointer", DATA_ATTRIBUTES_PATH + attr));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting error object", (Throwable)var4);
      }

      return errObj;
   }

   public static JSONObject getErrorObject(JSONArray errorArray) throws Exception {
      JSONObject resObj = new JSONObject();
      resObj.put("errors", errorArray);
      return resObj;
   }

   public static JSONObject getBaseErrorObject(String errMsg) {
      JSONObject errObj = new JSONObject();

      try {
         errObj.put("detail", errMsg);
         errObj.put("source", new JSONObject().put("pointer", DATA_PATH));
      } catch (JSONException var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting base error object", (Throwable)var3);
      }

      return errObj;
   }

   public static JSONObject getPaginationMeta(JSONObject meta, Integer page_number, Integer page_size, Integer totalCount) {
      try {
         Boolean atLastPage = page_number * page_size >= totalCount;
         meta.put("FIRST", 1);
         meta.put("NEXT", atLastPage ? null : page_number + 1);
         meta.put("PREV", page_number > 1 ? page_number - 1 : null);
         meta.put("LAST", totalCount == 0 ? 1.0 : Math.ceil(totalCount.doubleValue() / page_size.doubleValue()));
         meta.put("TOTAL", totalCount);
         meta.put("START_INDEX", (page_number - 1) * page_size + (totalCount == 0 ? 0 : 1));
         meta.put("END_INDEX", page_number * page_size > totalCount ? totalCount : page_number * page_size);
      } catch (JSONException var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting pagination meta", (Throwable)var5);
      }

      return meta;
   }

   public static JSONObject getPaginationMeta(JSONObject meta, Integer page_number, Integer page_size, Long totalCount) {
      try {
         Boolean atLastPage = page_number * page_size >= totalCount;
         meta.put("FIRST", 1);
         meta.put("NEXT", atLastPage ? null : page_number + 1);
         meta.put("PREV", page_number > 1 ? page_number - 1 : null);
         meta.put("LAST", totalCount == 0L ? 1.0 : Math.ceil(totalCount.doubleValue() / page_size.doubleValue()));
         meta.put("TOTAL", totalCount);
         meta.put("START_INDEX", (page_number - 1) * page_size + (totalCount == 0L ? 0 : 1));
         meta.put("END_INDEX", page_number * page_size > totalCount ? totalCount : page_number * page_size);
      } catch (JSONException var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting pagination meta", (Throwable)var5);
      }

      return meta;
   }

   public static void setResponseJSON(HttpServletResponse response, JSONObject resp) {
      try {
         PrintWriter out = response.getWriter();
         response.setContentType("application/vnd.api+json");
         out.println(resp.toString());
         out.close();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting response JSON", (Throwable)var3);
      }
   }

   public static String getFormattedAPIURL(HttpServletRequest request) {
      String urlPath = getURLPath(request);
      if (urlPath.matches(".+\\d+$")) {
         urlPath = urlPath.replaceFirst("\\d+$", "{id}");
      } else if (urlPath.matches(".+\\/\\d+\\/.+")) {
         urlPath = urlPath.replaceFirst("\\d+", "{id}");
      }

      if (!JSONAPIServlet.getApiMapping().has(urlPath) && urlPath.matches(".+\\/[\\w.]+")) {
         urlPath = urlPath.replaceFirst("(.+\\/)([\\w.]+)", "$1{id}");
      }

      return urlPath;
   }

   public static String getURLPath(HttpServletRequest request) {
      String urlPath = request.getRequestURI();
      String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
      return urlPath.replaceFirst(contextPath, "");
   }

   public static JSONObject parseURL(HttpServletRequest httpServletRequest) {
      JSONObject parsedData = new JSONObject();
      String resourceId = null;
      String urlPath = httpServletRequest.getPathInfo();
      String urlNameSpace = httpServletRequest.getServletPath();
      String parsedUrlPath = urlPath;
      if (urlPath.matches("(.+/)([\\w-.]+)(/.+)")) {
         Matcher actionUrlMatcher = ACTION_URL_PATTERN.matcher(urlPath);
         if (actionUrlMatcher.matches()) {
            resourceId = actionUrlMatcher.group(2);
         }

         parsedUrlPath = urlPath.replaceFirst("(.+/)([\\w-.]+)(/.+)", "$1{id}$3");
      } else if (urlPath.matches("(.+/)([\\w-.]+)")) {
         Matcher singleResourceUrlMatcher = SINGLE_RESOURCE_URL_PATTERN.matcher(urlPath);
         if (singleResourceUrlMatcher.matches()) {
            resourceId = singleResourceUrlMatcher.group(2);
         }

         parsedUrlPath = urlPath.replaceFirst("(.+/)([\\w-.]+)", "$1{id}");
      }

      return parsedData.put("RESOURCE_ID", resourceId).put("PARSED_URL", urlNameSpace + parsedUrlPath).put("PARSED_URL_PATH", parsedUrlPath);
   }
}
