package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.owasp.esapi.codecs.Codec;
import org.owasp.esapi.codecs.MySQLCodec;
import org.owasp.esapi.codecs.MySQLCodec.Mode;
import org.owasp.esapi.reference.DefaultEncoder;

public class IAMEncoder {
   private static final Logger LOGGER = Logger.getLogger(IAMEncoder.class.getName());
   private static final String DOUBLE_QUOTE = "\"";
   private static final String NULL_STRING = "null";
   static IAMEncoder encoder = null;
   static DefaultEncoder defaultEncoder = null;
   public static Codec defaultDBCodec = new MySQLCodec(Mode.STANDARD);
   public static Codec ansi_codec = new MySQLCodec(Mode.ANSI);

   public static IAMEncoder encoder() {
      if (encoder == null) {
         encoder = new IAMEncoder();
      }

      return encoder;
   }

   public IAMEncoder() {
      List<String> codecsList = new ArrayList<>();
      codecsList.add("PercentCodec");
      defaultEncoder = new DefaultEncoder(codecsList);
   }

   public String canonicalize(String input) {
      if (input == null) {
         return null;
      } else {
         try {
            return defaultEncoder.canonicalize(input);
         } catch (Throwable var3) {
            LOGGER.log(Level.FINE, "Canonicalize failed : {0}", var3);
            return null;
         }
      }
   }

   public static String encodeHTML(String data) {
      encoder();
      return defaultEncoder.encodeForHTML(data);
   }

   public static String encodeHTMLAttribute(String data) {
      encoder();
      return defaultEncoder.encodeForHTMLAttribute(data);
   }

   public static String encodeJavaScript(String data) {
      encoder();
      return defaultEncoder.encodeForJavaScript(data);
   }

   public static String encodeJavaScript(JSONObject json) {
      if (json == null) {
         return "null";
      } else {
         try {
            Iterator<String> keys = json.keys();
            StringBuffer sb = new StringBuffer("{");

            while (keys.hasNext()) {
               if (sb.length() > 1) {
                  sb.append(',');
               }

               String name = keys.next();
               if (name == null) {
                  sb.append("null");
               } else {
                  sb.append("\"").append(encodeJavaScript(name)).append("\"");
               }

               sb.append(':');
               sb.append(jsonValueToString(json.opt(name)));
            }

            sb.append('}');
            return sb.toString();
         } catch (Exception var4) {
            return null;
         }
      }
   }

   public static String encodeJavaScript(JSONArray json) {
      if (json == null) {
         return "null";
      } else {
         try {
            StringBuffer sb = new StringBuffer("[");
            int limit = json.length();

            for (int i = 0; i < limit; i++) {
               if (i > 0) {
                  sb.append(',');
               }

               sb.append(jsonValueToString(json.opt(i)));
            }

            sb.append(']');
            return sb.toString();
         } catch (Exception var4) {
            return null;
         }
      }
   }

   public static String encodeCSS(String data) {
      encoder();
      return defaultEncoder.encodeForCSS(data);
   }

   public static String encodeURL(String data) throws Exception {
      return encodeURL(data, true);
   }

   public static String encodeURL(String data, boolean isApplicationXwwwURLEncoded) throws Exception {
      if (SecurityUtil.isValid(data)) {
         String var10000;
         if (isApplicationXwwwURLEncoded) {
            encoder();
            var10000 = defaultEncoder.encodeForURL(data);
         } else {
            encoder();
            var10000 = defaultEncoder.encodeForURL(data).replaceAll("\\+", "%20");
         }

         data = var10000;
      }

      return data;
   }

   public static String encodeHeader(String data) throws Exception {
      return encodeChars(data);
   }

   private static String encodeChars(String input) {
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < input.length(); i++) {
         char c = input.charAt(i);
         if (c > ' ' && c < 127) {
            sb.append(c);
         } else {
            String str;
            try {
               str = URLEncoder.encode(String.valueOf(c), "UTF-8");
            } catch (UnsupportedEncodingException var6) {
               str = " ";
            }

            sb.append(str);
         }
      }

