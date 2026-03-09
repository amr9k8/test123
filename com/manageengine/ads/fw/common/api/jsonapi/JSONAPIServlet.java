package com.manageengine.ads.fw.common.api.jsonapi;

import com.manageengine.ads.fw.common.api.RestAPIUtil;
import com.manageengine.ads.fw.common.api.ServletAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JSONAPIServlet extends ServletAPI {
   private static final Logger LOGGER = Logger.getLogger(JSONAPIServlet.class.getName());
   protected static Map<String, String> methodMapping = new HashMap<>();

   protected void service(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) throws ServletException, IOException {
      String method = httpServletRequest.getMethod();
      switch (method) {
         case "GET":
         case "POST":
         case "DELETE":
         case "PATCH":
            this.processRequest(httpServletRequest, httpServletResponse);
      }
   }

   @Override
   protected void processRequest(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {
      JSONAPIPayload jsonapiPayloadResponse = null;

      try {
         httpServletRequest.setCharacterEncoding("UTF-8");
         JSONObject parsedUrlData = JSONAPIUtil.parseURL(httpServletRequest);
         String parsedUrlPath = parsedUrlData.getString("PARSED_URL_PATH");
         String parsedUrl = parsedUrlData.getString("PARSED_URL");
         String resourceId = parsedUrlData.has("RESOURCE_ID") ? parsedUrlData.getString("RESOURCE_ID") : null;
         JSONObject requestObject = JSONAPIUtil.getRequest(httpServletRequest);
         if (resourceId != null && !requestObject.has("data")) {
            requestObject.put("data", JSONAPIUtil.getResourceObject(null, resourceId));
         }

         LOGGER.log(Level.INFO, " URL :: {0}", new Object[]{parsedUrl});
         LOGGER.log(Level.INFO, " URL PATH :: {0}", new Object[]{parsedUrlPath});
         JSONObject urlMappingInfo = this.getMappingInfo(parsedUrl, apiMapping);
         JSONObject urlPathMappingInfo = this.getMappingInfo(parsedUrlPath, apiMapping);
         if (urlMappingInfo != null && urlMappingInfo.length() > 0) {
            jsonapiPayloadResponse = invokeInstance(urlMappingInfo, httpServletRequest, requestObject, parsedUrl);
         } else if (urlPathMappingInfo != null && urlPathMappingInfo.length() > 0) {
            jsonapiPayloadResponse = invokeInstance(urlPathMappingInfo, httpServletRequest, requestObject, parsedUrlPath);
         } else {
            ADSResourceBundle rb = I18N.getInstance().getBundle(httpServletRequest);
            jsonapiPayloadResponse = new JSONAPIPayload.Builder().setError(rb.getString("ads.common.error.page_not_found"), "404").build();
            LOGGER.log(Level.INFO, "JSONAPI unavailable for {0} ", parsedUrl);
         }

         String statusCode = "200";
         if (jsonapiPayloadResponse == null) {
            statusCode = "204";
            jsonapiPayloadResponse = new JSONAPIPayload.Builder().build();
         }

         if (jsonapiPayloadResponse.hasErrors()) {
            if (jsonapiPayloadResponse.getErrors().size() == 1 && jsonapiPayloadResponse.getFirstErrorObject().getStatus() != null) {
               statusCode = jsonapiPayloadResponse.getFirstErrorObject().getStatus();
            } else {
               statusCode = "422";
            }
         } else if (httpServletRequest.getMethod().equalsIgnoreCase("DELETE")) {
            statusCode = "204";
         }

         httpServletResponse.setStatus(Integer.parseInt(statusCode));
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while executing JSONAPIServlet.processRequest ", (Throwable)var12);
         jsonapiPayloadResponse = new JSONAPIPayload.Builder().setError("ads.common.error.internal_error", "500").build();
         httpServletResponse.setStatus(500);
      }

      JSONAPIUtil.setResponseJSON(httpServletResponse, jsonapiPayloadResponse.getAsJsonObject());
   }

   protected static JSONObject createInstance(JSONObject mappingInfo, HttpServletRequest httpServletRequest, JSONObject requestObject) {
      try {
         String httpMethodName = httpServletRequest.getMethod().toUpperCase();
         if (mappingInfo.has(httpMethodName)) {
            mappingInfo = mappingInfo.getJSONObject(httpMethodName);
         }

         JSONAPIPayload payload = new JSONAPIPayload.Builder().setData(requestObject).build();
         String resourceIdentifer = null;
         if (requestObject.has("data") && requestObject.getJSONObject("data").has("id")) {
            resourceIdentifer = requestObject.getJSONObject("data").getString("id");
         }

         String className = mappingInfo.optString("SERVLET_CLASS_NAME", (String)null);
         Class<?> requestHandlerClass = Class.forName(className);
         Constructor<?> requestHandlerClassConstructor = requestHandlerClass.getConstructor(
            String.class, JSONObject.class, JSONAPIPayload.class, HttpServletRequest.class
         );
         Object requestHandlerInstance = requestHandlerClassConstructor.newInstance(resourceIdentifer, requestObject, payload, httpServletRequest);
         Method requestHandlerMethod;
         if (mappingInfo.has("MTCALL_VALUE")) {
            requestHandlerMethod = requestHandlerClass.getMethod(mappingInfo.getString("MTCALL_VALUE"));
         } else {
            requestHandlerMethod = requestHandlerClass.getMethod(methodMapping.get(httpServletRequest.getMethod()));
         }

         mappingInfo.put("CLASS_INSTANCE", requestHandlerInstance);
         mappingInfo.put("METHOD_INSTANCE", requestHandlerMethod);
      } catch (Exception var11) {
         LOGGER.log(Level.INFO, "Exception while creating instance for the requested URL ", (Throwable)var11);
      }

      return mappingInfo;
   }

   private static JSONAPIPayload invokeInstance(JSONObject mappingInfo, HttpServletRequest httpServletRequest, JSONObject requestObject, String apiUrl) throws Exception {
      mappingInfo = !mappingInfo.has("CLASS_INSTANCE") ? createInstance(mappingInfo, httpServletRequest, requestObject) : mappingInfo;
      Object obj = mappingInfo.get("CLASS_INSTANCE");
      Method executionMethod = (Method)mappingInfo.get("METHOD_INSTANCE");
      LOGGER.log(Level.FINE, "Accessing URL: {0}, Class: {1}, Method : {2}", new String[]{apiUrl, obj.getClass().getName(), executionMethod.getName()});
      return (JSONAPIPayload)executionMethod.invoke(obj);
   }

   public static JSONObject getApiMapping() {
      if (apiMapping == null) {
         constructAPIMapping();
      }

      return apiMapping;
   }

   public static void constructAPIMapping() {
      try {
         apiMapping = RestAPIUtil.getServletAPIClass();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while initialing ServletAPI map :: ", (Throwable)var1);
      }
   }

   private JSONObject getMappingInfo(String urlPath, JSONObject apiMapping) throws JSONException {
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

   static {
      methodMapping.put("GET", "handleGET");
      methodMapping.put("POST", "handlePOST");
      methodMapping.put("PATCH", "handlePATCH");
      methodMapping.put("DELETE", "handleDELETE");
   }
}
