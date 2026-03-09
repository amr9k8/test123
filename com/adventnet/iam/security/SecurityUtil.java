package com.adventnet.iam.security;

import com.adventnet.iam.xss.IAMJSONTokener;
import com.adventnet.iam.xss.XSSUtil;
import com.zoho.logs.logclient.LogClientThreadLocal;
import com.zoho.lpzc.antispam.url.result.UrlValidationResult;
import com.zoho.lpzc.antispam.url.validator.SafeUrlValidator;
import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import com.zoho.security.api.wrapper.URLWrapper;
import com.zoho.security.apiimpact.APIImpact;
import com.zoho.security.eventfw.EventDataProcessor;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.log.ZSEC_EXCEPTION_IN_ENABLING_SAMESITE_FOR_CSRF_COOKIE;
import com.zoho.security.eventfw.pojos.log.ZSEC_GETTING_URLENCODED_PARAMS_AS_INPUTSTREAM;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.eventfwimpl.ZSecSinglePointLoggerImplProvider;
import com.zoho.security.threadlocal.ZSecThreadLocal;
import com.zoho.security.threadlocal.ZSecThreadLocalRegistry;
import com.zoho.security.util.CommonUtil;
import com.zoho.security.util.HashUtil;
import com.zoho.security.util.TikaUtil;
import com.zoho.security.validator.url.URLValidatorRule;
import com.zoho.security.validator.url.ZSecURL;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFSystemAuthUtil;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.auth.SFTempInterDCSystemAuthProvider;
import com.zoho.waf.api.auth.SFTempIntraDCSystemAuthProvider;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.jwt.JwtConstants.Algorithm;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.plugin.servlet.SFTempWAFRequestWrapper;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.error.GeneralException;
import eu.medsea.mimeutil.MimeUtil;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.PasswordAuthentication;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.Authenticator.RequestorType;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.URIResolver;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.fileupload.disk.DiskFileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.xerces.impl.Constants;
import org.apache.xerces.util.SecurityManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.roaringbitmap.longlong.Roaring64NavigableMap;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import ua_parser.Parser;

public class SecurityUtil {
   public static final String ZSEC_PROXY_SERVER_NAME = "ZSEC_PROXY_SERVER_NAME";
   public static final String ZSEC_PROXY_SERVER_SIGNATURE = "ZSEC_PROXY_SERVER_SIGNATURE";
   public static final String ZSEC_PROXY_REQUEST = "ZSEC_PROXY_REQUEST";
   public static final String ZSEC_XFRAME_TRUSTED_SERVICE = "ZSEC_XFRAME_TRUSTED_SERVICE";
   public static final String IMPORTED_DATA_AS_FILE = "IMPORTED_DATA_AS_FILE";
   public static final String MULTIPART_FORM_REQUEST = "MULTIPART_FORM_REQUEST";
   public static final String MULTIPART_FORM_REQUEST_FILE_NAME = "MULTIPART_FORM_REQUEST_FILE_NAME";
   public static final String MULTIPART_FORM_REQUEST_FILE_SIZE = "MULTIPART_FORM_REQUEST_FILE_SIZE";
   public static final String MULTIPART_FORM_REQUEST_FILE_PATH = "MULTIPART_FORM_REQUEST_FILE_PATH";
   public static final String MULTIPART_FORM_REQUEST_FILE_CONTENT = "MULTIPART_FORM_REQUEST_FILE_CONTENT";
   public static final String ZSEC_LIVE_WINDOW_REQ_THROTTLES_KEY = "ZSEC_LIVE_WINDOW_REQ_THROTTLES_KEY";
   private static final Logger LOGGER = Logger.getLogger(SecurityUtil.class.getName());
   public static final int BUFFER_SIZE = 1024;
   public static final String CHARSET = "UTF-8";
   public static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
   private static Pattern inverseClearTextPattern = Pattern.compile("((?![0-9a-zA-Z_\\-\\.\\$@\\?\\,\\:\\'\\/\\!\\P{InBasicLatin}\\s]).)+");
   private static MatcherUtil matcherUtil = null;
   public static final ZSecThreadLocal<HttpServletRequest> CURRENT_REQUEST = new ZSecThreadLocal<>();
   public static final String ZOHO_INPUTSTREAM = "zoho-inputstream";
   public static final String ZOHO_PARAMORSTREAM = "zoho-paramorstream";
   private static final ZSecThreadLocal<DocumentBuilder> DOCUMENT_BUILDER = new ZSecThreadLocal<>();
   private static final ZSecThreadLocal<TransformerFactory> TRANSFORMER_FACTORY = new ZSecThreadLocal<>();
   private static final ZSecThreadLocal<XMLReader> XML_READER = new ZSecThreadLocal<>();
   private static final ZSecThreadLocal<SchemaFactory> SCHEMAFACTORY = new ZSecThreadLocal<>();
   private static final ZSecThreadLocal<List<Object>> ZSECEVENTS = new ZSecThreadLocal<>();
   private static final ThreadLocal<Integer> THROWALLJSONERRORSCOUNT = ZSecThreadLocal.withInitial(() -> {
      return 0;
   });
   private static final ZSecThreadLocal<Map<String, String>> UNVALIDATED_ZIP_ENTRIES = new ZSecThreadLocal<>();
   private static boolean isMimeDetectorRegistered = false;
   protected static final String TIKA = "tika";
   private static final String MIMEUTILWITHTIKA = "mimeutilwithtika";
   public static final String ZSEC_USER_IMPORT_URL = "ZSEC_USER_IMPORT_URL";
   public static final String API_CALL = "API_CALL";
   private static Hex hexCodec = new Hex();
   public static final String ZSEC_SERVICE_NAME_URL = "/getzsecservicename";
   static final String STATELESS_AUTH_CSRF_COOKIE_NAME_SUFFIX = "_slauth";
   public static final String STREAM_CONTENT_AS_FILE = "STREAM_CONTENT_AS_FILE";
   private static boolean isLogClientThreadLocalClassLoaded;
   private static final char WINDOWS_SEPARATOR = '\\';
   private static final String WAF_SCHEDULER_THREAD_NAME = "waf_scheduler";
   private static final ScheduledExecutorService WAF_SCHEDULER;
   static final List<String> HEADERS_TO_EXCLUDE_ON_WEBHOOK_ACCEES = Arrays.asList("authorization", "z-authorization", "cookie", "zs-systemauthorization");
   static final List<String> PARAMS_TO_EXCLUDE_ON_WEBHOOK_ACCEES = Arrays.asList("iscsignature", "ticket", "iscticket", "authtoken");
   private static final List<String> PATH_TRAVERSAL_PREFIX_PATTERNS = Arrays.asList(
      "../", "%2e%2e/", "%2e./", ".%2e/", "%2e%2E/", "%2E%2E/", "%2E./", ".%2E/", "%2E%2e/"
   );
   private static final List<String> PATH_TRAVERSAL_SUFFIX_PATTERNS = Arrays.asList(
      "/..", "/%2e%2e", "/%2e.", "/.%2e", "/%2e%2E", "/%2E%2E", "/%2E.", "/.%2E", "/%2E%2e"
   );
   static final List<String> PATH_TRAVERSAL_PATTERNS = new ArrayList<>();
   public static final Pattern SINGLE_TIME_PATTERN = Pattern.compile("([0-9]+)(MS|S|M|H|D)?", 2);
   static final String APPLICATION_URLENCODED_CONTENT_TYPE = "application/x-www-form-urlencoded";
   private static Map<String, String> trustedDomainServiceMapping;
   private static final ThreadLocal<HttpServletRequest> CURRENT_LOGREQUEST = new ThreadLocal<>();
   static final String TMP_CSRF_SAMESITE_STRICT_COOKIENAME = "_zcsr_tmp";
   private static final List<String> HTTP_OVERRIDE_METHODS = new ArrayList<>(Arrays.asList("PUT", "DELETE", "PATCH"));
   private static final List<String> HTTP_MULTIPART_METHODS = Arrays.asList("POST", "PUT", "PATCH");
   public static final String Z_SIGNED_REMOTE_USER_IP = "Z-SIGNED_REMOTE_USER_IP";
   public static Roaring64NavigableMap torIPBitMap;
   private static final ZSecThreadLocal<APIImpact> API_IMPACT = new ZSecThreadLocal<>();
   static ThreadLocal<Integer> numberOfRedirectCounts;
   private static final BitSet CHARACTERS_TO_ESCAPE;
   private static final char[] CHAR_ARRAY;
   private static KeyFactory keyFactory;
   private static ZSecThreadLocal<String> currentWebAppName;
   static final LRUCacheMap<String, String> CSRFTOKENTOTICKETMAP;
   private static String confDirPath;

   public static MatcherUtil getMatcherUtil() {
      return matcherUtil;
   }

   public static void setMatcherUtil(MatcherUtil matcherUtilObj) {
      matcherUtil = matcherUtilObj;
   }

   public static String filterXSS(SecurityRequestWrapper request, String parameterValue, String xssPatternName) {
      return filterXSS(request.getRequestWebContext(), parameterValue, xssPatternName, request.getServerName());
   }

   public static String filterXSS(String webContext, String parameterValue, String xssPatternName, String serverName) {
      XSSUtil xssUtil = SecurityFilterProperties.getInstance(webContext).getXSSUtil(xssPatternName);
      if (xssUtil == null) {
         LOGGER.log(Level.SEVERE, "Invalid XSS filter configuation - Filter XSS method :: XSSPatternName : {0} ", xssPatternName);
         throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
      } else {
         return SecurityFilterProperties.getInstance(webContext).isTrustedScriptEnabled()
            ? xssUtil.filterXSS(serverName, parameterValue)
            : xssUtil.filterXSS(parameterValue);
      }
   }

   public static Pattern getRegexPattern(SecurityRequestWrapper request, String regexPattern) {
      return SecurityFilterProperties.getInstance(request).getRegexPattern(regexPattern);
   }

   public static RegexRule getRegexRule(SecurityRequestWrapper request, String regexPattern) {
      return SecurityFilterProperties.getInstance(request).getRegexRule(regexPattern);
   }

   public static boolean isValidPattern(String string, Pattern pattern) {
      return matchPattern(string, pattern);
   }

   public static boolean isValidPattern(String string, String pattern) {
      return matchPattern(string, pattern);
   }

   public static boolean detectXSS(String string, boolean isEnableXSSTimeoutMatcher) {
      return XSSUtil.detectXSS(string, isEnableXSSTimeoutMatcher);
   }

   public static boolean detectXSS(String string) {
      return XSSUtil.detectXSS(string);
   }

   public static String escapeHTMLTags(String string) {
      return htmlEscape(string);
   }

