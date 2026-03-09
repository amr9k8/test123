package com.zoho.waf.util;

import com.google.common.net.UrlEscapers;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EncodeUtil {
   private static final Logger LOGGER = Logger.getLogger(EncodeUtil.class.getName());

   public static String encodeURLPath(String urlComponent) {
      return UrlEscapers.urlPathSegmentEscaper().escape(urlComponent);
   }

   public static String base64UrlEncode(byte[] binaryData) {
      return Base64.getUrlEncoder().withoutPadding().encodeToString(binaryData);
   }

   public static byte[] base64Decode(String base64String) {
      try {
         return base64UrlDecode(base64String);
      } catch (Exception var2) {
         LOGGER.log(Level.FINE, "Exception while decoding the String", (Throwable)var2);
         return base64MimeDecode(base64String);
      }
   }

   public static byte[] base64UrlDecode(String base64String) {
      return Base64.getUrlDecoder().decode(base64String);
   }

   public static String base64UrlDecodeAsString(String base64String) {
      return new String(base64UrlDecode(base64String), StandardCharsets.UTF_8);
   }

   private static byte[] base64MimeDecode(String base64String) {
      return Base64.getMimeDecoder().decode(base64String);
   }
}
