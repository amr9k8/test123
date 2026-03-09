package com.zoho.waf.plugin.servlet;

import com.zoho.waf.api.auth.SystemAuthToken;
import com.zoho.waf.api.auth.SystemPrincipal;
import com.zoho.waf.api.auth.Token;
import com.zoho.waf.api.jwt.JwtPayload;
import java.security.Principal;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class SFTempWAFRequestWrapper extends WAFRequestWrapper {
   private static final Logger LOGGER = Logger.getLogger(SFTempWAFRequestWrapper.class.getName());
   private HttpServletRequest request;

   public SFTempWAFRequestWrapper(HttpServletRequest request) {
      super(request);
      this.request = (HttpServletRequest)request.getAttribute("com.adventnet.iam.security.SecurityRequestWrapper");
   }

   @Override
   public String getHeader(String name) {
      return this.request.getHeader(name);
   }

   @Override
   public String getParameter(String paramName) {
      return this.request.getParameter(paramName);
   }

   @Override
   public String getRemoteAddr() {
      return this.request.getRemoteAddr();
   }

   public String getServiceName() {
      Principal principal = this.getUserPrincipal();
      return principal instanceof SystemPrincipal ? ((SystemPrincipal)principal).getRemoteServiceName() : null;
   }

   public String getSignedData() {
      Principal principal = this.getUserPrincipal();
      if (principal != null && principal instanceof SystemPrincipal) {
         Token token = ((SystemPrincipal)principal).getToken();
         if (token != null && token instanceof SystemAuthToken) {
            JwtPayload payload = ((SystemAuthToken)token).getPayload();
            return payload != null ? payload.getSubject() : null;
         }
      }

      return null;
   }

   public Object getAuthProvider() {
      return this.request.getAttribute("com.adventnet.iam.authentication.provider");
   }
}
