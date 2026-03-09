package com.manageengine.idmf.fw.util;

import javax.servlet.http.HttpServletRequest;

public class IDMThreadLocal {
   private static final ThreadLocal<IDMThreadLocal.RequestInfo> REQUEST_INFO_LOCAL = new ThreadLocal<>();
   private static final InheritableThreadLocal<HttpServletRequest> REQUEST_THREAD_LOCAL = new InheritableThreadLocal<>();

   public static void initialize(HttpServletRequest request) {
      setCurrentRequest(request);
   }

   public static HttpServletRequest getCurrentRequest() {
      HttpServletRequest request = REQUEST_THREAD_LOCAL.get();
      if (request != null) {
         try {
            request.getRequestURI();
         } catch (IllegalStateException var2) {
            if (var2.getMessage().contains("recycled")) {
               return null;
            }
         }
      }

      return request;
   }

   public static void setCurrentRequest(HttpServletRequest request) {
      REQUEST_THREAD_LOCAL.set(request);
   }

   public static void clean() {
      REQUEST_THREAD_LOCAL.remove();
      REQUEST_INFO_LOCAL.remove();
   }

   public static void setZoid(Long zoid) {
      getRequestInfo().setZoid(zoid);
   }

   public static Long getZoid() {
      return getRequestInfo().getZoid();
   }

   public static void setLoginName(String loginName) {
      getRequestInfo().setLoginName(loginName);
   }

   public static String getLoginName() {
      return getRequestInfo().getLoginName();
   }

   private static IDMThreadLocal.RequestInfo getRequestInfo() {
      IDMThreadLocal.RequestInfo requestInfo = REQUEST_INFO_LOCAL.get();
      if (requestInfo == null) {
         requestInfo = new IDMThreadLocal.RequestInfo();
         REQUEST_INFO_LOCAL.set(requestInfo);
      }

      return requestInfo;
   }

   public static class RequestInfo {
      private Long zoid;
      private String loginName;

      private void setZoid(Long zoid) {
         this.zoid = zoid;
      }

      private Long getZoid() {
         return this.zoid;
      }

      private String getLoginName() {
         return this.loginName;
      }

      private void setLoginName(String loginName) {
         this.loginName = loginName;
      }
   }
}
