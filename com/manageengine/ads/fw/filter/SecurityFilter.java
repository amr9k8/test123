package com.manageengine.ads.fw.filter;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.security.SecurityManager;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLDecoder;
import java.security.spec.AlgorithmParameterSpec;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class SecurityFilter {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static JSONObject filterParams = new JSONObject();
   private static boolean isCSRFAvailable;
   private static boolean isResponseHeadersEnabled;

   public static void init(FilterConfig filterConfig, JSONObject filterParamsObj) throws ServletException {
      try {
         filterParams = filterParamsObj;
         SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
         SecurityManager.init(filterParams);
         if (FeatureUtil.isFeatureEnabled("RESPONSE_HEADERS") && sslImpl.isSSLEnabled()) {
            isResponseHeadersEnabled = true;
         }

         isCSRFAvailable = filterParams.has("IS_CSRF_ENABLED") && filterParams.optString("IS_CSRF_ENABLED").equalsIgnoreCase("true");
         if (isCSRFAvailable) {
            throw new Exception(
               "CSRF security filter removed from MEONE Framework. Please migrate to Zoho Security Filter. Refer MEONEFW release notes for info"
            );
         }
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in SecurityFilter: init():", (Throwable)var3);
      }
   }

   private static void setSecurityTags(HttpServletRequest hreq) {
      try {
         HttpSession session = hreq.getSession();
         String securityToken = null;
         String referer = hreq.getHeader("Referer");
         if (hreq.getParameterMap().containsKey("ADS_SECURITY_TOKEN")) {
            securityToken = hreq.getParameter("ADS_SECURITY_TOKEN");
         } else if (session.getAttribute("ADS_SECURITY_TOKEN") == null && referer != null && referer.contains("ADS_SECURITY_TOKEN")) {
            securityToken = getParamValue(referer, "ADS_SECURITY_TOKEN");
         }

         if (securityToken != null && !hreq.getParameterMap().containsKey("APPSPANE_PRODUCT_NAME")) {
            session.removeAttribute("APPSPANE_PRODUCT_NAME");
         }

         if (securityToken != null) {
            session.removeAttribute("REVERSE_PROXY_TAG_NAME");
            if (isSecurityCheckPassed(securityToken)) {
               session.setAttribute("ADS_SECURITY_TOKEN", securityToken);
            }
         }

         if (hreq.getParameterMap().containsKey("APPSPANE_PRODUCT_NAME")) {
            session.setAttribute("APPSPANE_PRODUCT_NAME", hreq.getParameter("APPSPANE_PRODUCT_NAME"));
            if (hreq.getParameterMap().containsKey("REVERSE_PROXY_TAG_NAME")) {
               session.setAttribute("REVERSE_PROXY_TAG_NAME", hreq.getParameter("REVERSE_PROXY_TAG_NAME"));
               if (hreq.getParameterMap().containsKey("REVERSE_PROXY_RESET_TAG")) {
                  session.setAttribute("REVERSE_PROXY_RESET_TAG", Boolean.valueOf(hreq.getParameter("REVERSE_PROXY_RESET_TAG")));
               }
            }
         } else if (referer != null && referer.contains("APPSPANE_PRODUCT_NAME")) {
            session.setAttribute("APPSPANE_PRODUCT_NAME", getParamValue(referer, "APPSPANE_PRODUCT_NAME"));
            if (referer.contains("REVERSE_PROXY_TAG_NAME")) {
               session.setAttribute("REVERSE_PROXY_TAG_NAME", getParamValue(referer, "REVERSE_PROXY_TAG_NAME"));
            }
         }
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in SecurityFilter setSecurityTags", (Throwable)var4);
      }
   }

   public static boolean doAction(
      ServletRequest request, ServletResponse response, JSONObject config, JSONObject featureDetails, String reqURI, FilterChain filterChain
   ) throws IOException, ServletException {
      HttpServletRequest hreq = (HttpServletRequest)request;
      HttpServletResponse hres = (HttpServletResponse)response;
      HttpSession session = hreq.getSession();
      String productName = "";
      String reverseProxyTag = null;
      Boolean reverseProxyResetTag = false;
      String domainURL = "";

      try {
         setSecurityTags(hreq);
         JSONObject security = featureDetails.has("CLICK_JACKING") ? featureDetails.getJSONObject("CLICK_JACKING") : new JSONObject();
         boolean allowSecurityCheck = true;
         String excludeUrlPattern = filterParams.optString("CLICK_JACKING_EXCLUDE_URL_PATTERN", null);
         if (excludeUrlPattern != null && Pattern.matches(excludeUrlPattern, reqURI)) {
            allowSecurityCheck = false;
         }

         productName = (String)session.getAttribute("APPSPANE_PRODUCT_NAME");
         if ((isResponseHeadersEnabled || security.has("IS_ENABLED") && security.getBoolean("IS_ENABLED") && allowSecurityCheck)
            && productName != null
            && !productName.isEmpty()) {
            reverseProxyTag = (String)session.getAttribute("REVERSE_PROXY_TAG_NAME");
            reverseProxyResetTag = session.getAttribute("REVERSE_PROXY_RESET_TAG") != null ? (Boolean)session.getAttribute("REVERSE_PROXY_RESET_TAG") : false;
            domainURL = SecurityManager.getAllowedDomainsUrlString(productName, reverseProxyTag, reverseProxyResetTag, session);
         }

         if (isResponseHeadersEnabled) {
            SecurityManager.setResponseHeader(hres, domainURL);
         }

         if (security.has("IS_ENABLED")
            && security.getBoolean("IS_ENABLED")
            && allowSecurityCheck
            && !hres.containsHeader("X-FRAME-OPTIONS")
            && !hres.containsHeader("X-Frame-Options")) {
            if (productName != null && !productName.isEmpty()) {
               if (domainURL != null && !domainURL.isEmpty()) {
                  hres.addHeader("Content-Security-Policy", "frame-ancestors 'self' " + domainURL);
                  hres.addHeader("X-FRAME-OPTIONS", "SAMEORIGIN, allow-from " + domainURL);
               } else {
                  setDefaultClickJackingHeader(config, hres);
               }
            } else if (session.getAttribute("ADS_SECURITY_TOKEN") == null) {
               setDefaultClickJackingHeader(config, hres);
            }
         }
      } catch (Exception var16) {
         out.log(Level.INFO, "Exception in SecurityFilter doAction", (Throwable)var16);
      }

      return false;
   }

   private static void setDefaultClickJackingHeader(JSONObject config, HttpServletResponse hres) {
      if (config.has("X-FRAME-OPTION")) {
         if (!hres.containsHeader("X-FRAME-OPTIONS") && !hres.containsHeader("X-Frame-Options")) {
            hres.addHeader("X-FRAME-OPTIONS", config.optString("X-FRAME-OPTION", null));
         }
      } else if (!hres.containsHeader("X-FRAME-OPTIONS") && !hres.containsHeader("X-Frame-Options")) {
         hres.addHeader("X-FRAME-OPTIONS", "SAMEORIGIN");
      }
   }

   public static String getParamValue(String url, String paramName) throws UnsupportedEncodingException {
      int i = url.indexOf("?");
      Map<String, String> paramsMap = new HashMap<>();
      if (i > -1) {
         String searchURL = url.substring(url.indexOf("?") + 1);
         String[] params = searchURL.split("&");

         for (String param : params) {
            String[] temp = param.split("=");
            paramsMap.put(temp[0], temp.length > 1 ? URLDecoder.decode(temp[1], "UTF-8") : "");
         }
      }

      if (URI.create(url).getPath().endsWith("LoadFrame")
         && paramsMap.containsKey("frame_name")
         && paramsMap.get("frame_name").equalsIgnoreCase(CommonUtil.getProductName())
         && paramsMap.containsKey("src")) {
         return getParamValue(paramsMap.get("src"), paramName);
      } else {
         return paramsMap.get(paramName) == null ? "" : paramsMap.get(paramName);
      }
   }

   private static boolean isSecurityCheckPassed(String securityToken) {
      try {
         if (securityToken != null && !securityToken.isEmpty() && Base64.isBase64(securityToken)) {
            securityToken = decrypt(securityToken);
            JSONObject accessToken = new JSONObject(securityToken);
            String appName = accessToken.optString("CUSTOM_SSO_APP_NAME", null);
            String tagName = accessToken.optString("CUSTOM_SSO_APP_TAG_NAME", null);
            Long productID = appName != null ? CommonUtil.getProductId(appName) : CommonUtil.getProductIdByTagName(tagName);
            if (CommonUtil.getProductName().equalsIgnoreCase(appName) || CommonUtil.getProductTagName().equalsIgnoreCase(tagName)) {
               return true;
            }

            Properties params = new Properties();
            params.put("ADS_SECURITY_TOKEN", securityToken);
            RestAPI api = new RestAPI();
            api.execute(productID, "SECURITY_TOKEN_VALIDATOR", params);
            String result = api.getResponseText();
            if (result.equalsIgnoreCase("success")) {
               return true;
            }
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in SecurityFilter isSecurityCheckPassed" + var8.getMessage());
      }

      return false;
   }

   private static String decrypt(String cipherText) throws Exception {
      Cipher decryptionCipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      String password = "adssecurity#6789";
      SecretKeySpec secretKey = new SecretKeySpec(password.getBytes(), "AES");
      AlgorithmParameterSpec paramSpec = new IvParameterSpec(password.getBytes());
      decryptionCipher.init(2, secretKey, paramSpec);
      byte[] decodedData = Base64.decodeBase64(cipherText.getBytes());
      byte[] decryptedData = decryptionCipher.doFinal(decodedData);
      return new String(decryptedData);
   }
}