      return sb.toString();
   }

   public static String encodeVBScript(String data) {
      encoder();
      return defaultEncoder.encodeForVBScript(data);
   }

   @Deprecated
   public static String encodeSQL(String data) {
      encoder();
      return defaultEncoder.encodeForSQL(defaultDBCodec, data);
   }

   @Deprecated
   public static String encodeSQLForNonPatternContext(String data) {
      encoder();
      return defaultEncoder.encodeForSQL(ansi_codec, data);
   }

   @Deprecated
   public static String safeEncodeHTML(String data) throws Exception {
      if (isOutputEncodeRequired(data, "html_escape_pat")) {
         encoder();
         return defaultEncoder.encodeForHTML(data);
      } else {
         return data;
      }
   }

   @Deprecated
   public static String safeEncodeHTMLAttribute(String data) throws Exception {
      if (isOutputEncodeRequired(data, "html_attribute_escape_pat")) {
         encoder();
         return defaultEncoder.encodeForHTMLAttribute(data);
      } else {
         return data;
      }
   }

   @Deprecated
   public static String safeEncodeJavaScript(String data) throws Exception {
      if (isOutputEncodeRequired(data, "javascript_escape_pat")) {
         encoder();
         return defaultEncoder.encodeForJavaScript(data);
      } else {
         return data;
      }
   }

   @Deprecated
   public static String safeEncodeCSS(String data) throws Exception {
      if (isOutputEncodeRequired(data, "css_escape_pat")) {
         encoder();
         return defaultEncoder.encodeForCSS(data);
      } else {
         return data;
      }
   }

   private static boolean isOutputEncodeRequired(String data, String patternName) throws Exception {
      if (!SecurityUtil.isValid(data)) {
         return false;
      } else {
         LOGGER.log(Level.FINE, "Output Encode");
         if (SecurityFilterProperties.getCommonRegexPattern("cleartextpattern").matcher(data).matches()) {
            LOGGER.log(Level.FINE, "XSS DETECT/FILTERING NOT NEEDED AS CLEARTEXT PARAM : {0} ", data);
            return false;
         } else {
            Pattern encodeCheckPattern = SecurityFilterProperties.getCommonRegexPattern(patternName);
            if (encodeCheckPattern == null) {
               LOGGER.log(Level.SEVERE, "Pattern not defined in security-common.xml file . Pattern name : ", patternName);
               throw new IAMSecurityException("PATTERN_NOT_DEFINED");
            } else {
               return encodeCheckPattern.matcher(data).find();
            }
         }
      }
   }

   private static String jsonValueToString(Object value) {
      if (value == null) {
         return "null";
      } else if (value instanceof Boolean) {
         return value.toString();
      } else if (value instanceof Number) {
         return jsonNumberToString((Number)value);
      } else if (value instanceof String) {
         return "\"" + encodeJavaScript(value.toString()) + "\"";
      } else if (value instanceof JSONObject) {
         return encodeJavaScript((JSONObject)value);
      } else if (value instanceof JSONArray) {
         return encodeJavaScript((JSONArray)value);
      } else if (value instanceof Map) {
         return encodeJavaScript(new JSONObject((Map)value));
      } else if (value instanceof Collection) {
         return encodeJavaScript(new JSONArray((Collection)value));
      } else {
         return value.getClass().isArray() ? encodeJavaScript(new JSONArray(value)) : "\"" + encodeJavaScript(value.toString()) + "\"";
      }
   }

   private static String jsonNumberToString(Number n) throws JSONException {
      if (n == null) {
         throw new JSONException("Null pointer");
      } else {
         if (n instanceof Double) {
            if (((Double)n).isInfinite() || ((Double)n).isNaN()) {
               throw new JSONException("JSON does not allow non-finite numbers.");
            }
         } else if (n instanceof Float && (((Float)n).isInfinite() || ((Float)n).isNaN())) {
            throw new JSONException("JSON does not allow non-finite numbers.");
         }

         String s = n.toString();
         if (s.indexOf(46) > 0 && s.indexOf(101) < 0 && s.indexOf(69) < 0) {
            while (s.endsWith("0")) {
               s = s.substring(0, s.length() - 1);
            }

            if (s.endsWith(".")) {
               s = s.substring(0, s.length() - 1);
            }
         }

         return s;
      }
   }
}
