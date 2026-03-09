package com.manageengine.adssp.server.security;

import com.adventnet.iam.security.ZSecAuthenticationProviderImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;

public class ADSSPSecurityAuthImpl extends ZSecAuthenticationProviderImpl {
   private static Logger logger = Logger.getLogger(ADSSPSecurityAuthImpl.class.getName());
   private static final Pattern COMMA_SEPERATED_VALUES_PATTERN = Pattern.compile("\\s*,\\s*");
   private static final String IPV4_PATTERN = "((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*";

   public String GET_IAM_COOKIE(HttpServletRequest request) {
      return request.getUserPrincipal() != null ? request.getSession(false).getId() : super.GET_IAM_COOKIE(request);
   }

   public String getRemoteAddr(HttpServletRequest request, String remoteIp) {
      try {
         if (remoteIp.contains(",")) {
            String[] remoteIpHeaderValue = COMMA_SEPERATED_VALUES_PATTERN.split(remoteIp);
            remoteIp = remoteIpHeaderValue[0];
         }

         Pattern VALID_IPV4_PATTERN = null;
         VALID_IPV4_PATTERN = Pattern.compile("((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*", 2);
         Matcher mp = VALID_IPV4_PATTERN.matcher(remoteIp);
         if (mp.matches()) {
            remoteIp = mp.group(1);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getRemoteAddr method :: " + var5.getMessage(), (Throwable)var5);
      }

      return remoteIp;
   }
}
