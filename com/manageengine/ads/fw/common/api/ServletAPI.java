package com.manageengine.ads.fw.common.api;

import com.manageengine.ads.fw.common.servlet.ServletForwardInterface;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ServletAPI extends HttpServlet {
   private static final Logger CLIENT_LOGGER = Logger.getLogger(ServletAPI.class.getName());
   protected static JSONObject apiMapping = new JSONObject();
   private static ServletForwardInterface servletForwardImplClass = null;

   public void init() {
      try {
         apiMapping = RestAPIUtil.getServletAPIClass();
         servletForwardImplClass = ObjectFactory.getInstance().getServletAdapter();
      } catch (Exception var2) {
         CLIENT_LOGGER.log(Level.SEVERE, "Exception while initialing ServletAPI map", (Throwable)var2);
      }
   }

   protected void doPut(HttpServletRequest request, HttpServletResponse response) {
      this.processRequest(request, response);
   }

   protected void doDelete(HttpServletRequest request, HttpServletResponse response) {
      this.processRequest(request, response);
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) {
      this.processRequest(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) {
      this.processRequest(request, response);
   }

   protected static JSONObject createInstance(JSONObject mappingInfo) {
      try {
         String className = mappingInfo.optString("SERVLET_CLASS_NAME", null);
         String methodName = mappingInfo.optString("MTCALL_VALUE", null);
         Class<?> caller = Class.forName(className);
         Class<?>[] argTypes = new Class[0];
         Method getInstanceMethod = caller.getMethod("getInstance", argTypes);
         Object obj = getInstanceMethod.invoke(caller);
         if (mappingInfo.optBoolean("isJSONAPIServlet")) {
            argTypes = new Class[]{JSONObject.class};
         } else {
            argTypes = new Class[]{HttpServletRequest.class, HttpServletResponse.class};
         }

         Method executionMethod = caller.getMethod(methodName, argTypes);
         mappingInfo.put("CLASS_INSTANCE", obj);
         mappingInfo.put("METHOD_INSTANCE", executionMethod);
      } catch (Exception var8) {
         CLIENT_LOGGER.log(Level.SEVERE, "Exception while creating instance for the requested URL ", (Throwable)var8);
      }

      return mappingInfo;
   }

   private void processRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         request.setCharacterEncoding("UTF-8");
         String urlPath = request.getAttribute("includedURL") != null ? (String)request.getAttribute("includedURL") : request.getRequestURI();
         String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
         urlPath = urlPath.replaceFirst(contextPath, "");
         urlPath = urlPath.replaceAll("//", "/");
         JSONObject mappingInfo = this.getMappingInfo(urlPath, request);
         String methodName = request.getMethod().toUpperCase();
         if (mappingInfo.has(methodName)) {
            mappingInfo = mappingInfo.getJSONObject(methodName);
         }

         if (mappingInfo.length() != 0) {
            mappingInfo = !mappingInfo.has("CLASS_INSTANCE") ? createInstance(mappingInfo) : mappingInfo;
            Object obj = mappingInfo.get("CLASS_INSTANCE");
            Method executionMethod = (Method)mappingInfo.get("METHOD_INSTANCE");
            CLIENT_LOGGER.log(
               Level.FINE, "Accessing URL: {0}, Class: {1}, Method : {2}", new String[]{urlPath, obj.getClass().getName(), executionMethod.getName()}
            );
            Object forward = executionMethod.invoke(obj, request, response);
            if (forward != null && servletForwardImplClass != null && !response.isCommitted()) {
               String forwardString = (String)forward;
               String forwardUrl = servletForwardImplClass.getforwardURL(urlPath, forwardString);
               if (forwardUrl != null) {
                  this.getServletContext().getRequestDispatcher(forwardUrl).forward(request, response);
               }
            }
         } else {
            CLIENT_LOGGER.log(Level.INFO, "ServletAPI unavailable for : {0} ", urlPath);
         }
      } catch (Exception var12) {
         CLIENT_LOGGER.log(Level.SEVERE, "Exception while executing ServletAPI ", (Throwable)var12);
      }
   }

   private JSONObject getMappingInfo(String urlPath, HttpServletRequest request) throws JSONException {
      if (apiMapping.length() == 0) {
         this.init();
      }

      if (apiMapping.get(urlPath) instanceof JSONObject) {
         return apiMapping.getJSONObject(urlPath);
      } else {
         new JSONObject();
         JSONArray mappingArray = apiMapping.getJSONArray(urlPath);

         for (int i = 0; i < mappingArray.length(); i++) {
            JSONObject mappingInfos = mappingArray.getJSONObject(i);
            String methodName = request.getMethod().toUpperCase();
            if (mappingInfos.has(methodName)) {
               mappingInfos = mappingInfos.getJSONObject(methodName);
            }

            if (mappingInfos.has("MTCALL_NAME")) {
               String mTCallValue = request.getParameter(mappingInfos.optString("MTCALL_NAME", null));
               if (mTCallValue != null && mTCallValue.equals(mappingInfos.optString("MTCALL_VALUE", null))) {
                  return mappingInfos;
               }
            }
         }

         for (int i = 0; i < mappingArray.length(); i++) {
            JSONObject var8 = mappingArray.getJSONObject(i);
            String methodNamex = request.getMethod().toUpperCase();
            if (var8.has(methodNamex)) {
               var8 = var8.getJSONObject(methodNamex);
            }

            if (var8.has("MTCALL_NAME")) {
               String mTCallValue = "unspecified";
               if (mTCallValue.equals(var8.optString("MTCALL_VALUE", null))) {
                  return var8;
               }
            }
         }

         return new JSONObject();
      }
   }
}
