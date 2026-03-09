package com.manageengine.adssp.server.mfa;

import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class RedirectException extends Exception {
   private String redirectUrl;
   private Boolean isRedirect = false;

   public RedirectException(String url) {
      this.redirectUrl = url;
   }

   public RedirectException(String url, Boolean isRedirect) {
      this.redirectUrl = url;
      this.isRedirect = isRedirect;
   }

   public void doRedirect(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String contextPath = request.getContextPath();
      if (!this.isRedirect) {
         if (this.redirectUrl.startsWith(contextPath)) {
            this.redirectUrl = this.redirectUrl.replace(contextPath, "");
         }

         request.getRequestDispatcher(this.redirectUrl).forward(request, response);
      } else {
         if (!this.redirectUrl.startsWith("/")) {
            this.redirectUrl = "/" + this.redirectUrl;
         }

         response.sendRedirect(contextPath + this.redirectUrl);
      }
   }
}
