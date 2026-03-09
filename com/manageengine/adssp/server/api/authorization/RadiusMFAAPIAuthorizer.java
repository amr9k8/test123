package com.manageengine.adssp.server.api.authorization;

import com.manageengine.ads.fw.api.RestAPIAuthorization;
import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;

public class RadiusMFAAPIAuthorizer implements RestAPIAuthorization, RestAPIErrorHandler {
   private static Logger logger = Logger.getLogger(RadiusMFAAPIAuthorizer.class.getName());
   private static ArrayList<String> allowedRADIUSMFAAPIUrls = new ArrayList<String>() {
      {
         this.add("/ServletAPI/mfa/radius/preauth");
         this.add("/ServletAPI/mfa/radius/auth");
      }
   };

   public boolean isAuthorized(HttpServletRequest request) throws Exception {
      try {
         String[] apiAuthCreds = getBasicAuthorization(request).split(":");
         if (apiAuthCreds != null && apiAuthCreds.length == 2) {
            String radiusApp = RadiusMFAHandler.getRadiusMFAAppName(apiAuthCreds[0]);
            String authHash = apiAuthCreds[1];
            String authHashData = getAuthHashData(request);
            String secretKey = RadiusMFAHandler.getSecretKey(radiusApp, false);
            if (StringUtil.isEmpty(secretKey)) {
               logger.log(
                  Level.WARNING,
                  "RadiusMFAAPIAuthorizer :: isAuthorized : Permission denied since invalid RADIUS app or Secret key for the app is not yet generated."
               );
               throw new Exception("INVALID_AUTH_REQUEST_DATA");
            } else {
               String hmacHash = SecurityHandler.getHMACHash(secretKey, authHashData, "HmacSHA256");
               if (StringUtil.isEmpty(hmacHash) || !authHash.equals(Base64.encodeBase64String(hmacHash.getBytes()))) {
                  return false;
               } else if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_VPN_MFA)) {
                  logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: isAuthorized  : Professional License is required");
                  throw new ADSSPException("LICENSE_INSUFFICIENT");
               } else {
                  return true;
               }
            }
         } else {
            throw new Exception("INVALID_AUTH_HEADER");
         }
      } catch (Exception var8) {
         logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: isAuthorized : Exception - ", (Throwable)var8);
         throw var8;
      }
   }

   public void cleanupTask(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {
   }

   private static String getAuthHashData(HttpServletRequest request) throws Exception {
      StringBuilder apiRequestData = new StringBuilder();
      String contentType = request.getHeader("Content-Type");
      if (!StringUtil.isEmpty(contentType) && "application/x-www-form-urlencoded".equalsIgnoreCase(contentType)) {
         String date = request.getHeader("Date");
         if (!StringUtil.isEmpty(date)) {
            SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
            rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dateObj = rfc2822DateFormat.parse(date);
            long timeDelay = Math.abs(new Date().getTime() - dateObj.getTime());
            if (timeDelay >= 300000L) {
               logger.log(
                  Level.WARNING,
                  "RadiusMFAAPIAuthorizer :: getAuthHashData : Time varies more than 5 mins: Invalid request or the time is not in sync between the client and ADSelfService Plus server"
               );
               throw new Exception("AUTH_FAILED");
            } else {
               apiRequestData.append(date);
               if (!"POST".equalsIgnoreCase(request.getMethod())) {
                  logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: getAuthHashData : Invalid HTTP method");
                  throw new Exception("AUTH_FAILED");
               } else {
                  apiRequestData.append("POST");
                  String apiURI = getRadiusMFAAPIURI(request.getRequestURI());
                  if (apiURI == null) {
                     throw new Exception("URI_NOT_ALLOWED");
                  } else {
                     apiRequestData.append(apiURI);
                     return apiRequestData.toString();
                  }
               }
            }
         } else {
            logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: getAuthHashData : Invalid Date header");
            throw new Exception("INVALID_AUTH_REQUEST_DATA");
         }
      } else {
         logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: getAuthHashData : Invalid Content-Type header");
         throw new Exception("INVALID_AUTH_REQUEST_DATA");
      }
   }

   private static String getRadiusMFAAPIURI(String requestURI) {
      for (String apiUrl : allowedRADIUSMFAAPIUrls) {
         if (requestURI.endsWith(apiUrl)) {
            return apiUrl;
         }
      }

      return null;
   }

   private static String getBasicAuthorization(HttpServletRequest request) throws IllegalArgumentException {
      String authScheme = "Basic ";
      String authzHeader = request.getHeader("Authorization");
      if (!StringUtil.isEmpty(authzHeader) && authzHeader.startsWith("Basic ")) {
         return authzHeader.substring("Basic ".length());
      } else {
         throw new IllegalArgumentException("INVALID_AUTH_REQUEST_DATA");
      }
   }

   public Properties getErrorProperties(String errorCode) {
      return this.getErrorProperties(errorCode, null);
   }

   public Properties getErrorProperties(String errorCode, Properties params) {
      Properties props = new Properties();
      if (errorCode.equals("LICENSE_INSUFFICIENT")) {
         props.put("result", "bypass");
         props.put("status_msg", "Bypassing MFA due to Invalid license");
         logger.log(Level.INFO, "MFAAPIController :: doPreAuth : Product is not licensed, hence bypass given for MFA");
      } else {
         props.put("result", "api_auth_failed");
         props.put("status_msg", "REST API authorization failed");
      }

      logger.log(Level.WARNING, "RadiusMFAAPIAuthorizer :: getErrorProperties : errorCode - " + errorCode);
      return props;
   }
}
