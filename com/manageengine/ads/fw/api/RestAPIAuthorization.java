package com.manageengine.ads.fw.api;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface RestAPIAuthorization {
   boolean isAuthorized(HttpServletRequest var1) throws Exception;

   void cleanupTask(HttpServletRequest var1, HttpServletResponse var2);
}
