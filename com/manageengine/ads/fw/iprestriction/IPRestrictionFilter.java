package com.manageengine.ads.fw.iprestriction;

import com.manageengine.ads.fw.api.RestAPIFilter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.management.MBeanServer;
import javax.management.MBeanServerFactory;
import javax.management.ObjectName;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IPRestrictionFilter {
   protected static Boolean isEnabled = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static JSONObject ipSettings = null;
   public static IPRestrictionAdapter ipRestrictionAdapter = null;

   public static boolean doAction(HttpServletRequest request, HttpServletResponse response, JSONObject filterParams) {
      try {
         if (!isEnabled() && !IPRestrictionHandler.isForceIPRestrictionEnabled()) {
            return true;
         }

         String reqURI = request.getRequestURI();
         String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
         reqURI = reqURI.replace(contextPath, "");
         reqURI = reqURI.replace("//", "/");
         HttpSession session = request.getSession();
         if (ipRestrictionAdapter == null) {
            ipRestrictionAdapter = (IPRestrictionAdapter)ObjectFactory.getInstance().getImpl("IPRESTRICTION_IMPL_CLASS");
         }

         String url = getRedirectURL(request, filterParams);
         if (url != null) {
            if (RestAPIFilter.isAPIExposed(request, filterParams)) {
               RestAPIFilter.forwardJSONResponse("AT005", request, response);
               return false;
            }

            session.invalidate();
            if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))) {
               url = "/";
            }

            IPRestrictionHandler.redirectTo(request, response, url);
            return false;
         }

         url = filterParams.optString("IP_RESTRICTION_REDIRECT_URL", "/Unauthorized.do");
         String excludeURL = filterParams.optString("IP_RESTRICTION_EXCLUDE_URL_PATTERN", "");
         excludeURL = excludeURL + "|" + url;
         if (!Pattern.matches(excludeURL, reqURI) && isURLRestricted(request, filterParams)) {
            if (RestAPIFilter.isAPIExposed(request, filterParams)) {
               RestAPIFilter.forwardJSONResponse("AT005", request, response);
               return false;
            }

            String excludeHomeLink = filterParams.optString("IP_RESTRICTION_REDIRECTION_EXCLUDE_URL_PATTERN", "");
            if (Pattern.matches(excludeHomeLink, reqURI)) {
               session.setAttribute("DISABLE_HOME_LINK", true);
            }

            session.setAttribute("IS_URL_RESTRICTED", true);
            if (!"XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))) {
               url = excludeURL.substring(0, excludeURL.contains("|") ? excludeURL.indexOf("|") : excludeURL.length());
            }

            IPRestrictionHandler.redirectTo(request, response, url);
            return false;
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return true;
   }

   public static boolean isEnabled() {
      try {
         if (isEnabled == null) {
            isEnabled = IPRestrictionHandler.getSettings().getBoolean("IS_ENABLED");
         }
      } catch (JSONException var1) {
         logger.log(Level.INFO, null, var1);
      }

      return isEnabled;
   }

   public static String getRedirectURL(HttpServletRequest request, JSONObject filterParams) {
      String url = null;

      try {
         if (isLoopbackAddress(request)) {
            return null;
         }

         InetAddress reqAddr = InetAddress.getByName(request.getRemoteAddr());
         String reqURI = request.getRequestURI().replace(request.getContextPath(), "").replace("//", "/");
         String excludeURL = filterParams.optString("IP_RESTRICTION_EXCLUDE_URL_PATTERN", "");
         excludeURL = filterParams.has("IP_RESTRICTION_REDIRECT_URL") ? excludeURL + "|" + filterParams.get("IP_RESTRICTION_REDIRECT_URL") : excludeURL;
         if (Pattern.matches(excludeURL, reqURI)) {
            return null;
         }

         HttpSession session = request.getSession();
         if (IPRestrictionHandler.isForceIPRestrictionEnabled() && (ProxyUtil.isForwardedRequest(request) || !CommonUtil.isSameHost(request.getRemoteAddr()))) {
            session.setAttribute("IS_RESTRICTED", true);
            return excludeURL.substring(0, excludeURL.contains("|") ? excludeURL.indexOf("|") : excludeURL.length());
         }

         String enforcementIp = (String)session.getAttribute("ENFORCEMENT_IP");
         String ip = request.getRemoteAddr();
         if (enforcementIp == null) {
            session.setAttribute("ENFORCEMENT_IP", ip);
         } else if (!enforcementIp.equals(ip)) {
            session.removeAttribute("IS_RESTRICTED");
            session.setAttribute("ENFORCEMENT_IP", ip);
         }

         String exclusionPoint = filterParams.optString("IPRS_EXCLUDE_PATH", "");
         if (Pattern.matches(exclusionPoint, reqURI)) {
            session.setAttribute("IS_RESTRICTED", false);
            return null;
         }

         long lastUpdateTimestamp = IPRestrictionHandler.lastUpdateTimestamp;
         long userTimestamp = session.getAttribute("IPRS_TIMESTAMP") != null ? (Long)session.getAttribute("IPRS_TIMESTAMP") : 0L;
         if (userTimestamp == lastUpdateTimestamp && session.getAttribute("IS_RESTRICTED") != null) {
            if ((Boolean)session.getAttribute("IS_RESTRICTED")) {
               url = excludeURL.substring(0, excludeURL.contains("|") ? excludeURL.indexOf("|") : excludeURL.length());
            }
         } else if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isAnyLoadBalancingNode(request)) {
            session.setAttribute("IS_RESTRICTED", false);
         } else if (!IPRestrictionHandler.isLocalMachineAddress(reqAddr)
            && !isRequestFromIntegratedProduct(reqAddr)
            && !ipRestrictionAdapter.isOtherInternalRequest(reqAddr)) {
            if (isRestricted(request)) {
               session.setAttribute("IS_RESTRICTED", true);
               url = excludeURL.substring(0, excludeURL.contains("|") ? excludeURL.indexOf("|") : excludeURL.length());
            } else {
               session.setAttribute("IS_RESTRICTED", false);
            }
         } else if (isHeaderRestricted(request)) {
            session.setAttribute("IS_RESTRICTED", true);
            url = excludeURL.substring(0, excludeURL.contains("|") ? excludeURL.indexOf("|") : excludeURL.length());
         } else {
            session.setAttribute("IS_RESTRICTED", false);
         }

         session.setAttribute("IPRS_TIMESTAMP", lastUpdateTimestamp);
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occurred in getRedirectURL ", (Throwable)var14);
      }

      return url;
   }

   private static Boolean isLoopbackAddress(HttpServletRequest request) throws Exception {
      InetAddress reqAddr = InetAddress.getByName(getRemoteAddress(request));
      return reqAddr.isLoopbackAddress() || InetAddress.getLocalHost().equals(reqAddr);
   }

   public static boolean isRequestFromIntegratedProduct(InetAddress remoteAddress) {
      return IPRestrictionHandler.isIntegratedProductMachineAddress(remoteAddress);
   }

   public static String getProxyHeader(HttpServletRequest request) {
      String ip = null;

      try {
         ip = request.getHeader("X-Forwarded-For");
         if (ip == null) {
            ArrayList<String> headers = getCustomIPHeaders();
            if (headers != null) {
               for (String customHeader : headers) {
                  ip = request.getHeader(customHeader);
                  if (ip != null && ip.length() != 0) {
                     break;
                  }
               }
            }
         }

         return ip;
      } catch (Exception var5) {
         logger.log(Level.INFO, null, var5);
         return ip;
      }
   }

   public static boolean isRestricted(HttpServletRequest request) {
      boolean isAllowedIPs = true;

      try {
         String ip = getProxyHeader(request);
         if (ip != null) {
            ip = request.getRemoteAddr() + "," + ip;
         } else {
            ip = request.getRemoteAddr();
         }

         JSONObject ipSetting = IPRestrictionHandler.getSettings();
         isAllowedIPs = ipSetting.getBoolean("IS_ALLOWED_IPS");
         ArrayList<InetAddress> addresses = getAddresses(ip, isAllowedIPs);
         String addressStr = ipSetting.optString("IP_ADDRESS", null);
         JSONObject ipAddress = new JSONObject(addressStr);
         JSONArray uniqueAddresses = ipAddress.getJSONArray("uniqueAddress");
         JSONArray ipRanges = ipAddress.getJSONArray("ipRange");
         if (uniqueAddresses.length() == 0 && ipRanges.length() == 0) {
            return false;
         }

         if (ipSetting.getBoolean("IS_ALLOWED_IPS") && ipSetting.has("IS_URL_ENABLED") && ipSetting.getBoolean("IS_URL_ENABLED")) {
            JSONObject urlIPAddress = new JSONObject(ipSetting.optString("URL_IP_ADDRESS", new JSONObject().toString()));
            JSONArray urlIPRange = urlIPAddress.getJSONArray("ipRange");

            for (int i = 0; i < urlIPRange.length(); i++) {
               ipRanges.put(urlIPRange.getJSONObject(i));
            }

            ipAddress.put("ipRange", ipRanges);
            addressStr = ipAddress.toString();
         }

         if (IPRestrictionHandler.isIPMatches(addresses, addressStr)) {
            return !isAllowedIPs;
         }
      } catch (JSONException var12) {
         logger.log(Level.INFO, null, var12);
      }

      return isAllowedIPs;
   }

   public static boolean isHeaderRestricted(HttpServletRequest request) {
      boolean isAllowedIPs = true;

      try {
         String ip = getProxyHeader(request);
         if (ip == null) {
            return false;
         }

         JSONObject ipSetting = IPRestrictionHandler.getSettings();
         isAllowedIPs = ipSetting.getBoolean("IS_ALLOWED_IPS");
         ArrayList<InetAddress> addresses = getAddresses(ip, isAllowedIPs);
         String addressStr = ipSetting.optString("IP_ADDRESS", null);
         JSONObject ipAddress = new JSONObject(addressStr);
         JSONArray uniqueAddresses = ipAddress.getJSONArray("uniqueAddress");
         JSONArray ipRanges = ipAddress.getJSONArray("ipRange");
         if (uniqueAddresses.length() == 0 && ipRanges.length() == 0) {
            return false;
         }

         if (ipSetting.getBoolean("IS_ALLOWED_IPS") && ipSetting.has("IS_URL_ENABLED") && ipSetting.getBoolean("IS_URL_ENABLED")) {
            JSONObject urlIPAddress = new JSONObject(ipSetting.optString("URL_IP_ADDRESS", new JSONObject().toString()));
            JSONArray urlIPRange = urlIPAddress.getJSONArray("ipRange");

            for (int i = 0; i < urlIPRange.length(); i++) {
               ipRanges.put(urlIPRange.getJSONObject(i));
            }

            ipAddress.put("ipRange", ipRanges);
            addressStr = ipAddress.toString();
         }

         if (IPRestrictionHandler.isIPMatches(addresses, addressStr)) {
            return !isAllowedIPs;
         }
      } catch (JSONException var12) {
         logger.log(Level.INFO, null, var12);
      }

      return isAllowedIPs;
   }

   public static ArrayList<InetAddress> getAddresses(String ip, boolean isAllowedIPs) {
      if (isAllowedIPs) {
         ip = ip.substring(0, ip.contains(",") ? ip.indexOf(",") : ip.length());
      }

      ArrayList<InetAddress> addr = new ArrayList<>();

      try {
         String ipv4Pattern = "((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*";
         Pattern VALID_IPV4_PATTERN = Pattern.compile(ipv4Pattern, 2);
         if (ip.contains(",")) {
            Pattern commaSeparatedValuesPattern = Pattern.compile("\\s*,\\s*");
            String[] remoteIpHeaderValue = commaSeparatedValuesPattern.split(ip);

            for (String addrStr : remoteIpHeaderValue) {
               Matcher mp = VALID_IPV4_PATTERN.matcher(addrStr);
               if (mp.matches()) {
                  addrStr = mp.group(1);
               }

               addr.add(InetAddress.getByName(addrStr));
            }
         } else {
            Matcher mp = VALID_IPV4_PATTERN.matcher(ip);
            if (mp.matches()) {
               ip = mp.group(1);
            }

            addr.add(InetAddress.getByName(ip));
         }
      } catch (Exception var13) {
         ip = ip.substring(0, ip.contains(",") ? ip.indexOf(",") : ip.length());

         try {
            addr.add(InetAddress.getByName(ip));
         } catch (UnknownHostException var12) {
            logger.log(Level.INFO, null, var12);
         }

         var13.printStackTrace();
      }

      return addr;
   }

   public static ArrayList<String> getCustomIPHeaders() {
      ArrayList<String> list = null;
      MBeanServer mBeanServer = MBeanServerFactory.findMBeanServer(null).get(0);
      Set<ObjectName> namesSet = null;

      try {
         namesSet = mBeanServer.queryNames(new ObjectName("*:type=Valve,name=RemoteIpValve,*"), null);
         if (!namesSet.isEmpty()) {
            list = new ArrayList<>();
            Iterator<ObjectName> itr = namesSet.iterator();

            while (itr.hasNext()) {
               String header = (String)mBeanServer.getAttribute(itr.next(), "remoteIpHeader");
               list.add(header);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, null, var5);
      }

      return list;
   }

   public static boolean isURLRestricted(HttpServletRequest request, JSONObject filterParams) {
      try {
         String reqURI = request.getRequestURI().replace(request.getContextPath(), "").replace("//", "/");
         HttpSession session = request.getSession();
         ipSettings = IPRestrictionHandler.getSettings();
         boolean isURLEnabled = ipSettings.has("IS_URL_ENABLED") ? ipSettings.getBoolean("IS_URL_ENABLED") : false;
         boolean isAllowedIPs = ipSettings.getBoolean("IS_ALLOWED_IPS");
         if (isURLEnabled && isAllowedIPs) {
            InetAddress reqAddr = InetAddress.getByName(request.getRemoteAddr());
            String ip = getProxyHeader(request);
            if (!IPRestrictionHandler.isLocalMachineAddress(reqAddr)
               && !isRequestFromIntegratedProduct(reqAddr)
               && !ipRestrictionAdapter.isOtherInternalRequest(reqAddr)) {
               if (ip != null) {
                  ip = request.getRemoteAddr() + "," + ip;
               } else {
                  ip = request.getRemoteAddr();
               }
            } else if (ip == null) {
               return false;
            }

            ArrayList<InetAddress> addresses = getAddresses(ip, isAllowedIPs);
            String urlAddressStr = ipSettings.optString("URL_IP_ADDRESS", null);
            String ipRestrictionURL = filterParams.optString("IP_RESTRICTION_URL", "/RestAPI/WC/IPRestriction");
            return urlBasedIPCheck(addresses, urlAddressStr, reqURI, isAllowedIPs, ipRestrictionURL);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in isURLRestricted()", (Throwable)var11);
      }

      return false;
   }

   private static boolean isRestrictedURL(JSONArray urls, String requestURI) throws Exception {
      requestURI = requestURI.replace("//", "/");
      if (urls != null && urls.length() != 0) {
         for (int i = 0; i < urls.length(); i++) {
            String url = urls.optString(i, null);
            if (Pattern.matches(url, requestURI)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static Boolean isIPInRange(ArrayList<InetAddress> addresses, String fromIP, String toIP) {
      try {
         for (InetAddress addr : addresses) {
            if (IPRestrictionHandler.isIPInRange(InetAddress.getByName(fromIP), InetAddress.getByName(toIP), addr)) {
               return true;
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, null, var5);
      }

      return false;
   }

   private static boolean urlBasedIPCheck(ArrayList<InetAddress> addresses, String addressStr, String requestURI, Boolean isAllowedIPs, String ipRestrictionURL) {
      requestURI = requestURI.replace("//", "/");

      try {
         JSONObject ipAddresses = new JSONObject(addressStr);
         JSONArray ipRanges = ipAddresses.getJSONArray("ipRange");
         JSONArray urls = ipAddresses.getJSONArray("urls");
         urls.put(ipRestrictionURL);
         boolean urlMatch = isRestrictedURL(urls, requestURI);

         for (int i = 0; i < ipRanges.length(); i++) {
            boolean ipMatch = isIPInRange(addresses, ipRanges.getJSONObject(i).optString("fromIP", null), ipRanges.getJSONObject(i).optString("toIP", null));
            if (ipMatch && urlMatch) {
               return false;
            }
         }

         if (urlMatch) {
            return true;
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, null, var11);
      }

      return false;
   }

   public static String getRemoteAddress(HttpServletRequest request) {
      String remoteIP = request.getRemoteAddr();
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         remoteIP = ClusterUtil.getRemoteAddr(request);
      }

      return remoteIP;
   }

   public static boolean isLocalMachineAddress(InetAddress reqAddr) {
      return IPRestrictionHandler.isLocalMachineAddress(reqAddr);
   }
}