   public static String getCSRFCookieName(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).getCSRFCookieName();
   }

   public static String getStatelessAuthCSRFCookieName(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).getCSRFCookieName() + "_slauth";
   }

   private static String getAuthCSRFCookieName(HttpServletRequest request) {
      return ((SecurityRequestWrapper)request).isAuthenticatedViaStatelessCookie ? getStatelessAuthCSRFCookieName(request) : getCSRFCookieName(request);
   }

   public static String getCSRFParamName(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).getCSRFParamName();
   }

   public static Object applyJSONXSSPattern(SecurityRequestWrapper request, String jsonType, String xssPatternName, String paramName, String parameterValue) throws JSONException, IOException {
      Object value = null;
      if ("escape".equals(xssPatternName)) {
         IAMJSONTokener tokener = new IAMJSONTokener(parameterValue, true);
         if (jsonType.equals("JSONObject")) {
            value = new JSONObject(tokener);
         } else if (jsonType.equals("JSONArray")) {
            value = new JSONArray(tokener);
         }
      } else {
         boolean detectXSS = detectXSS(parameterValue, SecurityFilterProperties.getInstance(request).isEnableXSSTimeoutMatcher());
         if (detectXSS && ("throw".equals(xssPatternName) || "throwerror".equalsIgnoreCase(xssPatternName))) {
            throw new IAMSecurityException("XSS_DETECTED");
         }

         if (!detectXSS) {
            if (jsonType.equals("JSONObject")) {
               value = SecurityFilterProperties.getJsonLibrary().desJSONObject(parameterValue);
            } else if (jsonType.equals("JSONArray")) {
               value = SecurityFilterProperties.getJsonLibrary().desJSONArray(parameterValue);
            }
         } else {
            XSSUtil xssUtil = SecurityFilterProperties.getInstance(request).getXSSUtil(xssPatternName);
            if (xssUtil == null) {
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid XSS filter configuation - JSON validation :: Param Name : {0} , XSSPatternName : {1} , IPAddress : {2}",
                  new Object[]{paramName, xssPatternName, request.getRemoteAddr()}
               );
               throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
            }

            IAMJSONTokener tokener = new IAMJSONTokener(parameterValue, xssUtil);
            if (jsonType.equals("JSONObject")) {
               value = new JSONObject(tokener);
            } else if (jsonType.equals("JSONArray")) {
               value = new JSONArray(tokener);
            }
         }
      }

      return value;
   }

   public static String applyXSSPattern(SecurityRequestWrapper request, String xssPatternName, String parameterName, String parameterValue) {
      SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(request);
      if ("escape".equalsIgnoreCase(xssPatternName)) {
         return escapeHTMLTags(parameterValue);
      } else if (!secFilterProps.isXSSPatternDetectEnabled() || !"throwerror".equalsIgnoreCase(xssPatternName) && !"throw".equals(xssPatternName)) {
         if (isClearText(request, "cleartext:check", parameterName, parameterValue)) {
            LOGGER.log(Level.FINE, "XSS DETECT/FILTERING NOT NEEDED AS CLEARTEXT  PARAM : {0} ", parameterName);
            return parameterValue;
         } else {
            XSSUtil xssUtil = SecurityFilterProperties.getInstance(request).getXSSUtil(xssPatternName);
            if (xssUtil == null) {
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid XSS filter configuation - Parameter validation :: Param Name : {0} , XSSPatternName : {1} , IPAddress : {2}",
                  new Object[]{parameterName, xssPatternName, request.getRemoteAddr()}
               );
               throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
            } else if (secFilterProps.isXSSPatternDetectEnabled()
               && !xssUtil.balanceHtmlTags()
               && !secFilterProps.isXSSPatternDetectForFilterDisabled()
               && !detectXSS(parameterValue, secFilterProps.isEnableXSSTimeoutMatcher())) {
               return parameterValue;
            } else {
               String resultStr = filterXSS(request, parameterValue, xssPatternName);
               if (!parameterValue.equals(resultStr)) {
                  LOGGER.log(Level.WARNING, "XSS FILTERED  PARAM_NAME : {0} IPADDRESS : {1}", new Object[]{parameterName, request.getRemoteAddr()});
                  List<String> remElements = xssUtil.getRemovedElements();
                  if (remElements != null) {
                     request.setRemovedXSSElements(parameterName, xssUtil.getRemovedElements());
                  }

                  if (secFilterProps != null && secFilterProps.isXSSFilterLogEnabled()) {
                     LOGGER.log(
                        Level.WARNING,
                        "XSS_FILTER_LOG :: PARAM_NAME : {0}  IPADDRESS : {1} \nORIGINAL_STRING : {2} \nXSS_FILTERED_STRING : {3} ",
                        new Object[]{parameterName, request.getRemoteAddr(), XSSUtil.getLogString(parameterValue), XSSUtil.getLogString(resultStr)}
                     );
                  }
               }

               return resultStr;
            }
         }
      } else if (detectXSS(parameterValue, secFilterProps.isEnableXSSTimeoutMatcher())) {
         LOGGER.log(Level.FINE, "XSS DETECTED  PARAM_NAME : {0} IPADDRESS : {1}", new Object[]{parameterName, request.getRemoteAddr()});
         throw new IAMSecurityException("XSS_DETECTED");
      } else {
         return parameterValue;
      }
   }

   public static String applyClearTextPattern(SecurityRequestWrapper request, String dataType, String parameterName, String parameterValue) {
      if (isClearText(request, dataType, parameterName, parameterValue)) {
         return parameterValue;
      } else if ("cleartext:removehtmlentities".equals(dataType)) {
         return removeHtmlEntities(parameterValue);
      } else {
         String xssPatternName = "throwerror";
         if ("cleartext:filter".equals(dataType)) {
            xssPatternName = "htmlfilter";
         } else {
            int parIdx = dataType.indexOf("cleartext:filter:");
            if (parIdx != -1) {
               xssPatternName = dataType.substring("cleartext:filter:".length(), dataType.length());
            }
         }

         return applyXSSPattern(request, xssPatternName, parameterName, parameterValue);
      }
   }

   public static boolean isClearText(SecurityRequestWrapper request, String dataType, String parameterName, String parameterValue) {
      String allowedValueRegex = "cleartextpattern";
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      RegexRule regexRule = filterConfig.getRegexRule(allowedValueRegex);
      if (regexRule == null) {
         LOGGER.log(
            Level.WARNING,
            "Regular Expression : cleartextpattern not found in security-common.xml . Check if you are using older version of security-common.xml"
         );
         LOGGER.log(Level.WARNING, "Type: {0} defined for parameter name : {1}", new Object[]{dataType, parameterName});
         throw new IAMSecurityException("PATTERN_NOT_DEFINED");
      } else {
         return matchPattern(parameterValue, regexRule);
      }
   }

   public static String getCSPNonce(HttpServletRequest request) {
      String cspNonce = (String)request.getAttribute(SecurityRequestWrapper.ZsecAttributes.waf_csp_nonce.name());
      if (cspNonce == null) {
         SecureRandom random = new SecureRandom();
         byte[] bytes = new byte[16];
         random.nextBytes(bytes);
         cspNonce = Base64.encodeBase64String(bytes);
         request.setAttribute(SecurityRequestWrapper.ZsecAttributes.waf_csp_nonce.name(), cspNonce);
      }

      return cspNonce;
   }

   private static String generateCSRFCookieValue() {
      return UUID.randomUUID().toString();
   }

   public static void setCookie(HttpServletRequest request, HttpServletResponse response, String name, String value) {
      setCookie(request, response, name, value, false);
   }

   public static void setCookie(HttpServletRequest request, HttpServletResponse response, String name, String value, boolean secure) {
      Cookie ca = new Cookie(name, value);
      ca.setPath("/");
      ca.setSecure(secure);
      response.addCookie(ca);
   }

   public static void removeCSRFCookie(HttpServletRequest request, HttpServletResponse response) {
      setCSRFCookie(request, response, getCSRFCookieName(request), "", "/", 0);
   }

   public static String setCSRFCookie(HttpServletRequest request, HttpServletResponse response) {
      String ticket = getIAMAuthenticatedCookie(request);
      String csrfCookieValue = null;
      if (isValid(ticket) && !SecurityFilterProperties.getInstance(request).isAuthCSRFDisabled()) {
         csrfCookieValue = generateAuthCSRFToken(request, response);
      }

      return setCSRFCookie(request, response, csrfCookieValue);
   }

   private static boolean isSecureOrProxyRequest(HttpServletRequest request) {
      return "https".equalsIgnoreCase(request.getScheme()) || ((SecurityRequestWrapper)request).isProxyRequest();
   }

   static String setCSRFCookie(HttpServletRequest request, HttpServletResponse response, String cookieValue) {
      if (cookieValue == null) {
         cookieValue = generateCSRFCookieValue();
      }

      String cookieName = cookieValue != null && cookieValue.length() == 128 ? getAuthCSRFCookieName(request) : getCSRFCookieName(request);
      request.setAttribute("_IAM_COOKIE_" + cookieName, cookieValue);
      setCSRFCookie(request, response, cookieName, cookieValue, "/", -1);
      return cookieValue;
   }

   private static void setCSRFCookie(HttpServletRequest request, HttpServletResponse response, String cookieName, String cookieValue, String path, int maxAge) {
      HttpCookie cookie = new HttpCookie(cookieName, cookieValue);
      cookie.setPath(path);
      cookie.setMaxAge(maxAge);
      cookie.setPriority(HttpCookie.PRIORITY.HIGH);
      boolean isSecure = isSecureOrProxyRequest(request);
      cookie.setSecure(isSecure);
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      HttpCookie.SAMESITE sameSiteMode = filterProps.getCSRFCookieSamesiteMode();
      if (sameSiteMode != HttpCookie.SAMESITE.NONE) {
         cookie.setSameSite(sameSiteMode.getValue());
      } else if (isSecure) {
         UserAgent ua = ((SecurityRequestWrapper)request).getUserAgent();
         if (ua != null && !ua.isSameSiteNoneIncompatibleClient()) {
            cookie.setSameSite(sameSiteMode.getValue());
         }
      }

      if (filterProps.isSetCSRFCookieHttpOnly()) {
         cookie.setHttpOnly(true);
      }

      response.addHeader("Set-Cookie", cookie.generateCookie());
      if (sameSiteMode != HttpCookie.SAMESITE.STRICT && filterProps.isEnabledCSRFSamesiteStrictTmpCookie()) {
         HttpCookie tmpCookie;
         try {
            tmpCookie = (HttpCookie)cookie.clone();
         } catch (CloneNotSupportedException var12) {
            LOGGER.log(
               Level.WARNING,
               "Unable to set CSRF cookie with samesite=strict. RequestURI : {0}, Ex Message : {1}",
               new Object[]{request.getRequestURI(), var12.getMessage()}
            );
            return;
         }

         tmpCookie.name = "_zcsr_tmp";
         tmpCookie.setSameSite(HttpCookie.SAMESITE.STRICT.getValue());
         response.addHeader("Set-Cookie", tmpCookie.generateCookie());
      }
   }

   public static String getCSRFCookie(HttpServletRequest request) {
      return getCSRFCookie(request, true);
   }

   public static String getCSRFCookie(HttpServletRequest request, boolean validateCSRFValue) {
      String attrName = "_IAM_COOKIE_" + getCSRFCookieName(request);
      if (request.getAttribute(attrName) != null) {
         return (String)request.getAttribute(attrName);
      } else {
         String cookieValue = getCookie(request, getCSRFCookieName(request));
         if (validateCSRFValue && !SecurityFilterProperties.getInstance(request).isAuthCSRFDisabled()) {
            String ticket = getIAMCookie(request);
            if (ticket != null && cookieValue != null) {
               if (isValidCurrentCSRFCookie(request, null, cookieValue, ticket)) {
                  return cookieValue;
               }

               return null;
            }
         }

         return cookieValue;
      }
   }

   public static String getStatelessAuthCSRFCookie(HttpServletRequest request) {
      String csrfCookieName = getStatelessAuthCSRFCookieName(request);
      String attrName = "_IAM_COOKIE_" + csrfCookieName;
      return request.getAttribute(attrName) != null ? (String)request.getAttribute(attrName) : getCookie(request, csrfCookieName);
   }

   public static boolean isInDevelopmentMode(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).isDevelopmentMode();
   }

   public static String getFileAsString(File file) throws FileNotFoundException, IOException {
      StringWriter content = new StringWriter();
      int readCount = 0;
      BufferedReader reader = null;

      try {
         reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
         char[] buf = new char[8192];

         while ((readCount = reader.read(buf)) > 0) {
            content.write(buf, 0, readCount);
         }
      } finally {
         if (reader != null) {
            reader.close();
         }

         if (content != null) {
            content.close();
         }
      }

      return content.toString();
   }

   public static void writeToFile(File file, String content) throws Exception {
      ByteArrayInputStream in = null;
      OutputStream out = null;

      try {
         in = new ByteArrayInputStream(content.getBytes("UTF8"));
         out = new FileOutputStream(file);
         byte[] buf = new byte[8192];

         int len;
         while ((len = in.read(buf)) > 0) {
            out.write(buf, 0, len);
         }
      } finally {
         if (in != null) {
            in.close();
         }

         if (out != null) {
            out.close();
         }
      }
   }

   public static int getRedirectCount() {
      if (numberOfRedirectCounts.get() == null) {
         numberOfRedirectCounts.set(0);
      }

      return numberOfRedirectCounts.get();
   }

   public static void resetRedirectCount() {
      numberOfRedirectCounts.set(0);
   }

   public static void incrementRedirectCount() {
      int i = getRedirectCount();
      numberOfRedirectCounts.set(++i);
   }

   public static String convertInputStreamAsString(InputStream in, long maxSize) {
      int read = 0;
      StringBuilder content = new StringBuilder();
      long streamSize = 0L;
      char[] buffer = new char[1024];
      Reader reader = null;

      try {
         reader = new InputStreamReader(in, "UTF-8");

         do {
            read = reader.read(buffer, 0, 1024);
            if (read > 0) {
               content.append(buffer, 0, read);
            }

            streamSize += read;
            if (maxSize != -1L && streamSize > maxSize) {
               LOGGER.log(Level.WARNING, "Inputstream exceed the maximum allowable length");
               throw new IAMSecurityException("MORE_THAN_MAX_LENGTH");
            }
         } while (read >= 0);
      } catch (UnsupportedEncodingException var18) {
         LOGGER.log(Level.WARNING, "Unable to read input stream (Encoding Not Supported) {0}", var18.getMessage());
         throw new IAMSecurityException("UNABLE_TO_ENCODE_INPUTSTREAM");
      } catch (IOException var19) {
         LOGGER.log(Level.WARNING, "Exception occured while reading input stream reason {0}", var19.getMessage());
         throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
      } finally {
         try {
            if (reader != null) {
               reader.close();
            }
         } catch (IOException var17) {
            LOGGER.log(Level.INFO, "Unable to close inputstream reader");
         }
      }

      return content.toString().trim();
   }

   static UploadedFileItem importFromURL(URL url, String uploadFieldName, UploadFileRule rule, SecurityRequestWrapper request) {
      if (url == null) {
         return null;
      } else {
         String fieldName = isValid(uploadFieldName) ? uploadFieldName : rule.getFieldName();

         try {
            String params = url.getQuery();
            params = params != null && !"".equals(params) ? "?" + params : "";
            url = new URL(
               url.getProtocol()
                  + "://"
                  + url.getHost()
                  + (url.getPort() != -1 && url.getPort() != 80 && url.getPort() != 443 ? ":" + url.getPort() : "")
                  + escapeURLPath(url.getPath())
                  + params
            );

            HttpURLConnection urlConn;
            try {
               URLWrapper wrappedURL = new URLWrapper(url.toString(), true);
               String userAgent = request.getHeader("User-Agent");
               if (userAgent != null) {
                  wrappedURL.setRequestProperty("User-Agent", userAgent);
               }

               String xForwardedFor = request.getRemoteAddr();
               boolean isPrivateIP = IPUtil.isPrivateIP(xForwardedFor);
               if (request.getHeader("X-Forwarded-For") != null) {
                  xForwardedFor = request.getHeader("X-Forwarded-For") + ", " + request.getRemoteAddr();
               }

               if (xForwardedFor != null && !isPrivateIP) {
                  wrappedURL.setRequestProperty("X-Forwarded-For", xForwardedFor);
               }

               SecurityFilterProperties secFilterProps = SecurityFilterProperties.getInstance(request);
               wrappedURL.setConnectTimeout(secFilterProps.getUploadFileRuleConnectionTimeOut());
               wrappedURL.setReadTimeout(secFilterProps.getUploadFileRuleReadTimeOut());
               Boolean allowImportURLRedirect = rule.isAllowImportURLRedirect();
               if (allowImportURLRedirect != null) {
                  wrappedURL.setInstanceFollowRedirects(allowImportURLRedirect);
               } else {
                  wrappedURL.setInstanceFollowRedirects(secFilterProps.isAllowImportURLRedirect());
               }

               wrappedURL.isImportURL(true);
               urlConn = wrappedURL.openURLConnection(SecurityFilterProperties.getProxy());
            } catch (IAMSecurityException var13) {
               throw new IAMSecurityException(var13.getErrorCode(), request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
            }

            return createUploadedFileItem(
               fieldName, url.toString(), urlConn.getContentType(), rule, urlConn.getInputStream(), urlConn.getHeaderFields(), request
            );
         } catch (IAMSecurityException var14) {
            throw var14;
         } catch (Exception var15) {
            LOGGER.log(Level.WARNING, "Import from the URL \"{0}\" failed", url);
            LOGGER.log(Level.WARNING, "", (Throwable)var15);
            throw new IAMSecurityException("UNABLE_TO_IMPORT", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
         }
      }
   }

   static UploadedFileItem createUploadedFileItem(
      String fieldName,
      String fileName,
      String contentType,
      UploadFileRule fileRule,
      InputStream inputStream,
      Map<String, List<String>> headerFields,
      SecurityRequestWrapper request
   ) throws Exception {
      DiskFileItemFactory factory = null;
      DiskFileItem item = null;

      try {
         File fileUploadDir = SecurityFilterProperties.getTempFileUploadDir();
         factory = new DiskFileItemFactory(0, fileUploadDir);
         item = SecurityDiskFileItem.createDiskFileItem(new TempFileName(request.getURLActionRule()), factory, fieldName, null, false, fileName);
         long fileMaxSizeInBytes = fileRule.getMaxSizeInKB();
         if (fileMaxSizeInBytes > 0L) {
            fileMaxSizeInBytes = fileRule.getMaxSizeInKB() * 1024L;
         }

         MessageDigest md = null;
         String hashAlgorithm = null;
         SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
         if (filterConfig != null && filterConfig.isenableReqInfoFileHashFromProperty()) {
            hashAlgorithm = filterConfig.getreqInfoFileHashAlgorithmFromProperty();
            md = MessageDigest.getInstance(hashAlgorithm);
         }

         copy(inputStream, new byte[8192], fileMaxSizeInBytes, fileRule, item, request, md);
         if (item.getSize() == 0L && !fileRule.isAllowedEmptyFile()) {
            LOGGER.log(
               Level.SEVERE,
               "Empty file is not allowed for the file rule {0} for the request URI {1} and the import url is {2}",
               new Object[]{item.getFieldName(), request.getRequestURI(), fileName}
            );
            throw new IAMSecurityException(
               "EMPTY_FILE_NOT_ALLOWED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), item.getFieldName()
            );
         } else {
            File uploadedFile = item.getStoreLocation();
            if (item.getSize() > 0L && uploadedFile != null) {
               ExecutionTimer cdTimer = ExecutionTimer.startInstance();
               String detectedContentType = getMimeType(request, uploadedFile, null);
               ZSEC_PERFORMANCE_ANOMALY.pushMimeDetection(request.getRequestURI(), fileName, detectedContentType, cdTimer);
               UploadedFileItem uploadedFileItem = new UploadedFileItem(
                  fileName, item.getSize(), uploadedFile, fieldName, contentType == null ? detectedContentType : contentType, detectedContentType, item
               );
               if (md != null) {
                  uploadedFileItem.setFileHash(getDigestString(md));
                  uploadedFileItem.setFileHashAlgorithm(hashAlgorithm);
               }

               if (headerFields != null) {
                  uploadedFileItem.setHeaderFields(headerFields);
               }

               return uploadedFileItem;
            } else {
               return null;
            }
         }
      } catch (Exception var19) {
         if (item != null) {
            item.delete();
         }

         throw var19;
      }
   }

   static long copy(
      InputStream pIn, byte[] pBuffer, long maxSizeInBytes, UploadFileRule uploadRule, DiskFileItem fileItem, SecurityRequestWrapper request, MessageDigest md
   ) throws IOException {
      OutputStream out = fileItem.getOutputStream();
      InputStream in = null;
      if (uploadRule.isEncryptedFile()) {
         ActionRule actionRule = request.getURLActionRule();
         SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
         if (actionRule != null
            && actionRule.isRequestPartialPayloadEncryptionEnabled()
            && filterProps.getSecurityProvider().isEnabledPayloadEncryption(request, fileItem.getFieldName())) {
            try {
               byte[] content = EncryptUtil.decrypt(pIn, getPayloadEncryptionKey(request));
               in = new ByteArrayInputStream(content);
            } catch (Exception var27) {
               LOGGER.log(
                  Level.SEVERE,
                  "Unable to decrypt the file content for the field : {0}, Error : {1}",
                  new Object[]{fileItem.getFieldName(), var27.getMessage()}
               );
               throw new IAMSecurityException("UNABLE_TO_DECRYPT");
            }
         } else {
            in = pIn;
         }
      } else {
         in = pIn;
      }

      long uploadedFilesSizeInBytes = request.getUploadedFilesSizeInBytes();

      try {
         long total = 0L;

         while (true) {
            int res = in.read(pBuffer);
            if (res == -1) {
               if (out != null) {
                  out.close();
                  out.flush();
                  out = null;
               }

               in.close();
               in = null;
               return total;
            }

            if (res > 0) {
               total += res;
               if (maxSizeInBytes > -1L && maxSizeInBytes < total) {
                  LOGGER.log(
                     Level.SEVERE, "Size of uploaded file is more than the allowed-file-size limit of \"{0}\" kb ", new Object[]{maxSizeInBytes / 1024L}
                  );
                  throw new IAMSecurityException(
                     "FILE_SIZE_MORE_THAN_ALLOWED_SIZE",
                     request.getRequestURI(),
                     request.getRemoteAddr(),
                     request.getHeader("Referer"),
                     null,
                     fileItem.getName(),
                     total,
                     uploadRule.getFieldName(),
                     uploadRule
                  );
               }

               if (out != null) {
                  out.write(pBuffer, 0, res);
                  uploadedFilesSizeInBytes += res;
                  if (md != null) {
                     md.update(pBuffer, 0, res);
                  }
               }
            }
         }
      } finally {
         if (in != null) {
            try {
               in.close();
            } catch (Throwable var26) {
               LOGGER.log(Level.FINEST, var26.getMessage());
            }
         }

         if (out != null) {
            try {
               out.close();
            } catch (Throwable var25) {
               LOGGER.log(Level.FINEST, var25.getMessage());
            }
         }

         request.setUploadedFilesSizeInBytes(uploadedFilesSizeInBytes);
      }
   }

   static InputStream decodeInputStream(String dataURIDatapart, String dataURIEncoding, SecurityRequestWrapper request) {
      if ("base64".equalsIgnoreCase(dataURIEncoding)) {
         return new ByteArrayInputStream(Base64.decodeBase64(dataURIDatapart));
      } else {
         LOGGER.log(Level.WARNING, "\n  Unsupported Encoding format: \"{0}\" ", new Object[]{dataURIEncoding});
         throw new IAMSecurityException("UNSUPPORTED_ENCODING_IN_DATAURI", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   public static HashMap<String, String> convertToMap(Element element) {
      NamedNodeMap attributes = element.getAttributes();
      if (attributes.getLength() <= 0) {
         return null;
      } else {
         HashMap<String, String> toReturn = new HashMap<>();

         for (int i = 0; i < attributes.getLength(); i++) {
            Node n = attributes.item(i);
            toReturn.put(n.getNodeName(), n.getNodeValue());
         }

         return toReturn;
      }
   }

   private static boolean isProxyRequestingHostMatched(String requestingHost) {
      List<String> proxyHostList = SecurityFilterProperties.getProxyHostList();
      if (proxyHostList == null) {
         return false;
      } else if (proxyHostList.contains(requestingHost)) {
         return true;
      } else {
         if (SecurityFilterProperties.proxyHostAddressList == null) {
            SecurityFilterProperties.proxyHostAddressList = new ArrayList<>();

            for (String proxyHost : proxyHostList) {
               SecurityFilterProperties.proxyHostAddressList.add(IPUtil.getIPAddress(proxyHost));
            }
         }

         return SecurityFilterProperties.proxyHostAddressList.contains(requestingHost);
      }
   }

   public static String escapeURLPath(String urlPath) {
      if (urlPath != null && !"".equalsIgnoreCase(urlPath)) {
         char[] res = new char[200];
         int rc = 0;

         for (int i = 0; i < urlPath.length(); i++) {
            char ch = urlPath.charAt(i);
            if (ch < 128 && !CHARACTERS_TO_ESCAPE.get(ch)) {
               res[rc++] = ch;
            } else {
               res[rc++] = '%';
               res[rc++] = CHAR_ARRAY[(ch & 240) >>> 4];
               res[rc++] = CHAR_ARRAY[ch & 15];
            }
         }

         return rc > urlPath.length() ? new String(res, 0, rc) : urlPath;
      } else {
         return urlPath;
      }
   }

   public static XSSUtil createXSSUtil(String xssPattern, String[] filePaths) throws Exception {
      SecurityFilterProperties secFilterProps = new SecurityFilterProperties();

      for (String filepath : filePaths) {
         RuleSetParser.initSecurityRules(secFilterProps, new File(filepath));
      }

      secFilterProps.initXSSUtils();
      return secFilterProps.getXSSUtil(xssPattern);
   }

   public static String getContextPath(HttpServletRequest request) {
      Object context = request.getAttribute("ZSEC_CONTEXT_PATH");
      if (context == null) {
         context = request.getAttribute("ZSEC_API_CONTEXT_PATH");
      }

      if (context != null) {
         return context.toString();
      } else {
         throw new NullPointerException("Request Context is null");
      }
   }

   public static boolean isMatches(String patterns, String input) {
      if (!isValid(patterns)) {
         return false;
      } else {
         String[] urls = patterns.split(",");

         for (String url : urls) {
            if (!url.isEmpty() && (url.equals("*") || input.equals(url) || matchPattern(input, url))) {
               return true;
            }
         }

         return false;
      }
   }

   public static boolean isValid(Object value) {
      return value != null && !value.equals("null") && !value.equals("");
   }

   public static boolean isNullObject(Object obj) {
      return obj == null;
   }

   public static boolean isEmpty(Object value) {
      return "".equals(value);
   }

   protected static boolean isCSPHeader(String headerName) {
      return headerName.equals("Content-Security-Policy") || headerName.equals("Content-Security-Policy-Report-Only");
   }

   public static String htmlEscape(String s) {
      if (s == null) {
         return null;
      } else {
         StringBuilder html = new StringBuilder(s.length() + 50);

         for (char c : s.toCharArray()) {
            switch (c) {
               case '"':
                  html.append("&quot;");
                  break;
               case '&':
                  html.append("&amp;");
                  break;
               case '\'':
                  html.append("&#39;");
                  break;
               case '<':
                  html.append("&lt;");
                  break;
               case '>':
                  html.append("&gt;");
                  break;
               default:
                  html.append(c);
            }
         }

         return html.toString();
      }
   }

   public static boolean isTrustedIP(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()
         ? SecurityFilterProperties.getInstance(request).getAuthenticationProvider().isTrustedIP(request)
         : SecurityFilterProperties.isTrustedIP(request.getRemoteAddr());
   }

   public static HttpServletRequest getCurrentRequest() {
      return CURRENT_REQUEST.get();
   }

   public static List<Object> getEventObjectList() {
      List<Object> events = ZSECEVENTS.get();
      if (events == null) {
         events = new ArrayList<>();
         ZSECEVENTS.set(events);
      }

      return events;
   }

   public static Map<String, String> getUnValidatedZipEntries() {
      Map<String, String> unValidatedZipEntries = UNVALIDATED_ZIP_ENTRIES.get();
      if (unValidatedZipEntries == null) {
         unValidatedZipEntries = new HashMap<>();
         UNVALIDATED_ZIP_ENTRIES.set(unValidatedZipEntries);
      }

      return unValidatedZipEntries;
   }

   protected static void resetUnValidatedZipEntries() {
      UNVALIDATED_ZIP_ENTRIES.set(null);
   }

   public static void setCurrentRequest(HttpServletRequest request) {
      CURRENT_REQUEST.set(request);
   }

   static HttpServletRequest getCurrentLogRequest() {
      return CURRENT_LOGREQUEST.get();
   }

   static void setCurrentLogRequest(HttpServletRequest request) {
      CURRENT_LOGREQUEST.set(request);
   }

   static void incrementThrowAllJSONErrorsCount() {
      THROWALLJSONERRORSCOUNT.set(getThrowAllJSONErrorsCount() + 1);
   }

   static int getThrowAllJSONErrorsCount() {
      return THROWALLJSONERRORSCOUNT.get();
   }

   static void resetThrowAllJSONErrorsCount() {
      THROWALLJSONERRORSCOUNT.set(0);
   }

   public static int getInt(String str) {
      if (isValid(str)) {
         try {
            return Integer.parseInt(str);
         } catch (NumberFormatException var2) {
            LOGGER.log(Level.WARNING, var2.getMessage());
         }
      }

      return -1;
   }

   public static double getDouble(String str) {
      if (isValid(str)) {
         try {
            return Double.parseDouble(str);
         } catch (NumberFormatException var2) {
            LOGGER.log(Level.WARNING, var2.getMessage());
         }
      }

      return -1.0;
   }

   public static long getLong(String str) {
      if (isValid(str)) {
         try {
            return Long.parseLong(str);
         } catch (NumberFormatException var2) {
            LOGGER.log(Level.WARNING, var2.getMessage());
         }
      }

      return -1L;
   }

   public static String getCookie(HttpServletRequest request, String name) {
      Cookie[] cookies = request.getCookies();
      String cookieValue = null;
      if (cookies != null) {
         for (Cookie cookie : cookies) {
            if (cookie.getName().equals(name)) {
               cookieValue = cookie.getValue();
               break;
            }
         }
      }

      return cookieValue;
   }

   public static Properties getElementProperties(Element elem) {
      Properties props = new Properties();

      try {
         NamedNodeMap nmap = elem.getAttributes();

         for (int i = 0; i < nmap.getLength(); i++) {
            String key = nmap.item(i).getNodeName();
            String value = nmap.item(i).getNodeValue();
            props.setProperty(key, value);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, var6.getMessage(), var6.getMessage());
      }

      return props;
   }

   public static String getDomain(String domain) {
      return getDomainWithSchemeAndPort(domain, false, false);
   }

   public static String getDomainWithPort(String domain) {
      return getDomainWithSchemeAndPort(domain, true, false);
   }

   static String getDomainWithSchemeAndPort(String completeURL, boolean isAppendPort, boolean isAppendScheme) {
      if (!isValid(completeURL)) {
         return null;
      } else {
         try {
            URI uriObj = new URI(completeURL);
            String domain = null;
            if (isValidScheme(uriObj.getScheme())) {
               domain = isAppendScheme ? uriObj.getScheme() + "://" + uriObj.getHost() : uriObj.getHost();
               if (isAppendPort && uriObj.getPort() != -1) {
                  domain = domain + ":" + Integer.toString(uriObj.getPort());
               }
            }

            return domain;
         } catch (URISyntaxException var5) {
            LOGGER.log(Level.WARNING, var5.getMessage());
            return null;
         }
      }
   }

   static boolean isValidScheme(String scheme) {
      return "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme);
   }

   public static byte[] BASE64_DECODE(String base64String) {
      return Base64.decodeBase64(base64String);
   }

   public static String BASE16_ENCODE(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static byte[] BASE16_DECODE(String b16str) {
      int len = b16str.length();
      byte[] out = new byte[len / 2];
      int j = 0;

      for (int i = 0; i < len; i += 2) {
         int c1 = INT(b16str.charAt(i));
         int c2 = INT(b16str.charAt(i + 1));
         int bt = c1 << 4 | c2;
         out[j++] = (byte)bt;
      }

      return out;
   }

   public static int INT(char c) {
      return Integer.decode("0x" + c);
   }

   public static String sign(HttpServletRequest request) throws Exception {
      return sign();
   }

   public static String sign(String webappName) throws Exception {
      return sign();
   }

   public static String sign() throws Exception {
      return sign("", SecurityUtil.SystemAuthType.ISC, SecurityFilterProperties.getSignatureGenerationAlgorithm());
   }

   public static String signByAlgorithm(String algorithm) throws Exception {
      return sign("", SecurityUtil.SystemAuthType.ISC, algorithm);
   }

   private static String sign(String data, SecurityUtil.SystemAuthType systemAuthType, String algorithm) throws Exception {
      PrivateKey privateKey = SecurityUtil.SystemAuthType.ISC == systemAuthType
         ? SecurityFilterProperties.getPrivateKey()
         : SecurityFilterProperties.getInterDCPrivateKey();
      if (privateKey == null) {
         if (SecurityFilterProperties.getServiceWebContexts().size() == 0) {
            LOGGER.log(Level.WARNING, "Security Filter is not initialized, so Private key for {0} communication is null", systemAuthType.value);
         } else {
            LOGGER.log(Level.WARNING, "Private key not cofigured for {0} communication: ", systemAuthType.value);
         }

         throw new IAMSecurityException("ISC_PRIVATE_KEY_NOT_CONFIGURED");
      } else if (SecurityFilterProperties.isEnabledJwtSystemAuthTokenGeneration()) {
         try {
            return WAFSystemAuthUtil.generateSystemAuthToken(
               SecurityFilterProperties.getServiceName(), null, data, Algorithm.valueOf(algorithm), SecurityUtil.SystemAuthType.INTERDC == systemAuthType
            );
         } catch (WAFAgentException var6) {
            String errorCode = ExceptionUtil.getIAMSecurityErrorCode(var6.getErrorCode());
            throw new IAMSecurityException(errorCode);
         }
      } else {
         return signOldFormat(data, systemAuthType, algorithm, privateKey);
      }
   }

   public static String generateSystemAuthToken(String remoteServiceName) {
      return generateSystemAuthToken(remoteServiceName, SecurityFilterProperties.getSignatureGenerationAlgorithm());
   }

   public static String generateSystemAuthToken(String remoteServiceName, String algorithm) {
      try {
         return WAFSystemAuthUtil.generateSystemAuthToken(SecurityFilterProperties.getServiceName(), remoteServiceName, "", Algorithm.valueOf(algorithm), false);
      } catch (WAFAgentException var4) {
         String errorCode = ExceptionUtil.getIAMSecurityErrorCode(var4.getErrorCode());
         throw new IAMSecurityException(errorCode);
      }
   }

   private static String signOldFormat(String data, SecurityUtil.SystemAuthType systemAuthType, String algorithm, PrivateKey privateKey) throws Exception {
      String currentTimeStr = String.valueOf(System.currentTimeMillis());
      String signStr = isValid(data) ? data + currentTimeStr : currentTimeStr;
      Signature sig = null;

      try {
         sig = Signature.getInstance(algorithm);
      } catch (Exception var10) {
         LOGGER.log(
            Level.SEVERE,
            " {0} signature is not supported for this service due to invalid algorithm. Algorithm ::: {1} ",
            new Object[]{systemAuthType.value, algorithm}
         );
         throw new IAMSecurityException("ISC_SIGNATURE_INVALID_ALGORITHM");
      }

      sig.initSign(privateKey);
      sig.update(signStr.getBytes());
      byte[] realSig = sig.sign();
      String sStr = BASE16_ENCODE(realSig);
      String serviceName = SecurityFilterProperties.getServiceName();
      if (!isValid(serviceName)) {
         LOGGER.log(
            Level.SEVERE,
            " {0} signature is not supported for this service due to Invalid Service name . Service Name ::: {1} ",
            new Object[]{systemAuthType.value, serviceName}
         );
         throw new IAMSecurityException("ISC_SIGNATURE_INVALID_SERVICE_NAME");
      } else {
         return SecurityUtil.SystemAuthType.ISC == systemAuthType
            ? getISCSignatureHash(serviceName, data, currentTimeStr, sStr)
            : getDCSignatureHash(serviceName, data, currentTimeStr, sStr);
      }
   }

   private static String getISCSignatureHash(String serviceName, String data, String currentTimeStr, String sStr) {
      return isValid(data) ? serviceName + "-" + data + "-" + currentTimeStr + "-" + sStr : serviceName + "-" + currentTimeStr + "-" + sStr;
   }

   private static String getDCSignatureHash(String serviceName, String data, String currentTimeStr, String sStr) {
      return isValid(data)
         ? SecurityFilterProperties.currentDCLocation + "." + serviceName + "-" + data + "-" + currentTimeStr + "-" + sStr
         : SecurityFilterProperties.currentDCLocation + "." + serviceName + "-" + currentTimeStr + "-" + sStr;
   }

   public static String getDCSignature() throws Exception {
      return sign("", SecurityUtil.SystemAuthType.INTERDC, SecurityFilterProperties.getSignatureGenerationAlgorithm());
   }

   public static String getDCSignatureByAlgorithm(String algorithm) throws Exception {
      return sign("", SecurityUtil.SystemAuthType.INTERDC, algorithm);
   }

   public static KeyFactory getKeyFactory() throws Exception {
      if (keyFactory == null) {
         keyFactory = KeyFactory.getInstance("RSA");
      }

      return keyFactory;
   }

   static String removeHtmlEntities(String inputParamValue) {
      return inverseClearTextPattern.matcher(inputParamValue).replaceAll(" ").trim();
   }

   public static Map<Object, String> getResponseStatus(String secException) {
      Map<Object, String> statusMap = new HashMap<>();
      if (secException.equals("URL_RULE_NOT_CONFIGURED") || secException.equals("UPLOAD_RULE_NOT_CONFIGURED")) {
         statusMap.put(404, "Not Found");
      } else if (secException.equals("NOT_AUTHENTICATED")
         || secException.equals("AUTHENTICATION_FAILED")
         || secException.equals("INVALID_OAUTHTOKEN")
         || secException.equals("INVALID_OAUTHSCOPE")) {
         statusMap.put(401, "Unauthorized");
      } else if (secException.equals("UNAUTHORISED")) {
         statusMap.put(403, "Forbidden");
      } else {
         statusMap.put(400, "Bad Request");
      }

      return statusMap;
   }

   public static List<String> getStringAsList(String roleStr, String delim) {
      if (roleStr == null) {
         return null;
      } else {
         delim = delim == null ? " " : delim;
         String[] rs = roleStr.split(delim);
         ArrayList<String> list = new ArrayList<>();

         for (String s : rs) {
            list.add(s.trim());
         }

         return list;
      }
   }

   public static void setCurrentWebapp(String currentWebApp) {
      currentWebAppName.set(currentWebApp);
   }

   public static String getCurrentWebApp() {
      return currentWebAppName.get();
   }

   public static ArrayList<String> getSecretParamList(SecurityRequestWrapper request) {
      Set<String> requestParams = request.getParameterMap().keySet();
      if (!requestParams.isEmpty()) {
         ArrayList<String> secretRequestParamsList = new ArrayList<>();
         ActionRule actionRule = request.getURLActionRule();
         boolean isActionRuleExist = actionRule != null;
         boolean partialMaskingEnabled = isActionRuleExist && actionRule.getPartialMaskingParamRules() != null;
         Map<String, String[]> partiallyMaskedParamMap = null;
         if (partialMaskingEnabled) {
            partiallyMaskedParamMap = new HashMap<>();
         }

         SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);

         for (String requestParam : requestParams) {
            ParameterRule partialMaskingParamRule = null;
            if (partialMaskingEnabled && (partialMaskingParamRule = actionRule.getPartialMaskingParamRule(requestParam)) != null) {
               String[] paramValues = request.getParameterValuesForLogging(requestParam);
               if (paramValues != null) {
                  int length = paramValues.length;
                  String[] partiallyMaskedValues = new String[length];

                  for (int i = 0; i < length; i++) {
                     partiallyMaskedValues[i] = MaskUtil.getPartiallyMaskedValue(paramValues[i], partialMaskingParamRule);
                  }

                  partiallyMaskedParamMap.put(requestParam, partiallyMaskedValues);
               }
            } else if (SecurityRequestWrapper.getDefaultSecretParameters().contains(requestParam)
               || isActionRuleExist && isURLSecretParam(requestParam, actionRule, filterConfig)) {
               secretRequestParamsList.add(requestParam);
            }
         }

         if (partiallyMaskedParamMap != null && partiallyMaskedParamMap.size() > 0) {
            request.setAttribute("ZSEC_ACCESS_LOG_PARTIALLY_MASKED_PARAM_MAP", partiallyMaskedParamMap);
         }

         return secretRequestParamsList.isEmpty() ? null : secretRequestParamsList;
      } else {
         return null;
      }
   }

   private static boolean isURLSecretParam(String paramName, ActionRule actionRule, SecurityFilterProperties filterConfig) {
      if (!isOperationParamOrHipDigestParam(paramName, actionRule)) {
         if (actionRule.getSecretParameters().contains(paramName)) {
            return true;
         }

         if (!actionRule.getSecretParamNameRegexRules().isEmpty()
            && !SecurityRequestWrapper.getDefaultParameters().containsKey(paramName)
            && !actionRule.getParamRuleMap().containsKey(paramName)) {
            for (ParameterRule paramRule : actionRule.getSecretParamNameRegexRules()) {
               if (matchPattern(paramName, paramRule.getParamName(), filterConfig)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   static boolean isOperationParamOrHipDigestParam(String paramName, ActionRule actionRule) {
      return paramName.equals(actionRule.getOperationParam()) || actionRule.skipHipDigestParamFromExtraParamValidation && paramName.length() == 128;
   }

   static boolean isPayloadEncryptionParam(String paramName, SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper securedRequest) {
      return isRequestPayloadEncryptionEnabled(securityFilterConfig)
         && securedRequest.isMultipartRequest()
         && securedRequest.getParameterForValidation("Waf-Encryption-Key") != null
         && ZSecConstants.WAF_ENCRYPTION_MULTIPART_PARAMS.contains(paramName);
   }

   public static String getOldCSRFCookieName(HttpServletRequest request) {
      return SecurityFilter.getCSRFCookieName(request) + "ocrmai";
   }

   static String getIAMAuthenticatedCookie(HttpServletRequest request) {
      String statelessCookie = getIAMStatelessCookie(request);
      if (isValid(statelessCookie)) {
         ((SecurityRequestWrapper)request).isAuthenticatedViaStatelessCookie = true;
         return statelessCookie;
      } else {
         return getIAMCookie(request);
      }
   }

   public static String getIAMCookie(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()
         ? SecurityFilterProperties.getInstance(request).getAuthenticationProvider().GET_IAM_COOKIE(request)
         : null;
   }

   static String getIAMStatelessCookie(HttpServletRequest request) {
      return SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()
         ? SecurityFilterProperties.getInstance(request).getAuthenticationProvider().GET_IAM_STATELESS_COOKIE(request)
         : null;
   }

   public static String encrypt(HttpServletRequest request, String password, String salt, String algorithm) {
      return SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()
         ? SecurityFilterProperties.getInstance(request).getAuthenticationProvider().encrypt(password, salt, algorithm)
         : null;
   }

   public static String generateAuthCSRFToken(HttpServletRequest request, HttpServletResponse response) {
      String ticket = getIAMAuthenticatedCookie(request);
      if (isValid(ticket) && SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()) {
         long userRegisteredTime = -1L;

         try {
            userRegisteredTime = SecurityFilterProperties.getInstance(request).getAuthenticationProvider().getUserRegisteredTime(ticket, request, response);
         } catch (IAMSecurityException var6) {
            return null;
         }

         if (userRegisteredTime != -1L) {
            return getCSRFHashValue(request, ticket, userRegisteredTime);
         }
      }

      return null;
   }

   static void setUnauthCSRFIfAuthCSRFCookieFails(HttpServletRequest request, HttpServletResponse response) {
      String ticket = getIAMAuthenticatedCookie(request);
      if (isValid(ticket) && SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()) {
         long userRegisteredTime = -1L;

         try {
            userRegisteredTime = SecurityFilterProperties.getInstance(request).getAuthenticationProvider().getUserRegisteredTime(ticket, request, response);
         } catch (IAMSecurityException var6) {
            if ("INVALID_TICKET".equals(var6.getErrorCode())) {
               LOGGER.log(Level.SEVERE, "Invalid user ticket - Ticket expired case so setting unauth csrf cookie");
               setCSRFCookie(request, response, null);
               return;
            }

            LOGGER.log(Level.SEVERE, "Error while fetching ticket user, Error : {0}", var6.getMessage());
         }

         if (userRegisteredTime != -1L) {
            String authCSRFCookieValue = getCSRFHashValue(request, ticket, userRegisteredTime);
            setAuthCSRFCookieValue(request, response, authCSRFCookieValue);
         }
      }
   }

   public static void setAuthCSRFCookieValue(HttpServletRequest request, HttpServletResponse response) {
      setAuthCSRFCookieValue(request, response, generateAuthCSRFToken(request, response));
   }

   private static void setAuthCSRFCookieValue(HttpServletRequest request, HttpServletResponse response, String csrfCookieValue) {
      if (csrfCookieValue != null) {
         setAuthCSRFTokenToCookie(request, response, csrfCookieValue);
         addAuthCSRFTokenToMap(csrfCookieValue, getIAMAuthenticatedCookie(request), request.getServerName());
      } else {
         LOGGER.log(Level.SEVERE, "INVALID TICKET");
      }
   }

   public static void setAuthCSRFTokenToCookie(HttpServletRequest request, HttpServletResponse response, String csrfCookieValue) {
      if (isValid(csrfCookieValue)) {
         setCSRFCookie(request, response, csrfCookieValue);
      }
   }

   public static String getCSRFHashValue(HttpServletRequest request, String ticket, long userRegisteredTime) {
      String serviceDomain = request.getServerName();
      return encrypt(request, ticket + ":" + serviceDomain, String.valueOf(userRegisteredTime), "SHA512");
   }

   static boolean isValidCurrentCSRFCookie(HttpServletRequest request, HttpServletResponse response, String paramValue, String ticket) {
      if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled() && paramValue.length() != 128) {
         return true;
      } else if (ticket == null && paramValue.length() != 128) {
         LOGGER.log(Level.WARNING, "CSRF Hacking attempt. PARAM LESS THAN 128. Param Value : {0}", MaskUtil.getCSRFMaskedValue(paramValue));
         return false;
      } else {
         String ticketInMap = getTicketFromCSRFTokenMap(paramValue, request.getServerName());
         if (ticketInMap != null) {
            if (ticket.equals(ticketInMap)) {
               return true;
            } else {
               LOGGER.log(Level.WARNING, "CSRF Hacking attempt. MAP TICKET MISMATCH . Param Value : {0}", MaskUtil.getCSRFMaskedValue(paramValue));
               String hash = generateAuthCSRFToken(request, response);
               resetAuthCSRFCookie(request, response, paramValue, hash, ticket);
               return false;
            }
         } else {
            String hash = generateAuthCSRFToken(request, response);
            if (paramValue.equals(hash)) {
               addAuthCSRFTokenToMap(hash, ticket, request.getServerName());
               return true;
            } else {
               resetAuthCSRFCookie(request, response, paramValue, hash, ticket);
               LOGGER.log(
                  Level.WARNING,
                  "CSRF Hacking attempt. HASH PARAM MISMATCH Hash : {0} , Param Value : {1}",
                  new Object[]{MaskUtil.getCSRFMaskedValue(hash), MaskUtil.getCSRFMaskedValue(paramValue)}
               );
               return false;
            }
         }
      }
   }

   private static void resetAuthCSRFCookie(HttpServletRequest request, HttpServletResponse response, String paramValue, String hash, String ticket) {
      String serverName = request.getServerName();
      String ticketInMap = getTicketFromCSRFTokenMap(paramValue, serverName);
      if (ticketInMap != null) {
         removeAuthCSRFTokenFromMap(paramValue, serverName);
      }

      if (response != null) {
         if (hash != null) {
            setAuthCSRFTokenToCookie(request, response, hash);
            addAuthCSRFTokenToMap(hash, ticket, serverName);
         } else {
            LOGGER.log(Level.SEVERE, "INVALID_USER_TICKET - Expired ticket or User does not exist case");
         }
      }
   }

   static void addAuthCSRFTokenToMap(String csrfToken, String ticket, String serverName) {
      CSRFTOKENTOTICKETMAP.put(serverName + "-" + csrfToken, ticket);
   }

   static void removeAuthCSRFTokenFromMap(String csrfToken, String serverName) {
      CSRFTOKENTOTICKETMAP.remove(serverName + "-" + csrfToken);
   }

   static String getTicketFromCSRFTokenMap(String csrfParamValue, String serverName) {
      return CSRFTOKENTOTICKETMAP.get(serverName + "-" + csrfParamValue);
   }

   public static boolean matchPattern(String value, String regexName, SecurityRequestWrapper request) {
      return matchPattern(value, regexName, SecurityFilterProperties.getInstance(request));
   }

   public static boolean matchPattern(String value, String regexName, String webContext) {
      return matchPattern(value, regexName, SecurityFilterProperties.getInstance(webContext));
   }

   static boolean matchPattern(String value, String regexName, SecurityFilterProperties filterConfig) {
      RegexRule regexRule = filterConfig.getRegexRule(regexName);
      if (regexRule == null) {
         LOGGER.log(Level.SEVERE, "Pattern is not defined for the regex : {0} ", new Object[]{regexName});
         throw new IAMSecurityException("PATTERN_NOT_DEFINED");
      } else {
         return matchPattern(value, regexRule);
      }
   }

   static boolean matchPattern(String value, RegexRule regexRule) {
      return matchPattern(value, regexRule.getPattern(), regexRule.getTimeOut(), regexRule.getIterationCount());
   }

   public static boolean matchPattern(String value, Pattern regexPattern) {
      return matchPattern(value, regexPattern, -1, -1);
   }

   public static boolean matchPattern(String value, String regexPattern) {
      return matchPattern(value, Pattern.compile(regexPattern));
   }

   public static boolean matchPattern(String value, Pattern regexPattern, int timeoutInMillis, int maxIterationCount) {
      return matchPattern(value, regexPattern, timeoutInMillis, maxIterationCount, false);
   }

   public static boolean matchPattern(String value, Pattern regexPattern, int timeoutInMillis, int maxIterationCount, boolean isSensitive) {
      int timeOutInMillis = timeoutInMillis > 0 ? timeoutInMillis : SecurityFilterProperties.getPatternMatcherTimeoutInMillis();
      int iterationCount = maxIterationCount > 0 ? maxIterationCount : SecurityFilterProperties.getPatternMatcherMaxIterationCount();
      PatternMatcherWrapper wrappedMatcher = new PatternMatcherWrapper(regexPattern, timeOutInMillis, iterationCount);
      wrappedMatcher.sensitiveValue(isSensitive);
      wrappedMatcher.setMode(SecurityFilterProperties.getPatternMatcherMode());
      wrappedMatcher.triggerEvent(30000);
      return wrappedMatcher.matches(value);
   }

   /** @deprecated */
   public static DocumentBuilder getDocumentBuilderFromThreadLocal() {
      return getDocumentBuilder(false);
   }

   public static DocumentBuilder getDocumentBuilder() {
      return getDocumentBuilder(false);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion) {
      return getDocumentBuilder(allowInlineEntityExpansion, false);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity) {
      Properties dbfFeatures = null;
      if (!allowExternalEntity) {
         dbfFeatures = new Properties();
         dbfFeatures.put("http://xml.org/sax/features/external-general-entities", false);
         dbfFeatures.put("http://xml.org/sax/features/external-parameter-entities", false);
      }

      return getDocumentBuilder(allowInlineEntityExpansion, allowExternalEntity, dbfFeatures);
   }

   public static DocumentBuilder getDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity, Properties dbfFeatures) {
      try {
         if (DOCUMENT_BUILDER.get() == null) {
            DocumentBuilder builder = createDocumentBuilder(allowInlineEntityExpansion, allowExternalEntity, dbfFeatures);
            DOCUMENT_BUILDER.set(builder);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.WARNING, null, var4);
      }

      return DOCUMENT_BUILDER.get();
   }

   public static DocumentBuilder createDocumentBuilder(boolean allowInlineEntityExpansion, boolean allowExternalEntity, Properties dbfFeatures) {
      try {
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         int inlineEntityExpansionCount = 0;
         if (allowInlineEntityExpansion) {
            inlineEntityExpansionCount = 1000;
         }

         SecurityManager manager = new SecurityManager();
         manager.setEntityExpansionLimit(inlineEntityExpansionCount);
         factory.setAttribute("http://apache.org/xml/properties/security-manager", manager);
         if (dbfFeatures != null) {
            for (Object featureName : dbfFeatures.keySet()) {
               String name = featureName.toString();
               String val = dbfFeatures.get(name).toString();
               boolean value = Boolean.parseBoolean(val);
               factory.setFeature(name, value);
            }
         }

         DocumentBuilder builder = factory.newDocumentBuilder();
         if (!allowExternalEntity) {
            builder.setEntityResolver(new DummyEntityResolver());
         }

         return builder;
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, null, var11);
         return null;
      }
   }

   public static XMLReader getSAXXMLReader() {
      return getSAXXMLReader(false, false);
   }

   public static XMLReader getSAXXMLReader(boolean allowInlineEntityExpansion, boolean allowExternalEntity) {
      Properties features = null;
      if (!allowExternalEntity) {
         features = new Properties();
         features.put("http://xml.org/sax/features/external-general-entities", false);
         features.put("http://xml.org/sax/features/external-parameter-entities", false);
      }

      return getSAXXMLReader(allowInlineEntityExpansion, allowExternalEntity, features);
   }

   public static XMLReader getSAXXMLReader(boolean allowInlineEntityExpansion, boolean allowExternalEntity, Properties xmlFeatures) {
      try {
         if (XML_READER.get() == null) {
            XMLReader reader = SAXParserFactory.newInstance().newSAXParser().getXMLReader();
            int inlineEntityExpansionCount = 0;
            if (allowInlineEntityExpansion) {
               inlineEntityExpansionCount = 1000;
            }

            SecurityManager manager = new SecurityManager();
            manager.setEntityExpansionLimit(inlineEntityExpansionCount);
            reader.setProperty("http://apache.org/xml/properties/security-manager", manager);
            if (xmlFeatures != null) {
               for (Object featureName : xmlFeatures.keySet()) {
                  String name = featureName.toString();
                  String val = xmlFeatures.get(name).toString();
                  boolean value = Boolean.parseBoolean(val);
                  reader.setFeature(name, value);
               }
            }

            if (!allowExternalEntity) {
               reader.setEntityResolver(new DummyEntityResolver());
            }

            XML_READER.set(reader);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, null, var11);
      }

      return XML_READER.get();
   }

   public static TransformerFactory getTransformerFactoryFromThreadLocal() {
      if (TRANSFORMER_FACTORY.get() == null) {
         TRANSFORMER_FACTORY.set(createTransformerFactory(false));
      }

      return TRANSFORMER_FACTORY.get();
   }

   public static TransformerFactory createTransformerFactory(boolean allowExternalStyleSheet) {
      TransformerFactory tFactory = TransformerFactory.newInstance();
      if (!allowExternalStyleSheet) {
         tFactory.setURIResolver(new URIResolver() {
            @Override
            public Source resolve(String href, String base) throws TransformerException {
               return new StreamSource(new StringReader("<xsl:stylesheet version=\"1.0\" xmlns:xsl=\"http://www.w3.org/1999/XSL/Transform\"/>"));
            }
         });
      }

      return tFactory;
   }

   public static Transformer getXMLTransformer(InputSource xslInputSource) {
      return getXMLTransformer(false, false, false, xslInputSource);
   }

   public static Transformer getXMLTransformer(
      boolean allowInlineEntityExpansion, boolean allowExternalEntity, boolean allowExternalStyleSheet, InputSource xslInputSource
   ) {
      try {
         XMLReader xmlReader = getSAXXMLReader(allowInlineEntityExpansion, allowExternalEntity);
         return createTransformerFactory(allowExternalStyleSheet).newTransformer(new SAXSource(xmlReader, xslInputSource));
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, null, var5);
         return null;
      }
   }

   public static SchemaFactory getXMLSchemaFactoryFromThreadLocal() {
      if (SCHEMAFACTORY.get() == null) {
         SchemaFactory schemaFactory = createXMLSchemaFactory(false, false);
         SCHEMAFACTORY.set(schemaFactory);
      }

      return SCHEMAFACTORY.get();
   }

   public static SchemaFactory createXMLSchemaFactory(boolean allowInlineEntityExpansion, boolean allowExternalEntity) {
      try {
         SchemaFactory schemaFactory = SchemaFactory.newInstance(
            "http://www.w3.org/2001/XMLSchema", "org.apache.xerces.jaxp.validation.XMLSchemaFactory", Thread.currentThread().getContextClassLoader()
         );
         disableEntityInSchemaFactory(schemaFactory, allowInlineEntityExpansion, allowExternalEntity);
         return schemaFactory;
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, null, var3);
         return null;
      }
   }

   private static void disableEntityInSchemaFactory(SchemaFactory schemaFactory, boolean allowInlineEntityExpansion, boolean allowExternalEntity) throws Exception {
      int inlineEntityExpansionCount = 0;
      if (allowInlineEntityExpansion) {
         inlineEntityExpansionCount = 1000;
      }

      SecurityManager manager = new SecurityManager();
      manager.setEntityExpansionLimit(inlineEntityExpansionCount);
      schemaFactory.setProperty("http://apache.org/xml/properties/security-manager", manager);
      if (!allowExternalEntity) {
         schemaFactory.setResourceResolver(new DummyResourceResolver());
      }
   }

   static SchemaFactory createXMLSchemaFactory() {
      return createXMLSchemaFactory(false, true);
   }

   static SchemaFactory createXMLSchema11Factory(boolean ctaFullXpathChecking) {
      try {
         SchemaFactory schemaFactory = SchemaFactory.newInstance(
            Constants.W3C_XML_SCHEMA11_NS_URI, "org.apache.xerces.jaxp.validation.XMLSchema11Factory", Thread.currentThread().getContextClassLoader()
         );
         if (ctaFullXpathChecking) {
            schemaFactory.setFeature("http://apache.org/xml/features/validation/cta-full-xpath-checking", true);
         }

         disableEntityInSchemaFactory(schemaFactory, true, false);
         return schemaFactory;
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
         return null;
      }
   }

   public static Document parseXMLContent(String xmlContent) throws SAXException, IOException {
      Document document = null;
      InputStream stream = new ByteArrayInputStream(xmlContent.getBytes("UTF-8"));
      return getDocumentBuilder().parse(stream);
   }

   public static void cleanUpThreadLocals() {
      cleanUpCommonThreadLocals();
      if (CURRENT_LOGREQUEST.get() != null) {
         CURRENT_LOGREQUEST.remove();
      }
   }

   private static void cleanUpCommonThreadLocals() {
      ZSecThreadLocalRegistry.resetThreadLocals();
      if (DoSController.URL_ACCESSINFO_LIST.get() != null) {
         DoSController.URL_ACCESSINFO_LIST.remove();
      }

      if (DoSController.DYNAMIC_THROTTLES_RULE_MAP.get() != null) {
         DoSController.DYNAMIC_THROTTLES_RULE_MAP.remove();
      }

      if (XSSUtil.currentXSSVars.get() != null) {
         XSSUtil.currentXSSVars.remove();
      }

      if (DoSController.LIVE_WINDOW_LIST_THREAD_LOCAL.get() != null) {
         DoSController.LIVE_WINDOW_LIST_THREAD_LOCAL.remove();
      }
   }

   public static boolean isBrowserCookiesDisabled() {
      HttpServletRequest request = getCurrentRequest();
      if (request != null) {
         Cookie[] cookies = request.getCookies();
         if (cookies == null || cookies.length == 0) {
            LOGGER.log(Level.WARNING, "Browser cookies are disabled. Cookies : {0}", cookies);
            return true;
         }
      } else {
         LOGGER.log(Level.WARNING, "*** Request is not passed via Security Filter ***", request);
      }

      return false;
   }

   public static String getSecurityConfigurationDir() {
      if (confDirPath == null) {
         updateConfDirPathFromClassLoaderPath();
      }

      return confDirPath;
   }

   private static void updateConfDirPathFromClassLoaderPath() {
      String resourceName = SecurityUtil.class.getName().replaceAll("\\.", "/") + ".class";
      String classLoaderPath = Thread.currentThread().getContextClassLoader().getResource(resourceName).getPath();
      classLoaderPath = classLoaderPath.substring(5, classLoaderPath.indexOf("!"));
      String libPath = classLoaderPath.substring(0, classLoaderPath.lastIndexOf("/"));
      libPath = parseUtilDecoder(libPath, "UTF-8");
      String serverHomePath = libPath.substring(0, libPath.lastIndexOf("/lib"));
      confDirPath = serverHomePath + File.separator + "conf";
   }

   public static void validateRequest(HttpServletRequest request) throws IOException {
      validateRequest(request, null);
   }

   public static void validateRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
      if (!(request instanceof APIRequestWrapper)) {
         LOGGER.log(Level.WARNING, "The Request object should be APIRequestWrapper for Input Validation via API :{0}", request.getClass());
      }

      try {
         SecurityRequestWrapper secureRequest = null;
         if (isRequestPayloadEncryptionEnabled(SecurityFilterProperties.getInstance(request)) && isPayloadEncryptionHeaderExist(request)) {
            secureRequest = new SecurityRequestDecryptionWrapper(request, SecurityFilterProperties.getInstance(request));
         } else {
            secureRequest = SecurityRequestWrapper.getRequestWrapperInstance(request);
         }

         secureRequest.isAPIRequestValidation = true;
         setCurrentRequest(secureRequest);
         request.setAttribute(SecurityRequestWrapper.class.getName(), secureRequest);
         if (response == null) {
            response = new APIResponseWrapper();
            secureRequest.skipHeaderValidationAPIMode = true;
         }

         SecurityResponseWrapper secureResponse = new SecurityResponseWrapper(response);
         String value = request.getParameter("zoho-inputstream");
         if (request instanceof APIRequestWrapper) {
            APIRequestWrapper apiRequest = (APIRequestWrapper)request;
            if (apiRequest.hasInputStream() && isFormURLEncodedRequest(apiRequest)) {
               throw new UnsupportedOperationException(
                  "\"application/x-www-form-urlencoded\" content type based validation is not supported in APIRequest validation"
               );
            }
         }

         secureRequest = URLRule.validateURLRule(request, secureRequest, secureResponse, value);
         ActionRule rule = secureRequest.getURLActionRule();
         if (rule != null) {
            if (rule.isISCSystemAuthRequired() || rule.isDCSystemAuthRequired()) {
               rule.checkForSystemAuthentication(secureRequest);
            }

            secureResponse.setDynamicHeaders(
               secureRequest, rule.getResponseHeaderRules(), SecurityFilterProperties.getInstance(secureRequest), secureRequest.skipHeaderValidationAPIMode
            );
            DoSController.controlDoS(secureRequest, null, rule);
         }
      } finally {
         ZSecSinglePointLoggerImplProvider.pushEvents();
         cleanUpCommonThreadLocals();
      }
   }

   static String getDCSignatureFromRequest(HttpServletRequest request) {
      return getSignatureValueFromHeader(request);
   }

   public static String getRequestURI(HttpServletRequest request) {
      String uri = request.getRequestURI();
      String contextPath = request.getContextPath();
      if (contextPath != null && !contextPath.isEmpty()) {
         uri = uri.substring(contextPath.length());
      }

      return uri;
   }

   static String getRequestMethodForActionRuleLookup(HttpServletRequest request) {
      String overrideMethod = getHttpOverrideMethod(request);
      if (overrideMethod != null) {
         return overrideMethod;
      } else {
         String requestMethod = StringUtil.toUpperCase(request.getMethod());
         String requestMethodInHeader = null;
         if ("OPTIONS".equals(requestMethod) && (requestMethodInHeader = request.getHeader("access-control-request-method")) != null) {
            request.setAttribute("CORS_REQUEST_TYPE", SecurityFilterProperties.CORS_REQUEST_TYPE.PREFLIGHT);
            return StringUtil.toUpperCase(requestMethodInHeader);
         } else {
            return requestMethod;
         }
      }
   }

   public static String getRequestMethod(HttpServletRequest request) {
      String overrideMethod = getHttpOverrideMethod(request);
      return overrideMethod != null ? overrideMethod : StringUtil.toUpperCase(request.getMethod());
   }

   static String getHttpOverrideMethod(HttpServletRequest request) {
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      String requestMethod = request.getMethod();
      String requestMethodInHeader = null;
      if (filterConfig.isEnableXHTTPMethodOverrideOption()
         && "post".equalsIgnoreCase(requestMethod)
         && (requestMethodInHeader = request.getHeader("x-http-method-override")) != null) {
         requestMethodInHeader = StringUtil.toUpperCase(requestMethodInHeader);
         if (HTTP_OVERRIDE_METHODS.contains(requestMethodInHeader)) {
            return requestMethodInHeader;
         }
      }

      return null;
   }

   static void addToLabelMap(HashMap<String, String> labelMap, String labelStr, ParameterRule parameterRule) {
      String[] labelKeyValuePair = labelStr.split(",");

      for (int i = 0; i < labelKeyValuePair.length; i++) {
         String[] errorMessage = labelKeyValuePair[i].split(":");
         if (errorMessage.length > 1) {
            if (parameterRule != null) {
               errorMessage[1] = parameterRule.substituteAttributeInLabelMsg(errorMessage[1]);
            }

            labelMap.put(errorMessage[0].trim(), errorMessage[1]);
         } else {
            labelMap.put("ZSEC_DEFAULT_LABEL", errorMessage[0]);
         }
      }
   }

   public static String getMimeType(SecurityRequestWrapper request, File file, String fileName) throws IOException {
      String contentType = null;
      SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(request);
      String contentTypeDetection = securityFilterProperties.getContentTypeDetectOption();
      String fileNameUsedForMimeTypeDetection = securityFilterProperties.isTikaFileContentAndNameBasedDetectionEnabled() ? fileName : null;
      if ("tika".equalsIgnoreCase(contentTypeDetection)) {
         contentType = getMimeTypeUsingTika(file, fileNameUsedForMimeTypeDetection);
      } else {
         registerMimeDetector();
         Collection collection = MimeUtil.getMimeTypes(file);
         Iterator iter = collection.iterator();
         if (iter.hasNext()) {
            contentType = iter.next().toString();
         }

         if ("mimeutilwithtika".equalsIgnoreCase(contentTypeDetection) && "application/x-unknown-mime-type".equals(contentType)) {
            contentType = getMimeTypeUsingTika(file, fileNameUsedForMimeTypeDetection);
         }
      }

      return contentType;
   }

   private static synchronized void registerMimeDetector() {
      if (!isMimeDetectorRegistered) {
         MimeUtil.registerMimeDetector("eu.medsea.mimeutil.detector.MagicMimeMimeDetector");
         isMimeDetectorRegistered = true;
      }
   }

   public static String getMimeTypeUsingTika(File file, String fileName) throws IOException {
      InputStream inputStream = null;

      String var3;
      try {
         inputStream = new BufferedInputStream(new FileInputStream(file));
         var3 = getMimeTypeUsingTika(inputStream, fileName);
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }
      }

      return var3;
   }

   public static String getMimeTypeUsingTika(InputStream bufIS, String fileName) throws IOException {
      String mimeType = TikaUtil.getTikaInstance().detect(bufIS, fileName);
      if (mimeType != null && mimeType.contains("x-tika")) {
         mimeType = mimeType.replace("x-tika", "x");
      }

      return mimeType;
   }

   public static void validateFileViaApi(UploadFileRule uploadFileRule, File fileViaApi, String fileName, String contextPath) throws IOException {
      validateFileViaApiAndReturnResult(uploadFileRule, fileViaApi, fileName, contextPath);
   }

   public static List<FileScanResult> validateFileViaApiAndReturnResult(UploadFileRule uploadFileRule, File fileViaApi, String fileName, String contextPath) throws IOException {
      List<FileScanResult> result = new ArrayList<>();
      validateFile(uploadFileRule, fileViaApi, fileName, contextPath, result);
      return result;
   }

   private static void validateFile(UploadFileRule uploadFileRule, File fileViaApi, String fileName, String contextPath, List<FileScanResult> result) throws IOException {
      if (uploadFileRule == null || fileViaApi == null || !isValid(contextPath)) {
         throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
      } else if (!fileViaApi.exists()) {
         LOGGER.log(Level.SEVERE, "File \"{0}\" Not found at \"{1}\" ", new Object[]{fileViaApi.getName(), fileViaApi.getAbsolutePath()});
         throw new IAMSecurityException("FILE_NOT_FOUND");
      } else {
         long fileSize = fileViaApi.length();
         if (uploadFileRule.getMaxSizeInKB() > -1L && fileSize / 1024L > uploadFileRule.getMaxSizeInKB()) {
            LOGGER.log(
               Level.SEVERE, "File Size {0} Kb is more that the allowed size limit of {1} Kb", new Object[]{fileSize / 1024L, uploadFileRule.getMaxSizeInKB()}
            );
            throw new IAMSecurityException("FILE_SIZE_MORE_THAN_ALLOWED_SIZE");
         } else {
            ParameterRule fileNameRule = uploadFileRule.getFileNameRule();
            if (fileNameRule == null) {
               String fileNameRegex = uploadFileRule.isImportURL() ? "url" : "filename";
               fileNameRule = new ParameterRule(uploadFileRule.getFieldName(), fileNameRegex);
            } else if (fileNameRule.getAllowedValueRegex() == null || fileNameRule.getAllowedValueRegex().length() == 0) {
               LOGGER.log(Level.SEVERE, "Incorrect configuration: 'REGEX' is mandatory for filename rule :\n{0}", new Object[]{fileNameRule.toString()});
               throw new IAMSecurityException("INVALID_CONFIGURATION", uploadFileRule.getFieldName(), fileNameRule);
            }

            SecurityFilterProperties filterProps = SecurityFilterProperties.FILTER_INSTANCES.get(contextPath);
            fileName = validateFileName(uploadFileRule.getFieldName(), fileName, fileNameRule, filterProps);
            uploadFileRule.validateFile(
               filterProps, "API_CALL", null, fileViaApi, getMimeTypeUsingTika(fileViaApi, fileName), fileSize, fileViaApi.getName(), result
            );
         }
      }
   }

   private static String validateFileName(String fieldName, String fileName, ParameterRule fileNameRule, SecurityFilterProperties filterProps) {
      if (fileNameRule.getMinLength() > fileName.length()) {
         LOGGER.log(
            Level.SEVERE, "The filename length is less than the minimum length configured in the file rule :\n{0}", new Object[]{fileNameRule.toString()}
         );
         throw new IAMSecurityException("LESS_THAN_MIN_LENGTH", fieldName, fileNameRule);
      } else if (fileNameRule.getMaxLength() != -1 && fileNameRule.getMaxLength() < fileName.length()) {
         LOGGER.log(
            Level.SEVERE, "The filename length is greater than the maximum length configured in the file rule :\n{0}", new Object[]{fileNameRule.toString()}
         );
         throw new IAMSecurityException("MORE_THAN_MAX_LENGTH", fieldName, fileNameRule);
      } else {
         RegexRule regexRule = filterProps.getRegexRule(fileNameRule.getAllowedValueRegex());
         if (regexRule != null
            && matchPattern(
               fileName,
               regexRule.getPattern(),
               regexRule.getTimeOut(),
               regexRule.getIterationCount(),
               MaskUtil.isSecretComponent(fieldName, filterProps, fileNameRule)
            )) {
            return fileName;
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Incorrect value for the field \"{0}\". The value is  \"{1}\" and loaded regex : {2} and file rule is :\n{3}",
               new Object[]{
                  fieldName,
                  fileNameRule.getParameterValueForLogging(fileName, fieldName),
                  regexRule != null ? regexRule.getValue() : null,
                  fileNameRule.toString()
               }
            );
            throw new IAMSecurityException("PATTERN_NOT_MATCHED", fieldName, fileNameRule);
         }
      }
   }

   public static void initSecurityConfiguration(String[] securityFiles, String contextName) throws Exception {
      SecurityFilterProperties filterConfig = new SecurityFilterProperties();

      for (String file : securityFiles) {
         try {
            File securityXMLFile = new File(file);
            if ("security-development.xml".equals(securityXMLFile.getName())) {
               throw new RuntimeException(
                  "The file 'security-development.xml' shouldn't exist in '/WEB-INF' directory. It will be loaded automatically from the 'conf' directory when the 'development.mode' is true. "
               );
            }

            if ("zsec-events.xml".equals(securityXMLFile.getName())) {
               if (securityXMLFile.exists()) {
                  try {
                     LOGGER.log(
                        Level.INFO,
                        "EventFramework -  custom configuration file \"{0}\" loaded from conf directory :: {1}",
                        new Object[]{"zsec-events.xml", securityXMLFile.getPath()}
                     );
                     EventDataProcessor.init(securityXMLFile);
                  } catch (Exception var9) {
                     throw new RuntimeException("Exception occured while loading eventFramework custom configuration " + var9.getMessage());
                  }
               }
            } else {
               RuleSetParser.initSecurityRules(filterConfig, securityXMLFile);
            }
         } catch (Exception var10) {
            LOGGER.log(Level.SEVERE, "Invalid Security configuation - : {0} ", (Throwable)var10);
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }
      }

      filterConfig.loadAuthProviderClass();
      filterConfig.initAccountsandInlineSecurityRules();
      filterConfig.loadRunTimeCacheConfigurations();
      filterConfig.initInlineVariables();
      filterConfig.initPiiDetector();
      filterConfig.getTempFileUploadDirMonitoring().init();
      if (filterConfig.isAuthenticationProviderConfigured()) {
         Authenticator authImpl = filterConfig.getAuthenticationProvider();
         if (authImpl != null) {
            authImpl.init(filterConfig);
         }
      }

      EventDataProcessor.initDefaultConfig();
      SecurityFilterProperties.FILTER_INSTANCES.put(contextName, filterConfig);
   }

   public static void initSecurityConfiguration(String[] securityFiles) throws Exception {
      initSecurityConfiguration(securityFiles, "ZSEC_API_DEFAULT");
   }

   static String getPrefixIgnoredURI(String uri, List<String> ignoreURIPrefixList, boolean ignorePrefixForWafURLOnly) {
      if (ignoreURIPrefixList == null) {
         return uri;
      } else {
         String prefixIgnoredUri = uri;

         for (String ignoreURIPrefix : ignoreURIPrefixList) {
            if (uri.startsWith(ignoreURIPrefix)) {
               prefixIgnoredUri = uri.substring(ignoreURIPrefix.length(), uri.length());
               break;
            }
         }

         if (!prefixIgnoredUri.startsWith("/")) {
            prefixIgnoredUri = "/" + prefixIgnoredUri;
         }

         if (ignorePrefixForWafURLOnly) {
            return ZSecConstants.WAF_URLS.contains(prefixIgnoredUri) ? prefixIgnoredUri : uri;
         } else {
            return prefixIgnoredUri;
         }
      }
   }

   static String getRequestURIForURLRuleLookup(HttpServletRequest request, SecurityFilterProperties filterProps) {
      String uri = getRequestPath(request);
      handleNullURI(uri, request);
      return ignoreURIPrefixAndTrailingSlash(uri, filterProps);
   }

   static String ignoreURIPrefixAndTrailingSlash(String uri, SecurityFilterProperties filterProps) {
      if (filterProps.ignoreTrailingSlash()) {
         uri = !"/".equals(uri) && uri.endsWith("/") ? uri.substring(0, uri.length() - 1) : uri;
      }

      return getPrefixIgnoredURI(uri, filterProps.getURIPrefixToRemove(), filterProps.isIgnoreURIPrefixForWafURLOnly());
   }

   public static String encode(String input) {
      return encode(input, "UTF-8");
   }

   public static String getValidValue(String value, String defaultValue) {
      return isValid(value) ? value : defaultValue;
   }

   public static String encode(String input, String characterEncoding) {
      try {
         return input == null ? "null" : URLEncoder.encode(input, characterEncoding);
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "Error in character encoding : {0}", var3.getMessage());
         return null;
      }
   }

   static String decode(String input, String characterEncoding) {
      try {
         return input == null ? "null" : URLDecoder.decode(input, characterEncoding);
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "Error in character decoding : {0}", var3.getMessage());
         return null;
      }
   }

   static boolean verifyDCSignature(SecurityRequestWrapper securedRequest) {
      String dcSignature = getSignatureValueFromHeader(securedRequest);
      return verifySignatureWithoutData(dcSignature, null, securedRequest, SecurityUtil.SystemAuthType.INTERDC);
   }

   static String getSignatureValueFromHeader(HttpServletRequest request) {
      String authorizationValue = request.getHeader(RequestConstants.HEADER_NAME.SYSTEM_AUTHORIZATION.getValue());
      if (authorizationValue == null) {
         authorizationValue = request.getHeader(RequestConstants.HEADER_NAME.AUTHORIZATION.getValue());
      }

      if (isValid(authorizationValue)) {
         AuthHeader authHeader = new AuthHeader(authorizationValue);
         if ("SystemAuth".equals(authHeader.getScheme())) {
            return authHeader.getCredential();
         }
      }

      return null;
   }

   public static boolean verifyISCSignature(String iscsignature, List<String> scopedServices, SecurityRequestWrapper securedRequest) {
      return verifySignatureWithoutData(iscsignature, scopedServices, securedRequest, SecurityUtil.SystemAuthType.ISC);
   }

   private static boolean verifySignatureWithoutData(
      String iscsignature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) {
      isValidSignature(iscsignature, systemAuthType, securedRequest);
      if (!SecurityFilterProperties.isEnabledJwtSystemAuthTokenVerification() && iscsignature.contains("-")) {
         String[] sigparams = iscsignature.split("-");
         if (sigparams.length == 3) {
            String reqTimeStr = sigparams[1].trim();

            try {
               Long.parseLong(reqTimeStr);
               return verifySignatureWithoutDataOldFormat(iscsignature, scopedServices, securedRequest, systemAuthType);
            } catch (NumberFormatException var8) {
               LOGGER.log(Level.FINE, "Going to validate JWT based system auth token");
            }
         }
      }

      try {
         String data = verifySystemAuthTokenAndGetData(iscsignature, scopedServices, securedRequest, systemAuthType);
         if (data == null) {
            throw new IAMSecurityException(
               "ISC_INVALID_SIGNATURE", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
            );
         } else {
            return true;
         }
      } catch (APIValidationException var7) {
         String errorCode = ExceptionUtil.getIAMSecurityErrorCode(var7.getErrorCode());
         throw new IAMSecurityException(errorCode);
      }
   }

   private static String verifySystemAuthTokenAndGetData(
      String iscsignature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) throws APIValidationException {
      SFTempWAFRequestWrapper wafRequest = new SFTempWAFRequestWrapper(securedRequest);
      SecurityFilterProperties sfProperties = SecurityFilterProperties.getInstance(securedRequest);
      if (!sfProperties.isAuthenticationProviderConfigured()) {
         LOGGER.log(
            Level.SEVERE,
            "Authentication provider impl can not be null for {0} communication. service URL : \"{1}\" and IP : \"{2}\"",
            new Object[]{systemAuthType.value, securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
         );
         throw new IAMSecurityException("ISC_SIGNATURE_NOT_SUPPORTED");
      } else {
         wafRequest.setAttribute("com.adventnet.iam.authentication.provider", sfProperties.getAuthenticationProvider());
         SFTempIntraDCSystemAuthProvider authProvider = (SFTempIntraDCSystemAuthProvider)(systemAuthType == SecurityUtil.SystemAuthType.ISC
            ? new SFTempIntraDCSystemAuthProvider(iscsignature, sfProperties.isDevelopmentMode())
            : new SFTempInterDCSystemAuthProvider(iscsignature, sfProperties.isDevelopmentMode()));
         if (authProvider.authenticate(null, wafRequest) && authProvider.authorize(wafRequest, scopedServices, SecurityFilterProperties.getServiceName())) {
            securedRequest.setSystemAuthenticatedService(wafRequest.getServiceName());
            return wafRequest.getSignedData();
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Invalid {0} token : \"{1}\" passed through the URL : \"{2}\" from IP : \"{3}\"",
               new Object[]{
                  systemAuthType.value, MaskUtil.getPartiallyMaskedValue(iscsignature), securedRequest.getRequestURI(), securedRequest.getRemoteAddr()
               }
            );
            return null;
         }
      }
   }

   private static boolean verifySignatureWithoutDataOldFormat(
      String iscsignature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) {
      boolean signatureVerified = false;
      isValidSignature(iscsignature, systemAuthType, securedRequest);
      String[] sigparams = iscsignature.split("-");
      String reqServiceName = null;
      if (sigparams.length == 3) {
         reqServiceName = sigparams[0].trim();
         String reqTimeStr = sigparams[1].trim();
         String sign = sigparams[2].trim();
         signatureVerified = verify(iscsignature, reqServiceName, "", reqTimeStr, sign, scopedServices, securedRequest, systemAuthType);
      }

      if (signatureVerified) {
         securedRequest.setSystemAuthenticatedService(reqServiceName);
         return true;
      } else {
         LOGGER.log(
            Level.SEVERE,
            "Invalid {0} signature : \"{1}\" passed through the URL : \"{2}\" from IP : \"{3}\"",
            new Object[]{systemAuthType.value, MaskUtil.getPartiallyMaskedValue(iscsignature), securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
         );
         throw new IAMSecurityException(
            "ISC_INVALID_SIGNATURE", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
         );
      }
   }

   private static boolean verify(
      String iscsignature,
      String reqServiceName,
      String signedData,
      String reqTimeStr,
      String encodedSignature,
      List<String> scopedServices,
      SecurityRequestWrapper securedRequest,
      SecurityUtil.SystemAuthType systemAuthType
   ) {
      boolean isc = SecurityUtil.SystemAuthType.ISC == systemAuthType;
      SecurityFilterProperties sfProperties = SecurityFilterProperties.getInstance(securedRequest);
      String dcLocation = null;
      if (!isc) {
         String[] dcSignParams = reqServiceName.split("\\.");
         if (dcSignParams.length != 2) {
            LOGGER.log(
               Level.SEVERE,
               "Invalid InterDC signature : \"{0}\" passed through the URL : \"{1}\" from IP : \"{2}\"",
               new Object[]{MaskUtil.getPartiallyMaskedValue(iscsignature), securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
            );
            throw new IAMSecurityException(
               "ISC_INVALID_SIGNATURE", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
            );
         }

         dcLocation = dcSignParams[0].trim();
         reqServiceName = dcSignParams[1].trim();
      }

      String currentServiceName = SecurityFilterProperties.getServiceName();
      boolean isAllowedService = isc
         ? isValid(reqServiceName) && (scopedServices.contains(reqServiceName) || scopedServices.contains("all"))
         : reqServiceName.equals(currentServiceName);
      if (!isAllowedService) {
         if (isc) {
            LOGGER.log(
               Level.SEVERE,
               "\"{0}\" service not allowed to communicate with this service \"{1}\" for ISC communication",
               new Object[]{reqServiceName, currentServiceName}
            );
         } else {
            LOGGER.log(
               Level.SEVERE,
               "InterDC communication is allowed only within the same service, so cannot allow this \"{0}\" service",
               new Object[]{reqServiceName}
            );
         }

         throw new IAMSecurityException(
            "ISC_UNSCOPED_SERVICE", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
         );
      } else {
         if (isValid(reqTimeStr)) {
            long signGeneratedTime = -1L;

            try {
               signGeneratedTime = Long.parseLong(reqTimeStr);
            } catch (Exception var30) {
               LOGGER.log(
                  Level.SEVERE,
                  "Unable to parse the generated time : \"{0}\" in the {1} signature . Exception Message : {2}",
                  new Object[]{reqTimeStr, systemAuthType.value, var30.getMessage()}
               );
               throw new IAMSecurityException(
                  "ISC_INVALID_SIGNATURE", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }

            long diffTime = Math.abs(System.currentTimeMillis() - signGeneratedTime);
            long signatureExpiryTime = isc ? sfProperties.getISCSignatureExpiryTime() : 600000L;
            if (diffTime > signatureExpiryTime) {
               if (isc) {
                  LOGGER.log(
                     Level.SEVERE,
                     "ISC signature for this service \"{0}\" is expired.Please check if system time of consumer service \"{1}\" is in sync with this service \"{2}\". Generated Time : \"{3}\" Expiry Time : \"{4}\" Diff Time : \"{5}\"",
                     new Object[]{reqServiceName, reqServiceName, currentServiceName, signGeneratedTime, signatureExpiryTime, diffTime}
                  );
               } else {
                  LOGGER.log(
                     Level.SEVERE,
                     "InterDC signature for this service \"{0}\" is expired.Please check the system time of consumer DC \"{1}\" with this DC. Generated Time : \"{2}\" Expiry Time : \"{3}\" Diff Time : \"{4}\"",
                     new Object[]{reqServiceName, dcLocation, signGeneratedTime, signatureExpiryTime, diffTime}
                  );
               }

               throw new IAMSecurityException(
                  "ISC_SIGNATURE_EXPIRED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }

            if (!sfProperties.isAuthenticationProviderConfigured()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Authentication provider impl can not be null for {0} communication. Service Name : \"{1}\" service URL : \"{2}\" and IP : \"{3}\"",
                  new Object[]{systemAuthType.value, reqServiceName, securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
               );
               throw new IAMSecurityException("ISC_SIGNATURE_NOT_SUPPORTED");
            }

            Authenticator authProviderImpl = sfProperties.getAuthenticationProvider();
            String pubKeyStr = null;

            try {
               pubKeyStr = isc ? authProviderImpl.getServicePublicKey(reqServiceName) : authProviderImpl.getServicePublicKey(reqServiceName, dcLocation);
            } catch (Exception var29) {
               LOGGER.log(
                  Level.SEVERE,
                  "Unable to get the public key for this \"{0}\" service. Exception Message : {1}",
                  new Object[]{reqServiceName, var29.getMessage()}
               );
               throw new IAMSecurityException(
                  "ISC_SIGNATURE_NOT_SUPPORTED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }

            if (pubKeyStr == null) {
               if (isc) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Public key not configured for this \"{0}\" service for ISC communication, service URL : \"{1}\" and IP : \"{2}\"",
                     new Object[]{reqServiceName, securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
                  );
               } else {
                  LOGGER.log(
                     Level.SEVERE,
                     "Public key not configured for this \"{0}\" service DC \"{1}\" for INTERDC communication",
                     new Object[]{reqServiceName, dcLocation}
                  );
               }

               throw new IAMSecurityException("ISC_PUBLIC_KEY_NOT_CONFIGURED");
            }

            try {
               byte[] pubKeyBytes = (byte[])hexCodec.decode(pubKeyStr);
               X509EncodedKeySpec pubKeySpec = new X509EncodedKeySpec(pubKeyBytes);
               PublicKey publicKey = getKeyFactory().generatePublic(pubKeySpec);
               String algorithm = SecurityFilterProperties.getSignatureVerificationAlgorithm();
               Signature sig = Signature.getInstance(algorithm);
               sig.initVerify(publicKey);
               String signedStr = isValid(signedData) ? signedData + reqTimeStr : reqTimeStr;
               sig.update(signedStr.getBytes());
               byte[] sigToVerify = BASE16_DECODE(encodedSignature);
               if (sig.verify(sigToVerify)) {
                  securedRequest.setIntegrationRequest(true);
                  return true;
               }
            } catch (Exception var28) {
               LOGGER.log(
                  Level.SEVERE,
                  "{0} signature ( {1} ) verification failed due to : \"{2}\" for this \"{3}\" service URL : \"{4}\" and IP : \"{5}\"",
                  new Object[]{
                     systemAuthType.value,
                     MaskUtil.getPartiallyMaskedValue(iscsignature),
                     var28.getMessage(),
                     reqServiceName,
                     securedRequest.getRequestURI(),
                     securedRequest.getRemoteAddr()
                  }
               );
               throw new IAMSecurityException(
                  "ISC_SIGNATURE_VERIFICATION_FAILED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }
         }

         return false;
      }
   }

   public static Parser getUserAgentParser() {
      return UserAgent.userAgentParser;
   }

   public static boolean isValidList(List<?> list) {
      return list != null && list.size() > 0;
   }

   public static boolean isValidMap(Map<?, ?> map) {
      return map != null && map.size() > 0;
   }

   public static String getRequestPath(HttpServletRequest request) {
      if (request.getAttribute("ZSEC_REQUEST_PATH") != null) {
         return request.getAttribute("ZSEC_REQUEST_PATH").toString();
      } else {
         String uri = getNormalizedURI(getRequestURI(request));
         request.setAttribute("ZSEC_REQUEST_PATH", uri);
         return uri;
      }
   }

   public static String getNormalizedURI(String path) {
      if (path == null) {
         return null;
      } else {
         String normalized = path;
         if (path.indexOf(92) >= 0) {
            normalized = path.replace('\\', '/');
         }

         if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
         }

         boolean addedTrailingSlash = false;
         if (normalized.endsWith("/.") || normalized.endsWith("/..")) {
            normalized = normalized + "/";
            addedTrailingSlash = true;
         }

         while (true) {
            int index = normalized.indexOf("/./");
            if (index < 0) {
               while (true) {
                  index = normalized.indexOf("/../");
                  if (index < 0) {
                     if (normalized.length() > 1 && addedTrailingSlash) {
                        normalized = normalized.substring(0, normalized.length() - 1);
                     }

                     return normalized;
                  }

                  if (index == 0) {
                     return null;
                  }

                  int index2 = normalized.lastIndexOf(47, index - 1);
                  normalized = normalized.substring(0, index2) + normalized.substring(index + 3);
               }
            }

            normalized = normalized.substring(0, index) + normalized.substring(index + 2);
         }
      }
   }

   static String getStandardRequestPathForAnalysis(HttpServletRequest request) {
      String servletPath = request.getServletPath();
      String uri = servletPath != null ? servletPath : "";
      String pathInfo = request.getPathInfo();
      if (pathInfo != null) {
         uri = uri + pathInfo;
      }

      return uri;
   }

   public static void handleNullURI(String uri, HttpServletRequest request) {
      if (uri == null) {
         LOGGER.log(Level.SEVERE, "ZSEC_URI_NULL");
         throw new IAMSecurityException("URL_RULE_NOT_CONFIGURED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   public static boolean isMultipartRequest(HttpServletRequest httpServletRequest) {
      String method = StringUtil.toUpperCase(httpServletRequest.getMethod());
      if (!HTTP_MULTIPART_METHODS.contains(method)) {
         return false;
      } else {
         String contentType = httpServletRequest.getContentType();
         return contentType == null ? false : StringUtil.toLowerCase(contentType).startsWith("multipart/");
      }
   }

   public static String getContextName(String contextPath) {
      if (isValid(contextPath) && contextPath.contains(File.separator)) {
         String[] contextPathArray = contextPath.split("\\" + File.separator);
         return contextPathArray[contextPathArray.length - 1];
      } else {
         return null;
      }
   }

   static String parseUtilDecoder(String inputString, String characterEncoding) {
      int flag = 0;
      int length = inputString.length();
      StringBuffer localStringBuffer = new StringBuffer(length > 20 ? length / 2 : length);
      int charIndex = 0;
      if (characterEncoding.length() == 0) {
         LOGGER.log(Level.SEVERE, "Empty character encoding passed as argument");
         throw new IAMSecurityException("INVALID_CHARACTER_ENCODING");
      } else {
         byte[] byteArray = null;

         while (charIndex < length) {
            char inputChar = inputString.charAt(charIndex);
            switch (inputChar) {
               case '%':
                  if (byteArray == null) {
                     byteArray = new byte[(length - charIndex) / 3];
                  }

                  int byteArrayIndex = 0;

                  while (charIndex + 2 < length && inputChar == '%') {
                     int decimalValue = Integer.parseInt(inputString.substring(charIndex + 1, charIndex + 3), 16);
                     if (decimalValue < 0) {
                        LOGGER.log(Level.SEVERE, "Illegal hex characters in escape (%) pattern - negative value");
                        throw new IAMSecurityException("INVALID_DECIMAL_VALUE");
                     }

                     byteArray[byteArrayIndex++] = (byte)decimalValue;
                     charIndex += 3;
                     if (charIndex < length) {
                        inputChar = inputString.charAt(charIndex);
                     }
                  }

                  if (charIndex < length && inputChar == '%') {
                     LOGGER.log(Level.SEVERE, "Incomplete trailing escape (%) pattern");
                     throw new IAMSecurityException("INCOMPLETE_ESCAPE_PATTERN");
                  }

                  try {
                     localStringBuffer.append(new String(byteArray, 0, byteArrayIndex, characterEncoding));
                  } catch (UnsupportedEncodingException var10) {
                     LOGGER.log(Level.SEVERE, "Unable to parse byte to string due to unsupported character encoding");
                     throw new IAMSecurityException("INVALID_CHARACTER_ENCODING");
                  }

                  flag = 1;
                  break;
               default:
                  localStringBuffer.append(inputChar);
                  charIndex++;
            }
         }

         return flag != 0 ? localStringBuffer.toString() : inputString;
      }
   }

   public static Date getStartOfDay(Date date) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(date);
      calendar.set(11, 0);
      calendar.set(12, 0);
      calendar.set(13, 0);
      calendar.set(14, 0);
      return calendar.getTime();
   }

   public static Date getEndOfDay(Date date) {
      Calendar calendar = Calendar.getInstance();
      calendar.setTime(date);
      calendar.set(11, 23);
      calendar.set(12, 59);
      calendar.set(13, 59);
      calendar.set(14, 999);
      return calendar.getTime();
   }

   public static long getTimeInMilliSecond(String timeStr) {
      if (!isValid(timeStr)) {
         return -1L;
      } else {
         long timeInMilliSeconds = 0L;
         String[] times = timeStr.split(":");

         for (int i = 0; i < times.length; i++) {
            long time = getTimeInMilliSec(times[i]);
            if (time == -1L) {
               return -1L;
            }

            timeInMilliSeconds += time;
         }

         return timeInMilliSeconds;
      }
   }

   private static long getTimeInMilliSec(String timeStr) {
      SecurityUtil.TIME_UNIT unit = SecurityUtil.TIME_UNIT.M;
      int val = 0;

      try {
         Matcher matcher = SINGLE_TIME_PATTERN.matcher(timeStr);
         if (matcher.matches()) {
            val = Integer.parseInt(matcher.group(1));
            String timeUnit = matcher.group(2);
            if (timeUnit != null) {
               unit = SecurityUtil.TIME_UNIT.valueOf(StringUtil.toUpperCase(timeUnit));
            }

            TimeUnit tu = TimeUnit.MILLISECONDS;
            switch (unit) {
               case MS:
                  return val;
               case S:
                  return tu.convert(val, TimeUnit.SECONDS);
               case M:
                  return tu.convert(val, TimeUnit.MINUTES);
               case H:
                  return tu.convert(val, TimeUnit.HOURS);
               case D:
                  return tu.convert(val, TimeUnit.DAYS);
            }
         }

         return -1L;
      } catch (IllegalArgumentException var6) {
         return -1L;
      }
   }

   public static boolean isSpamUrl(String url) throws Exception {
      try {
         UrlValidationResult validationResult = SafeUrlValidator.getUrlValidationResult(url);
         return !validationResult.isSafeUrl();
      } catch (Exception var2) {
         throw var2;
      }
   }

   public static boolean isSpamUrl(String scheme, String domainAuthority, String pathInfo) throws Exception {
      try {
         UrlValidationResult validationResult = SafeUrlValidator.getUrlValidationResult(scheme, domainAuthority, pathInfo);
         return !validationResult.isSafeUrl();
      } catch (Exception var4) {
         throw var4;
      }
   }

   static Matcher getTimeLimitedPatternMatcher(Pattern pattern, String value) {
      PatternMatcherWrapper wrappedMatcher = new PatternMatcherWrapper(pattern);
      wrappedMatcher.setMode(PatternMatcherWrapper.PatternMatcherMode.LOGGING);
      return wrappedMatcher.getMatcher(value);
   }

   static boolean isFormURLEncodedRequest(HttpServletRequest request, SecurityFilterProperties securityFilterConfig, ActionRule actionRule) throws IOException {
      if (isFormURLEncodedRequest(request)) {
         if (request.getInputStream().available() > 0) {
            ZSEC_GETTING_URLENCODED_PARAMS_AS_INPUTSTREAM.pushInfo(
               request.getRequestURI(), actionRule.getPrefix(), actionRule.getPath(), actionRule.getMethod(), actionRule.getOperationValue(), null
            );
            if (securityFilterConfig.isInputStreamValidationErrorMode()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Invalid Inputstream configuration :: Request payload passed with content-type ''application/x-www-form-urlencoded'' cannot be consumed as inputstream, use <param> configuration instead. Request URI :{0}, ActionRule UniquePath : {1}",
                  new Object[]{request.getRequestURI(), actionRule.getUniquePath()}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
            }
         }

         return true;
      } else {
         return false;
      }
   }

   static boolean isFormURLEncodedRequest(HttpServletRequest request) {
      String contentType = request.getContentType();
      if (contentType == null) {
         return false;
      } else {
         int semicolon = contentType.indexOf(59);
         contentType = semicolon >= 0 ? contentType.substring(0, semicolon).trim() : contentType.trim();
         return "application/x-www-form-urlencoded".equals(contentType);
      }
   }

   @Deprecated
   public static String getResponseAsString(InputStream inputStream) {
      StringBuilder sb = new StringBuilder();
      BufferedReader reader = null;

      Object var4;
      try {
         reader = new BufferedReader(new InputStreamReader(inputStream, "UTF-8"));
         String str = null;

         while ((str = reader.readLine()) != null) {
            sb.append(str);
         }

         return sb.toString();
      } catch (IOException var14) {
         LOGGER.log(Level.WARNING, "Error occurred while reading the inputstream : {0}", var14.getMessage());
         var4 = null;
      } finally {
         if (reader != null) {
            try {
               reader.close();
            } catch (IOException var13) {
               LOGGER.log(Level.WARNING, "Unable to close the inputstream : {0}", var13.getMessage());
            }
         }
      }

      return (String)var4;
   }

   static String getRequestDomain() {
      HttpServletRequest request = getCurrentRequest();
      String serverName = request.getServerName();
      int port = request.getServerPort();
      if (port != -1) {
         serverName = serverName + ":" + port;
      }

      return serverName;
   }

   static String getTrustedService(String domain) {
      return trustedDomainServiceMapping != null ? trustedDomainServiceMapping.get(domain) : null;
   }

   static void addTrustedServiceForDomain(String domainName, String serviceName) {
      if (serviceName != null) {
         if (trustedDomainServiceMapping == null) {
            trustedDomainServiceMapping = new HashMap<>();
         }

         trustedDomainServiceMapping.put(domainName, serviceName);
      }
   }

   static void addValueToList(String commaSepValues, List<String> list) {
      if (commaSepValues != null) {
         String[] values = commaSepValues.split(",");

         for (String value : values) {
            value = StringUtil.toLowerCase(value.trim());
            if (!list.contains(value)) {
               list.add(value);
            }
         }
      }
   }

   static void addValueToHttpMethodOverrideList(String value) {
      value = StringUtil.toUpperCase(value.trim());
      if (!value.equals("GET") && !value.equals("HEAD")) {
         if (!HTTP_OVERRIDE_METHODS.contains(value)) {
            LOGGER.log(
               Level.SEVERE,
               "Invalid method configured in allowed.http.override.methods :: Configured value: {0}, Allowed HTTP override methods are {1} and GET. ",
               new Object[]{value, HTTP_OVERRIDE_METHODS}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }
      } else {
         HTTP_OVERRIDE_METHODS.add(value);
      }
   }

   static String getValuefromList(List<String> secretRequestParamNames) {
      if (secretRequestParamNames != null && secretRequestParamNames.size() > 0) {
         StringBuilder sb = new StringBuilder();

         for (String param : secretRequestParamNames) {
            sb.append(param).append(",");
         }

         return sb.substring(0, sb.length() - 1);
      } else {
         return null;
      }
   }

   static File createTempFile(TempFileName fileNameContext) {
      String tempFileName = String.format("upload_%s_%s.tmp", fileNameContext.getTempFileName(), CommonUtil.getSecureRandomNumber());
      return new File(SecurityFilterProperties.getTempFileUploadDir(), tempFileName);
   }

   static void checkCSRFSamesiteStrictTmpCookie(SecurityRequestWrapper request, HttpServletResponse response) {
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      if (!filterProps.isCSRFSamesiteStrictModeEnabledByDefault()
         && filterProps.isEnabledCSRFSamesiteStrictTmpCookie()
         && getCookie(request, "_zcsr_tmp") == null) {
         String referer = request.getHeader("Referer");
         if (referer != null) {
            int qsIndex = referer.indexOf("?");
            referer = qsIndex != -1 ? referer.substring(0, qsIndex) : referer;
         }

         ZSEC_EXCEPTION_IN_ENABLING_SAMESITE_FOR_CSRF_COOKIE.pushInfo(
            request.getRequestURI(),
            request.getURLActionRulePrefix(),
            request.getURLActionRulePath(),
            request.getURLActionRuleMethod(),
            request.getURLActionRuleOperation(),
            request.getActualRequestMethod(),
            referer,
            request.getHeader("User-Agent"),
            null
         );
      }
   }

   static boolean isCaptchaParam(String paramName, ActionRule actionRule) {
      return actionRule.isCaptchaVerificationEnabled() && ("captcha".equals(paramName) || "captcha-digest".equals(paramName));
   }

   public static String getServiceNameFromISCSignature(HttpServletRequest request) {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)request;
      ActionRule actionRule = securedRequest.getURLActionRule();
      return actionRule != null && isValidList(actionRule.getScopedServices()) ? securedRequest.getSystemAuthenticatedService() : null;
   }

   static String getISCSignature(HttpServletRequest request) {
      String iscsignature = getSignatureValueFromHeader(request);
      if (iscsignature == null) {
         iscsignature = request.getParameter(RequestConstants.PARAM_NAME.ISC_SIGNATURE_PARAM_NAME.getValue());
      }

      return iscsignature;
   }

   static ParameterRule getInputStreamRule(HttpServletRequest request, ActionRule actionRule) {
      ParameterRule inputStreamRule = null;
      if (actionRule != null) {
         inputStreamRule = actionRule.getInputStreamRule();
         inputStreamRule = inputStreamRule == null ? actionRule.getParamOrStreamRule() : inputStreamRule;
      }

      return inputStreamRule != null
         ? inputStreamRule
         : SecurityFilterProperties.getInstance(request).getSecurityProvider().getDynamicInputStreamRule(request, actionRule);
   }

   static ParameterRule getExtraParameterRule(HttpServletRequest request, ActionRule actionRule) {
      ParameterRule extraParamRule = actionRule.getExtraParameterRule();
      if (extraParamRule == null && !actionRule.isDisableExtraparam() && !actionRule.isIgnoreExtraParam()) {
         extraParamRule = SecurityFilterProperties.getInstance(request).getExtraParamRule();
      }

      return extraParamRule;
   }

   public static String getDigestString(MessageDigest md) {
      StringBuilder result = new StringBuilder();

      for (byte b : md.digest()) {
         result.append(String.format("%02x", b));
      }

      return result.toString();
   }

   static byte[] convertInputStreamAsByteArray(InputStream inputStream, long maxSizeInBytes) {
      ByteArrayOutputStream output = new ByteArrayOutputStream();
      long total = 0L;
      byte[] buf = new byte[8194];

      int res;
      try {
         while ((res = inputStream.read(buf)) != -1) {
            total += res;
            if (maxSizeInBytes > -1L && maxSizeInBytes < total) {
               throw new IAMSecurityException("FILE_SIZE_MORE_THAN_ALLOWED_SIZE");
            }

            output.write(buf, 0, res);
         }
      } catch (IOException var9) {
         LOGGER.log(Level.WARNING, "Exception occured while reading input stream, reason : {0}", var9.getMessage());
         throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
      }

      return output.toByteArray();
   }

   @Deprecated
   public static String generateSignature(String data) throws Exception {
      return generateSignature(data, SecurityUtil.SystemAuthType.ISC);
   }

   public static String generateSignature(String data, SecurityUtil.SystemAuthType systemAuthType) throws Exception {
      return generateSignatureByAlgorithm(data, systemAuthType, SecurityFilterProperties.getSignatureGenerationAlgorithm());
   }

   public static String generateSignatureByAlgorithm(String data, SecurityUtil.SystemAuthType systemAuthType, String algorithm) throws Exception {
      if (!isValid(data)) {
         LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : Null/Empty value is passed while generating signature");
         throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
      } else {
         return sign(data, systemAuthType, algorithm);
      }
   }

   @Deprecated
   public static boolean verifySignature(String signature, List<String> scopedServices, SecurityRequestWrapper securedRequest) {
      return verifySignature(signature, scopedServices, securedRequest, SecurityUtil.SystemAuthType.ISC);
   }

   public static boolean verifySignature(
      String signature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) {
      return verifySignatureAndGetData(signature, scopedServices, securedRequest, systemAuthType) != null;
   }

   @Deprecated
   public static String verifySignatureAndGetData(String signature, SecurityRequestWrapper securedRequest) {
      return verifySignatureAndGetData(signature, securedRequest, SecurityUtil.SystemAuthType.ISC);
   }

   public static String verifySignatureAndGetData(String signature, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType) {
      List<String> scopedServices = SecurityUtil.SystemAuthType.ISC == systemAuthType ? Arrays.asList("all") : null;
      return verifySignatureAndGetData(signature, scopedServices, securedRequest, systemAuthType);
   }

   @Deprecated
   public static String verifySignatureAndGetData(String signature, List<String> scopedServices, SecurityRequestWrapper securedRequest) {
      return verifySignatureAndGetData(signature, scopedServices, securedRequest, SecurityUtil.SystemAuthType.ISC);
   }

   public static String verifySignatureAndGetData(
      String signature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) {
      isValidSignature(signature, systemAuthType, securedRequest);
      if (!SecurityFilterProperties.isEnabledJwtSystemAuthTokenVerification() && signature.contains("-")) {
         String[] sigparams = signature.split("-");
         if (sigparams.length == 4) {
            String reqTimeStr = sigparams[2].trim();

            try {
               Long.parseLong(reqTimeStr);
               return verifySignatureAndGetDataOldFormat(signature, scopedServices, securedRequest, systemAuthType);
            } catch (NumberFormatException var8) {
               LOGGER.log(Level.FINE, "Going to validate JWT based system auth token");
            }
         }
      }

      try {
         return verifySystemAuthTokenAndGetData(signature, scopedServices, securedRequest, systemAuthType);
      } catch (Exception var7) {
         return null;
      }
   }

   public static String verifySignatureAndGetDataOldFormat(
      String signature, List<String> scopedServices, SecurityRequestWrapper securedRequest, SecurityUtil.SystemAuthType systemAuthType
   ) {
      try {
         isValidSignature(signature, systemAuthType, securedRequest);
         boolean signatureVerified = false;
         String signedData = null;
         String[] sigparams = signature.split("-");
         if (sigparams.length == 4) {
            String reqServiceName = sigparams[0].trim();
            signedData = sigparams[1].trim();
            String reqTimeStr = sigparams[2].trim();
            String encodedSignature = sigparams[3].trim();
            signatureVerified = verify(signature, reqServiceName, signedData, reqTimeStr, encodedSignature, scopedServices, securedRequest, systemAuthType);
         }

         if (signatureVerified) {
            return signedData;
         } else {
            LOGGER.log(
               Level.SEVERE,
               "Invalid {0} signature : \"{1}\" passed through the URL : \"{2}\" from IP : \"{3}\"",
               new Object[]{systemAuthType.value, MaskUtil.getPartiallyMaskedValue(signature), securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
            );
            return null;
         }
      } catch (Exception var10) {
         return null;
      }
   }

   private static void isValidSignature(String signature, SecurityUtil.SystemAuthType systemAuthType, SecurityRequestWrapper securedRequest) {
      if (!isValid(signature)) {
         LOGGER.log(
            Level.SEVERE,
            "{0} signature not present in the URL : \"{1}\" from IP : \"{2}\"",
            new Object[]{systemAuthType.value, securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
         );
         throw new IAMSecurityException(
            "ISC_SIGNATURE_NOT_PRESENT", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
         );
      }
   }

   public static String getCurrentRequestID() {
      return isLogClientThreadLocalClassLoaded ? LogClientThreadLocal.getRequestID() : null;
   }

   public static long sizeOf(File file) {
      if (!file.exists()) {
         return 0L;
      } else {
         return file.isDirectory() ? sizeOfDirectory(file) : file.length();
      }
   }

   public static long sizeOfDirectory(File directory) {
      if (directory.exists() && directory.isDirectory()) {
         File[] files = directory.listFiles();
         if (files == null) {
            return 0L;
         } else {
            long size = 0L;

            for (File file : files) {
               try {
                  if (!isSymlink(file)) {
                     size += sizeOf(file);
                     if (size < 0L) {
                        break;
                     }
                  }
               } catch (IOException var9) {
               }
            }

            return size;
         }
      } else {
         return 0L;
      }
   }

   public static boolean isSymlink(File file) throws IOException {
      if (file == null) {
         return false;
      } else if (isSystemWindows()) {
         return false;
      } else {
         File fileInCanonicalDir = null;
         if (file.getParent() == null) {
            fileInCanonicalDir = file;
         } else {
            File canonicalDir = file.getParentFile().getCanonicalFile();
            fileInCanonicalDir = new File(canonicalDir, file.getName());
         }

         return !fileInCanonicalDir.getCanonicalFile().equals(fileInCanonicalDir.getAbsoluteFile());
      }
   }

   public static boolean isSystemWindows() {
      return '\\' == File.separatorChar;
   }

   static ScheduledExecutorService getWafScheduler() {
      return WAF_SCHEDULER;
   }

   public static void deleteUnClearedTempFilesAtFileUploadDir() {
      File fileUploadDir = SecurityFilterProperties.getTempFileUploadDir();
      long clearedFilesSize = 0L;
      long unClearedFilesSize = 0L;
      if (fileUploadDir.exists()) {
         for (File tempFile : fileUploadDir.listFiles()) {
            if (tempFile.isFile()) {
               clearedFilesSize += tempFile.length();
               tempFile.delete();
            } else {
               unClearedFilesSize += tempFile.length();
            }
         }
      }

      LOGGER.log(
         Level.INFO,
         "WAF Temp directory: {0}, IsExists: {1}, ClearedTempFilesSize: {2} bytes, UnClearedTempFilesSize: {3} bytes",
         new Object[]{fileUploadDir, fileUploadDir.exists(), clearedFilesSize, unClearedFilesSize}
      );
   }

   public static boolean isZip(String contentType) {
      return "application/zip".equalsIgnoreCase(contentType) || "application/x-7z-compressed".equalsIgnoreCase(contentType);
   }

   public static boolean is7Zip(String contentType) {
      return "application/x-7z-compressed".equalsIgnoreCase(contentType);
   }

   static boolean isBlacklisted(String value, BlacklistRule blacklistRule) {
      BlacklistRule.Operator operator = blacklistRule.getOperator();
      String blacklistedValue = blacklistRule.getValue();
      boolean matchFound = false;
      switch (operator) {
         case STRINGEQUALS:
            matchFound = value.equalsIgnoreCase(blacklistedValue);
            break;
         case STRINGCONTAINS:
            matchFound = value.contains(blacklistedValue);
            break;
         case REGEXMATCHES:
            matchFound = blacklistRule.getValuePattern().matcher(value).matches();
            break;
         case REGEXFIND:
            matchFound = blacklistRule.getValuePattern().matcher(value).find();
            break;
         case STARTSWITH:
            matchFound = value.startsWith(blacklistedValue);
            break;
         case ENDSWITH:
            matchFound = value.endsWith(blacklistedValue);
      }

      return matchFound;
   }

   public static String getBrowserSessionID(HttpServletRequest request) {
      String csrfCookieValue = getCSRFCookie(request, false);
      if (csrfCookieValue != null) {
         return csrfCookieValue.length() <= 36 ? csrfCookieValue : csrfCookieValue.substring(csrfCookieValue.length() - 32);
      } else {
         return null;
      }
   }

   static String getForwardedHost(HttpServletRequest request) {
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      if (filterProps.isEnabledHostOverride()) {
         String forwardedHostHeaderName = filterProps.getForwardedHostHeaderName();
         String forwardedHost = request.getHeader(forwardedHostHeaderName);
         if (forwardedHost != null) {
            if (filterProps.getAllowedForwardedHosts().contains("trusted")) {
               Authenticator authProviderImpl = filterProps.getAuthenticationProvider();
               if (authProviderImpl != null && authProviderImpl.isTrustedDomain(forwardedHost)) {
                  return forwardedHost;
               }
            } else if (filterProps.getAllowedForwardedHosts().contains("all")) {
               Authenticator authProviderImpl = filterProps.getAuthenticationProvider();
               if (authProviderImpl != null) {
                  return authProviderImpl.getForwardedHost(request);
               }
            } else {
               for (String allowedHost : filterProps.getAllowedForwardedHosts()) {
                  allowedHost = allowedHost.trim();
                  if (allowedHost.equals(forwardedHost)) {
                     return forwardedHost;
                  }
               }
            }
         }
      }

      return null;
   }

   static StringBuffer getRequestDomain(HttpServletRequest request) {
      StringBuffer url = new StringBuffer();
      String scheme = request.getScheme();
      int port = request.getServerPort();
      if (port < 0) {
         port = 80;
      }

      url.append(scheme);
      url.append("://");
      url.append(request.getServerName());
      if (scheme.equals("http") && port != 80 || scheme.equals("https") && port != 443) {
         url.append(':');
         url.append(port);
      }

      return url;
   }

   public static String getServerName(HttpServletRequest request) {
      String forwardedHost = getForwardedHost(request);
      return forwardedHost != null ? forwardedHost : request.getServerName();
   }

   public static ZSecURL validateURLParameter(String parameterName, String parameterValue, ParameterRule parameterRule) {
      HttpServletRequest request = getCurrentRequest();
      URLValidatorRule uvRule = SecurityFilterProperties.getInstance(request).getURLValidatorRule(parameterRule.getTemplateName());
      if (uvRule != null) {
         try {
            ZSecURL validatedURL = uvRule.getUrlvalidator().getValidatedURLObject(parameterValue);

            try {
               if (parameterRule.isSpamCheckEnabled()
                  && URLValidatorRule.COMMON_PROTOCOL.contains(validatedURL.getScheme())
                  && isSpamUrl(validatedURL.getScheme(), validatedURL.getDomainAuthority(), validatedURL.getPathInfo())) {
                  LOGGER.log(Level.WARNING, "\n url : {0} , detected as spam ", new Object[]{validatedURL.getSafeURL()});
                  throw new IAMSecurityException("SPAM_DETECTED");
               }
            } catch (IAMSecurityException var8) {
               throw var8;
            } catch (Exception var9) {
               LOGGER.log(
                  Level.SEVERE,
                  "\n Exception occurred while antispam detection , url {0} , exception {1}  ",
                  new Object[]{validatedURL.getSafeURL(), var9.getMessage()}
               );
               throw new IAMSecurityException("SPAM_DETECTION_FAILED");
            }

            if (parameterRule.getFileRuleForImportedData() != null && validatedURL.getScheme() != null) {
               UploadFileRule fileRuleForImport = parameterRule.getFileRuleForImportedData();
               UploadedFileItem fileItem = null;
               if (URLValidatorRule.COMMON_PROTOCOL.contains(validatedURL.getScheme())) {
                  fileItem = importFromURL(new URL(parameterValue), parameterName, fileRuleForImport, (SecurityRequestWrapper)request);
               } else if ("data".equals(validatedURL.getScheme())) {
                  fileItem = convertDataURIAsFile(validatedURL, fileRuleForImport, (SecurityRequestWrapper)request);
               }

               if (fileItem != null) {
                  fileRuleForImport.validate(fileItem);
                  validatedURL.setImportedDataAsFile(fileItem);
                  ((SecurityRequestWrapper)request).setImportedDataAsFile_RequestAttribute("IMPORTED_DATA_AS_FILE", fileItem);
               }
            }

            return validatedURL;
         } catch (MalformedURLException var10) {
            LOGGER.log(Level.WARNING, "\n Unable to parse URL : \"{0}\" & Exception Message : {1}", new Object[]{parameterValue, var10.getMessage()});
            throw new IAMSecurityException(
               var10.getMessage(), request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), parameterRule.getParamName(), parameterRule
            );
         }
      } else {
         LOGGER.log(Level.WARNING, "\n  <url-validator> rule not defined for the name : \"{0}\" ", new Object[]{parameterRule.getTemplateName()});
         throw new IAMSecurityException(
            "URL_VALIDATOR_RULE_NOT_DEFINED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), parameterRule.getParamName()
         );
      }
   }

   private static UploadedFileItem convertDataURIAsFile(ZSecURL validatedURL, UploadFileRule fileRule, SecurityRequestWrapper request) {
      InputStream inputStream = decodeInputStream(validatedURL.getDataURIDatapart(), validatedURL.getDataURIEncoding(), request);
      String contentType = validatedURL.getDataURIMimeType();
      String extension = contentType.substring(contentType.indexOf("/") + 1);
      String fieldName = fileRule.getFieldName();

      try {
         return createUploadedFileItem(fieldName, fieldName + "." + extension, contentType, fileRule, inputStream, null, request);
      } catch (Exception var8) {
         if (var8 instanceof IAMSecurityException) {
            throw (IAMSecurityException)var8;
         } else {
            LOGGER.log(Level.WARNING, " Unable to convert DataURI as File for the field \"{0}\" ", fieldName);
            LOGGER.log(Level.WARNING, "", (Throwable)var8);
            throw new IAMSecurityException("UNABLE_TO_IMPORT");
         }
      }
   }

   public static boolean checkForSSRF(HttpServletRequest request) {
      return IPUtil.isPrivateIP(request.getRemoteAddr())
         && ("true".equals(request.getHeader("ZSEC_USER_IMPORT_URL")) || "true".equals(request.getHeader("ZSEC-USER-IMPORT-URL")));
   }

   static boolean isBlacklistedIP(String remoteIP) {
      if (isValid(remoteIP)) {
         if (!IPUtil.isValidIPv4(remoteIP)) {
            LOGGER.log(Level.WARNING, "Remote address : {0} is not IPv4 Format", remoteIP);
         } else if (!IPUtil.isPrivateIP(remoteIP)) {
            return torIPBitMap != null && torIPBitMap.contains(IPUtil.IP_LONG(remoteIP));
         }
      }

      return false;
   }

   static String getSourceDomain(HttpServletRequest request) {
      String sourceOrigin = getDomainWithPort(request.getHeader("Origin"));
      if (!isValid(sourceOrigin)) {
         sourceOrigin = getDomainWithPort(request.getHeader("Referer"));
         if (!isValid(sourceOrigin)) {
            return null;
         }
      }

      return sourceOrigin;
   }

   public static String getRemoteUserIPAddr(HttpServletRequest request) {
      String remoteUserIP = null;
      String signedRemoteUserIP = request.getHeader("Z-SIGNED_REMOTE_USER_IP");
      if (signedRemoteUserIP != null) {
         remoteUserIP = verifySignatureAndGetData(signedRemoteUserIP, (SecurityRequestWrapper)request, SecurityUtil.SystemAuthType.ISC);
      }

      return remoteUserIP != null ? remoteUserIP : request.getRemoteAddr();
   }

   static void fillErrorCodeRequestInfo(List<String> errorCodes, Map<String, Object> requestInfo) {
      requestInfo.put(InfoFields.ACCESSLOGFIELDS.WAF_STATUS.getValue(), SecurityRequestWrapper.WAF_STATUS.BLOCKED);
      requestInfo.put(InfoFields.ACCESSLOGFIELDS.ERROR_CODE.getValue(), errorCodes);
   }

   static List<String> getErrorCodes(SecurityRequestWrapper request) {
      List<String> errorCodes = new ArrayList<>();
      if (request.getIAMSecurityException() != null) {
         errorCodes.addAll(request.getIAMSecurityException().getErrorCodes());
      }

      if (request.getMultipartFiles() != null) {
         for (UploadedFileItem fileItem : request.getMultipartFiles()) {
            if (fileItem.getException() != null) {
               errorCodes.addAll(fileItem.getException().getErrorCodes());
            }
         }
      }

      fillWAFNgErrorCodes(request, errorCodes);
      return errorCodes;
   }

   static List<String> getErrorCodes(HttpServletRequest request) {
      List<String> errorCodes = new ArrayList<>();
      IAMSecurityException iamSecurityException = (IAMSecurityException)request.getAttribute(IAMSecurityException.class.getName());
      if (iamSecurityException != null) {
         errorCodes.addAll(iamSecurityException.getErrorCodes());
      }

      return errorCodes;
   }

   private static void fillWAFNgErrorCodes(HttpServletRequest request, List<String> errorCodes) {
      if (request.getAttribute(ValidationException.class.getName()) != null) {
         ValidationException validationException = (ValidationException)request.getAttribute(ValidationException.class.getName());
         String validationErrorCodes = getWAFNgErrorMessage(validationException);
         errorCodes.add(validationErrorCodes);
      }
   }

   private static String getWAFNgErrorMessage(GeneralException e) {
      if (!(e instanceof GeneralException)) {
         return e.getLocalizedMessage() == null ? e.getClass().getName() : e.getLocalizedMessage();
      } else {
         GeneralException ge = e;
         StringBuilder sb = new StringBuilder();
         sb.append(e.getErrorCode());

         while (ge.getCause() instanceof GeneralException) {
            ge = (GeneralException)ge.getCause();
            sb.append(".");
            sb.append(ge.getErrorCode());
         }

         return sb.toString();
      }
   }

   public static void cleanUpAfterOfflineMultipartParsing(HttpServletRequest request) {
      String requestAttribute = "MULTIPART_FORM_REQUEST";
      if (request.getAttribute(requestAttribute) != null) {
         for (UploadedFileItem p : (ArrayList)request.getAttribute(requestAttribute)) {
            File f = p.getUploadedFileForValidation();
            if (f != null && f.exists()) {
               f.delete();
            }
         }
      }

      if (XSSUtil.currentXSSVars.get() != null) {
         XSSUtil.currentXSSVars.remove();
      }
   }

   public static void parseAndValidateMultipartRequest(SecurityRequestWrapper secRequest) throws IOException {
      setCurrentRequest(secRequest);
      ActionRule actionRule = secRequest.getURLActionRule();
      secRequest.initMultipartParams();
      URLRule.validateParamsAndBody(secRequest, actionRule, SecurityFilterProperties.getInstance(secRequest));
   }

   public static void setCurrentAPIImpact(APIImpact apiImpact) {
      API_IMPACT.set(apiImpact);
   }

   public static APIImpact getCurrentAPIImpact() {
      return API_IMPACT.get();
   }

   static boolean isPayloadEncryptionEnabled(SecurityFilterProperties filterConfig, ActionRule actionRule) {
      return filterConfig.isFullPayloadEncryptionEnabled()
         || filterConfig.isRequestPayloadEncryptionEnabled()
         || filterConfig.isResponsePayloadEncryptionEnabled()
         || actionRule.isRequestPartialPayloadEncryptionEnabled();
   }

   static boolean isRequestPayloadEncryptionEnabled(SecurityFilterProperties filterConfig) {
      return filterConfig.isFullPayloadEncryptionEnabled() || filterConfig.isRequestPayloadEncryptionEnabled();
   }

   public static boolean isPayloadEncryptionHeaderExist(HttpServletRequest request) {
      return request.getHeader("Waf-Encryption-Key") != null;
   }

   static String generatePayloadEncryptionClientId(HttpServletRequest request, String publicKey) {
      return HashUtil.SHA512(publicKey);
   }

   static JSONObject getPayloadEncryptionServerKeyAsJson(
      SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper securedRequest, String serverKeyId
   ) throws Exception {
      JSONObject serverKeyMetaObj = getPayloadEncryptionKeyMetaAsJson(securedRequest);
      String serverPublicKey = securityFilterConfig.getPayloadEncryptionKeyManager().getServerPublicKey(securedRequest, serverKeyId, serverKeyMetaObj);
      if (serverPublicKey == null) {
         LOGGER.log(
            Level.SEVERE, "Server public key does not exist for the scope : {0}, KeyId : {1}", new Object[]{securedRequest.getParameter("scope"), serverKeyId}
         );
         return null;
      } else {
         JSONObject object = new JSONObject();
         object.put("server-public-key", serverPublicKey);
         object.put("encryption-key-timeout-enabled", securityFilterConfig.isEnablePayloadEncryptionKeyTimeout());
         if (securityFilterConfig.isEnablePayloadEncryptionKeyTimeout()) {
            object.put("encryption-key-timeoutinmillis", securityFilterConfig.getPayloadEncryptionKeyTimeOutInMillis());
         }

         return object;
      }
   }

   static JSONObject getPayloadEncryptionKeyMetaAsJson(HttpServletRequest request) {
      String algorithm = request.getParameter("algorithm");
      algorithm = isValid(algorithm) ? algorithm : "RSA";
      String sizeStr = request.getParameter("size");
      int size = isValid(sizeStr) ? Integer.parseInt(sizeStr) : 2048;
      JSONObject metaObj = new JSONObject();
      metaObj.put("algorithm", algorithm);
      metaObj.put("size", size);
      return metaObj;
   }

   static void addPayloadEncryptionCookie(HttpServletRequest request, HttpServletResponse response, String name, String value, int expiry) {
      boolean isSecure = "https".equalsIgnoreCase(request.getScheme());
      setCookie(request, response, name, value, "/", isSecure, expiry, HttpCookie.PRIORITY.HIGH);
   }

   private static void setCookie(
      HttpServletRequest request,
      HttpServletResponse response,
      String name,
      String value,
      String path,
      boolean isSecure,
      int maxAge,
      HttpCookie.PRIORITY priority
   ) {
      HttpCookie cookie = new HttpCookie(name, value);
      if (isSecure) {
         cookie.setSecure(true);
         UserAgent ua = ((SecurityRequestWrapper)request).getUserAgent();
         if (ua != null && !ua.isSameSiteNoneIncompatibleClient()) {
            cookie.setSameSite(HttpCookie.SAMESITE.NONE.getValue());
         }
      }

      cookie.setPath(path);
      cookie.setMaxAge(maxAge);
      cookie.setPriority(priority);
      response.addHeader("Set-Cookie", cookie.generateCookie());
   }

   static byte[] getPayloadEncryptionKey(HttpServletRequest request) throws Exception {
      return getPayloadEncryptionKey(request, request.getHeader("Waf-Encryption-Key"));
   }

   static byte[] getPayloadEncryptionKey(HttpServletRequest request, String payloadEncryptionKey) throws Exception {
      String privateKey = getPayloadEncryptionServerPrivateKey(request);
      byte[] encryptionKey = EncryptUtil.decryptEncryptionKey(payloadEncryptionKey, privateKey);
      SecurityFilterProperties sfp = SecurityFilterProperties.getInstance(request);
      return EncryptUtil.checkValidityAndGetEncryptionKey(
         encryptionKey, sfp.isEnablePayloadEncryptionKeyTimeout(), sfp.getPayloadEncryptionKeyTimeOutInMillis()
      );
   }

   static String getPayloadEncryptionServerPrivateKey(HttpServletRequest request) {
      return getPayloadEncryptionServerPrivateKey(request, SecurityFilterProperties.getInstance(request));
   }

   static String getPayloadEncryptionServerPrivateKey(HttpServletRequest request, SecurityFilterProperties filterConfig) {
      String privateKey = null;
      String serverKeyId = getPayloadEncryptionServerIdFromHeader(request);
      if (serverKeyId == null) {
         serverKeyId = getCookie(request, "_zwaf_enc_serverid");
      }

      try {
         privateKey = filterConfig.getPayloadEncryptionKeyManager().getServerPrivateKey(request, serverKeyId, null);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while fetching server private key for id : {0}, Error :{1}", new Object[]{serverKeyId, var5.getMessage()});
      }

      if (privateKey == null) {
         throw new IAMSecurityException("PAYLOAD_ENCRYPTION_KEY_NOT_FOUND");
      } else {
         return privateKey;
      }
   }

   static String getPayloadEncryptionIdFromHeader(HttpServletRequest request) {
      return request.getHeader("Waf-Encryption-Id");
   }

   static String[] getPayloadEncryptionIds(String keyId) {
      if (keyId != null && keyId.startsWith("ZWafId-")) {
         keyId = keyId.substring("ZWafId-".length());
         return keyId.split("-cid-");
      } else {
         return null;
      }
   }

   static String getPayloadEncryptionServerIdFromHeader(HttpServletRequest request) {
      String headerValue = getPayloadEncryptionIdFromHeader(request);
      String[] keyIds = getPayloadEncryptionIds(headerValue);
      return keyIds != null ? keyIds[0] : headerValue;
   }

   static long getRequestContentLength(HttpServletRequest request) {
      long length = request.getContentLength();
      if (length > 0L) {
         return length;
      } else {
         String lengthStr = request.getHeader("Content-Length");
         if (isValid(lengthStr)) {
            length = Long.parseLong(lengthStr);
         }

         return length;
      }
   }

   public static Object[] encryptFilestream(BufferedOutputStream out, HttpServletRequest request, SecurityFilterProperties securityFilterProperties) throws Exception {
      return EncryptUtil.encryptFilestream(out, ResponseUtil.getPayloadEncryptionClientPublicKey(request, securityFilterProperties));
   }

   public static InputStream decryptFilestream(BufferedInputStream in, HttpServletRequest request, SecurityFilterProperties securityFilterProperties) throws Exception {
      String privateKey = getPayloadEncryptionServerPrivateKey(request, securityFilterProperties);
      byte[] encryptionKey = EncryptUtil.decryptEncryptionKey(request.getHeader("Waf-Encryption-Key"), privateKey);
      encryptionKey = EncryptUtil.checkValidityAndGetEncryptionKey(
         encryptionKey, securityFilterProperties.isEnablePayloadEncryptionKeyTimeout(), securityFilterProperties.getPayloadEncryptionKeyTimeOutInMillis()
      );
      return EncryptUtil.decryptFilestream(in, encryptionKey);
   }

   static long getMaxLengthFromInputStreamRule(HttpServletRequest request, ParameterRule inputStreamRule, ActionRule actionRule) {
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      return actionRule != null
            && actionRule.isRequestPartialPayloadEncryptionEnabled()
            && filterProps.getSecurityProvider().isEnabledPayloadEncryption(request, "zoho-inputstream")
         ? getRequestContentLength(request)
         : inputStreamRule.getMaxLength();
   }

   public static String getCSPReportURI() {
      if (WAFAgentProxy.isInstanceInitialised()) {
         try {
            return WAFAgentProxy.getInstance().getApiHttpResponseCSPReportURI();
         } catch (WAFAgentException var1) {
            LOGGER.log(Level.SEVERE, "Unexpected agent exception caught. Ex: {0}", var1.getMessage());
         }
      }

      return null;
   }

   public static void validateXMLWithXSD(File xmlFile, Source xsdSource) {
      SchemaFactory factory = SchemaFactory.newInstance("http://www.w3.org/2001/XMLSchema");

      try {
         Schema schema = factory.newSchema(xsdSource);
         Validator validator = schema.newValidator();
         validator.validate(new StreamSource(xmlFile));
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Schema validation failed, File: {0}, Exception: {1}", new Object[]{xmlFile.getName(), var5.getMessage()});
         throw new IAMSecurityException("XML_VALIDATION_ERROR");
      }
   }

   static {
      for (String pattern : PATH_TRAVERSAL_PREFIX_PATTERNS) {
         PATH_TRAVERSAL_PATTERNS.add(pattern);
         PATH_TRAVERSAL_PATTERNS.add(pattern.replace("/", "\\"));
      }

      for (String pattern : PATH_TRAVERSAL_SUFFIX_PATTERNS) {
         PATH_TRAVERSAL_PATTERNS.add(pattern);
         PATH_TRAVERSAL_PATTERNS.add(pattern.replace("/", "\\"));
      }

      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      String ceClassName = "com.zoho.logs.logclient.LogClientThreadLocal";

      try {
         isLogClientThreadLocalClassLoaded = cl.loadClass(ceClassName) != null;
         LOGGER.log(Level.WARNING, "LogClientThreadLocalClass Loaded Successfully. Class Name : {0} ", new Object[]{ceClassName});
      } catch (ClassNotFoundException var3) {
         LOGGER.log(Level.WARNING, "Unable to Load LogClientThreadLocalClass . Class Name : {0}, Exception {1}", new Object[]{ceClassName, var3});
      }

      WAF_SCHEDULER = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
         @Override
         public Thread newThread(Runnable r) {
            Thread thread = new Thread(r, "waf_scheduler");
            thread.setDaemon(true);
            return thread;
         }
      });
      numberOfRedirectCounts = new ThreadLocal<>();
      CHARACTERS_TO_ESCAPE = new BitSet(128);
      CHARACTERS_TO_ESCAPE.set(32);
      CHARACTERS_TO_ESCAPE.set(34);
      CHARACTERS_TO_ESCAPE.set(96);
      CHARACTERS_TO_ESCAPE.set(60);
      CHARACTERS_TO_ESCAPE.set(62);
      CHARACTERS_TO_ESCAPE.set(123);
      CHARACTERS_TO_ESCAPE.set(125);
      CHARACTERS_TO_ESCAPE.set(124);
      CHARACTERS_TO_ESCAPE.set(92);
      CHARACTERS_TO_ESCAPE.set(94);
      CHARACTERS_TO_ESCAPE.set(126);
      CHARACTERS_TO_ESCAPE.set(91);
      CHARACTERS_TO_ESCAPE.set(93);
      CHARACTERS_TO_ESCAPE.set(127);

      for (int c = 0; c < 32; c++) {
         CHARACTERS_TO_ESCAPE.set(c);
      }

      CHAR_ARRAY = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F'};
      keyFactory = null;
      currentWebAppName = new ZSecThreadLocal<>();
      CSRFTOKENTOTICKETMAP = new LRUCacheMap<>(1000, 1000, 1, TimeUnit.HOURS);
      confDirPath = null;
   }

   static class ProxyAuthenticator extends java.net.Authenticator {
      private String usna;
      private String password;

      public ProxyAuthenticator(String u, String pass) {
         this.usna = u;
         this.password = pass;
      }

      @Override
      protected PasswordAuthentication getPasswordAuthentication() {
         return RequestorType.PROXY == this.getRequestorType()
               && "http".equalsIgnoreCase(this.getRequestingProtocol())
               && SecurityUtil.isProxyRequestingHostMatched(this.getRequestingHost())
               && SecurityFilterProperties.proxyPort == this.getRequestingPort()
            ? new PasswordAuthentication(this.usna, this.password.toCharArray())
            : super.getPasswordAuthentication();
      }
   }

   public static enum SENSITIVE_PARAM_TYPE {
      CSRF,
      SECRET;
   }

   public static enum SystemAuthType {
      ISC("ISC"),
      INTERDC("INTERDC");

      private String value;

      private SystemAuthType(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }

   static enum TIME_UNIT {
      D,
      H,
      M,
      S,
      MS;
   }

   public static enum WafAgentUrls {
      CLEAN_LIVE_WINDOW_COUNT("/waf-agent/clean-live-window-count");

      private String path;

      private WafAgentUrls(String path) {
         this.path = path;
      }

      public String getPath() {
         return this.path;
      }
   }

   public static enum ZSEC_CUSTOM_REQUEST_ATTRIBUTES {
      LIVE_WINDOW_THROTTLES_KEY_MAP;
   }
}
