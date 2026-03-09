package com.manageengine.ads.fw.common.api.rest;

import com.adventnet.iam.security.ActionRule;
import com.manageengine.ads.fw.common.api.rest.annotation.ADSRestAnnotationResolver;
import com.manageengine.ads.fw.common.api.rest.response.APIResponse;
import com.manageengine.ads.fw.common.api.rest.response.APIResponseBuilder;
import com.manageengine.ads.fw.common.exception.ADSException;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class RestAPIServlet extends HttpServlet {
   private static final long serialVersionUID = -1L;
   private static final String URLRULE = "urlrule";
   private static final String API_METHOD = "apimethod";
   private static final String PACKAGE_SEPERATOR = ".";
   private static Logger logger = Logger.getLogger(RestAPIServlet.class.getName());
   private static final Map<String, Method> API_METHODS = new ConcurrentHashMap<>();

   public void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String apiMethod = null;

      try {
         Method method = this.getMethodToCall(request);
         Object[] parameterValues = this.getParameterValues(request, method);
         APIResponse apiResponse = this.preCheck(method, parameterValues);
         if (apiResponse == null) {
            apiResponse = this.getResponse(method, parameterValues);
         }

         RestUtil.setHttpResponse(response, apiResponse);
      } catch (ADSException var7) {
         var7.logException(logger);
         RestUtil.setHttpResponse(response, APIResponseBuilder.getErrorResponse(var7));
      } catch (Throwable var8) {
         logger.log(Level.SEVERE, "Error occured invoking the API Method : " + apiMethod, var8);
         RestUtil.setHttpResponse(response, APIResponseBuilder.getInternalServerError(var8));
      }
   }

   private APIResponse getResponse(Method method, Object[] parameterValues) throws Throwable {
      try {
         return (APIResponse)method.invoke(null, parameterValues);
      } catch (InvocationTargetException var4) {
         throw var4.getCause();
      }
   }

   private Method getMethodToCall(HttpServletRequest request) throws ClassNotFoundException {
      ActionRule rule = (ActionRule)request.getAttribute("urlrule");
      String apiMethod = rule.getCustomAttribute("apimethod");
      return this.getMethod(apiMethod);
   }

   private APIResponse preCheck(Method method, Object[] parameterValues) {
      return null;
   }

   private Method getMethod(String apiMethod) throws ClassNotFoundException {
      if (API_METHODS.containsKey(apiMethod)) {
         return API_METHODS.get(apiMethod);
      } else {
         this.fillAPIMethods(apiMethod);
         return API_METHODS.get(apiMethod);
      }
   }

   private void fillAPIMethods(String apiMethod) throws ClassNotFoundException, SecurityException {
      String className = this.getClassName(apiMethod);
      Class<?> apiClass = Class.forName(className);
      Method[] methods = apiClass.getDeclaredMethods();

      for (Method method : methods) {
         if (Modifier.isPublic(method.getModifiers()) && APIResponse.class.isAssignableFrom(method.getReturnType())) {
            API_METHODS.put(className + "." + method.getName(), method);
         }
      }
   }

   private String getClassName(String apiMethod) {
      return apiMethod.substring(0, apiMethod.lastIndexOf("."));
   }

   private Object[] getParameterValues(HttpServletRequest request, Method method) throws Exception {
      ArrayList<Object> paramList = new ArrayList<>();
      Class<?>[] parameterTypes = method.getParameterTypes();
      Annotation[][] annotations = method.getParameterAnnotations();

      for (int i = 0; i < parameterTypes.length; i++) {
         Annotation annotation = annotations[i][0];
         Class<?> paramDataType = parameterTypes[i];
         paramList.add(ADSRestAnnotationResolver.getInstance().getParameterValue(request, annotation, paramDataType));
      }

      return paramList.toArray();
   }
}
