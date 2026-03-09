package com.adventnet.iam.security;

import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public abstract class SecureErrorServlet extends HttpServlet {
   protected void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      SecurityRequestWrapper safeReq = (SecurityRequestWrapper)request.getAttribute(SecurityRequestWrapper.class.getName());
      IAMSecurityException ex = (IAMSecurityException)request.getAttribute(IAMSecurityException.class.getName());
      if (ex != null) {
         if (ex.getErrorCode() == "HIP_REQUIRED") {
            if (SecurityFilterProperties.getInstance(request).handleErrorPageHip()) {
               request.getRequestDispatcher("/handledoscaptcha.jsp?dosdigest=" + ex.getHipDigest()).include(request, response);
            }
         } else if (SecurityFilterProperties.getInstance(request).handleErrorPageJsonResponse()) {
            response.addHeader("Content-Type", "application/json;charset=UTF-8");
            response.getWriter()
               .println(new JSONObject().put("errorCode", ex.getErrorCode()).put("status", request.getAttribute("javax.servlet.error.status_code")).toString());
         }
      }

      if (safeReq != null) {
         super.service(safeReq, response);
      } else {
         super.service(request, response);
      }
   }

   public static AccessInfo getAccessInfo(String throttleKey) {
      return null;
   }
}
