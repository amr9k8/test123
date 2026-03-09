package com.zoho.waf.lib.urlconnection.util;

import com.zoho.waf.lib.urlconnection.error.URLConnectionErrorCode;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import com.zoho.waf.util.DomainUtil;
import com.zoho.waf.util.IPUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class URLUtil {
   private static final Logger LOGGER = Logger.getLogger(URLUtil.class.getName());

   public static URL parse(String urlAsString) throws URLConnectionException {
      return parse(null, urlAsString);
   }

   public static URL parse(URL urlConext, String urlAsString) throws URLConnectionException {
      try {
         return new URL(urlConext, urlAsString);
      } catch (MalformedURLException var3) {
         LOGGER.log(
            Level.SEVERE,
            "Unable to parse the URL : {0} and URL Context {1}, Exception : {2}",
            new Object[]{WAFCommonUtil.getMaskedUrl(urlAsString), getMaskedUrl(urlConext), var3.getMessage()}
         );
         throw new URLConnectionException(URLConnectionErrorCode.URL_PARSING_FAILED);
      }
   }

   public static URL parseAndValidate(String urlAsString, boolean allowInternalHost) throws URLConnectionException {
      return parseAndValidate(null, urlAsString, allowInternalHost);
   }

   public static URL parseAndValidate(URL urlConext, String urlAsString, boolean allowInternalHost) throws URLConnectionException {
      URL url = parse(urlConext, urlAsString);
      validate(url, allowInternalHost);
      return url;
   }

   public static void validate(URL url, boolean allowInternalHost) throws URLConnectionException {
      boolean isAccessBlocked = false;
      validateURLScheme(url);
      String hostName = url.getHost();
      if (WAFCommonUtil.isValid(hostName)) {
         boolean isIPAddress = IPUtil.isValidIP(hostName);
         if (isIPAddress || DomainUtil.isFQDN(hostName)) {
            try {
               if (!isIPAddress && allowInternalHost) {
                  isAccessBlocked = DomainUtil.isLoopBackOrAnyLocalAddress(hostName);
               } else {
                  isAccessBlocked = DomainUtil.isInternal(hostName);
               }

               if (isAccessBlocked) {
                  LOGGER.log(Level.SEVERE, "Attempting to access internal host via URL. ACCESS DENIED for URL {0}", WAFCommonUtil.getMaskedUrl(url.toString()));
                  throw new URLConnectionException(URLConnectionErrorCode.INTERNAL_HOST_ACCESS_DENIED);
               }

               return;
            } catch (UnknownHostException var6) {
               LOGGER.log(Level.SEVERE, "Unknown host :: {0}", hostName);
               throw new URLConnectionException(URLConnectionErrorCode.UNKNOWN_HOST);
            }
         }
      }

      LOGGER.log(Level.SEVERE, "Host name \"{0}\" is not valid. URL : \"{1}\"", new Object[]{hostName, WAFCommonUtil.getMaskedUrl(url.toString())});
      throw new URLConnectionException(URLConnectionErrorCode.INVALID_DOMAIN_NAME);
   }

   public static void validateURLScheme(URL url) throws URLConnectionException {
      validateHttpScheme(url);
   }

   public static void validateHttpScheme(URL url) throws URLConnectionException {
      String protocol = url.getProtocol();
      if (!"http".equals(protocol) && !"https".equals(protocol)) {
         LOGGER.log(Level.SEVERE, "Unsupported url protocol \"{0}\". URL : \"{1}\"", new Object[]{protocol, WAFCommonUtil.getMaskedUrl(url.toString())});
         throw new URLConnectionException(URLConnectionErrorCode.UNSUPPORTED_URL_PROTOCOL);
      }
   }

   public static String getMaskedUrl(URL url) {
      return url != null ? WAFCommonUtil.getMaskedUrl(url.toString()) : null;
   }
}
