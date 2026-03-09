package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.common.api.ServletAPI;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

@Deprecated
public class JSONAPIServlet extends ServletAPI {
   private static Logger logger = Logger.getLogger("ClientLogger");
   protected Pattern actionUrlPattern = Pattern.compile("[^\\d]+(\\d+)[^\\d]+");
   protected Pattern singleResourceUrlPattern = Pattern.compile("[^\\d]+(\\d+)$");
   protected Pattern textIdPattern = Pattern.compile("(.+\\/)([\\w.]+)");

   public static void constructAPIMapping() {
      try {
         apiMapping = RestAPIUtil.getServletAPIClass();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception while initialing ServletAPI map :: ", (Throwable)var1);
      }
   }

   public static JSONObject getApiMapping() {
      if (apiMapping == null) {
         constructAPIMapping();
      }

      return apiMapping;
   }

   protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
      String method = req.getMethod();
      switch (method) {
         case "GET":
         case "HEAD":
         case "POST":
         case "PUT":
         case "DELETE":
         case "OPTIONS":
         case "TRACE":
         case "PATCH":
            this.processRequest(req, resp);
      }
   }

   private static JSONObject createInstance(JSONObject mappingInfo, HttpServletRequest request) {
      try {
         String httpMethodName = request.getMethod().toUpperCase();
         String headerValue = request.getHeader("X-HTTP-Method-Override");
         if (headerValue != null) {
            httpMethodName = headerValue.toUpperCase();
         }

         if (mappingInfo.has(httpMethodName)) {
            mappingInfo = mappingInfo.getJSONObject(httpMethodName);
         }

         mappingInfo.put("isJSONAPIServlet", true);
         createInstance(mappingInfo);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while creating instance for the requested URL ", (Throwable)var4);
      }

      return mappingInfo;
   }

   private void processRequest(HttpServletRequest request, HttpServletResponse response) {
      int respCode = 200;
      String actionTargetId = null;
      String singleResourceId = null;
      JSONObject resp = null;

      try {
         request.setCharacterEncoding("UTF-8");
         String urlPath = JSONAPIUtil.getURLPath(request);
         if (urlPath.matches(".+\\d+$")) {
            if (request.getMethod().equalsIgnoreCase("DELETE")) {
               respCode = 204;
            }

            Matcher singleResourceUrlMatcher = this.singleResourceUrlPattern.matcher(urlPath);
            if (singleResourceUrlMatcher.matches()) {
               singleResourceId = singleResourceUrlMatcher.group(1);
            }

            urlPath = urlPath.replaceFirst("\\d+$", "{id}");
         } else if (urlPath.matches(".+\\/\\d+\\/.+")) {
            Matcher actionUrlMatcher = this.actionUrlPattern.matcher(urlPath);
            if (actionUrlMatcher.matches()) {
               actionTargetId = actionUrlMatcher.group(1);
            }

            urlPath = urlPath.replaceFirst("\\d+", "{id}");
         }

         if (!apiMapping.has(urlPath) && urlPath.matches(".+\\/[\\w.]+")) {
            Matcher textIdMatcher = this.textIdPattern.matcher(urlPath);
            if (textIdMatcher.matches()) {
               singleResourceId = textIdMatcher.group(2);
            }

            urlPath = urlPath.replaceFirst("(.+\\/)([\\w.]+)", "$1{id}");
         }

         JSONObject requestObj = JSONAPIUtil.getRequest(request);
         if (actionTargetId != null) {
            requestObj.put("data", JSONAPIUtil.getResourceObject(null, actionTargetId));
         }

         if (singleResourceId != null && !requestObj.has("data")) {
            requestObj.put("data", JSONAPIUtil.getResourceObject(null, singleResourceId));
         }

         logger.log(Level.INFO, " URL PATH :: {0}", new Object[]{urlPath});
         JSONObject mappingInfo = this.getMappingInfo(urlPath, apiMapping);
         if (mappingInfo != null) {
            mappingInfo = !mappingInfo.has("CLASS_INSTANCE") ? createInstance(mappingInfo, request) : mappingInfo;
            Object obj = mappingInfo.get("CLASS_INSTANCE");
            Method executionMethod = (Method)mappingInfo.get("METHOD_INSTANCE");
            logger.log(Level.FINE, "Accessing URL: {0}, Class: {1}, Method : {2}", new String[]{urlPath, obj.getClass().getName(), executionMethod.getName()});
            resp = (JSONObject)executionMethod.invoke(obj, requestObj);
         } else {
            logger.log(Level.INFO, "ServletAPI unavailable for {0} ", urlPath);
         }

         if (resp == null) {
            respCode = 204;
            resp = new JSONObject();
         }

         if (resp.has("errors") && resp.getJSONArray("errors").length() > 0) {
            respCode = 422;
         }

         response.setStatus(respCode);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception while executing ServletAPI ", (Throwable)var12);
         resp = new JSONObject();
         resp.put("eSTATUS", var12.getMessage());
         JSONArray errorsArray = new JSONArray();
         errorsArray.put(JSONAPIUtil.getBaseErrorObject(var12.getMessage()));
         resp.put("errors", errorsArray);
         response.setStatus(422);
      }

      JSONAPIUtil.setResponseJSON(response, resp);
   }

   protected JSONObject getMappingInfo(String urlPath, JSONObject apiMapping) throws JSONException {
      JSONObject mappingInfos = new JSONObject();
      if (!apiMapping.has(urlPath)) {
         return mappingInfos;
      } else if (apiMapping.get(urlPath) instanceof JSONObject) {
         return apiMapping.getJSONObject(urlPath);
      } else {
         JSONArray mappingArray = apiMapping.getJSONArray(urlPath);

         for (int i = 0; i < mappingArray.length(); i++) {
            JSONObject mappingObj = mappingArray.getJSONObject(i);
            String key = (String)mappingObj.keys().next();
            JSONObject value = mappingObj.getJSONObject(key);
            mappingInfos.put(key, value);
         }

         return mappingInfos;
      }
   }
}
