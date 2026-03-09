package com.manageengine.ads.fw.iprestriction;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterWideChangeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.startup.util.ServerHandler;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IPRestrictionHandler {
   protected static long lastUpdateTimestamp = 0L;
   private static final String IP_RESTRICTION_TABLE_NAME = "ADSIPRestriction";
   public static final String REMOTEIP_VALVE_CLASS_ATTRIB_NAME = "className";
   public static final String REMOTEIP_VALVE_CLASS_ATTRIB_VALUE = "org.apache.catalina.valves.RemoteIpValve";
   public static final String REMOTEIP_VALVE_INTERNAL_PROXIES = "internalProxies";
   public static final String REMOTEIP_VALVE_TRUSTED_PROXIES = "trustedProxies";
   private static Boolean isForceIPRestrictionEnabled = null;
   private static final String REMOTEIP_VALVE_PROTOCOL_HEADER = "protocolHeader";
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static IPRestrictionAdapter ipRestrictionAdapter = null;

   public static JSONArray getIntegProductSettings() {
      JSONArray ipDetails = new JSONArray();
      JSONObject productDetails = null;
      Long productID = 0L;

      try {
         String tableName = "ADSFeatures";
         Criteria criteria = new Criteria(new Column(tableName, "FEATURE_NAME"), "IP_RESTRICTION", 0);
         criteria = criteria.and(new Criteria(new Column(tableName, "IS_ENABLED"), true, 0));
         DataObject dO = CommonUtil.getPersistence().get(tableName, criteria);
         dO.sortRows(tableName, new SortColumn[]{new SortColumn(new Column(tableName, "PRODUCT_ID"), true)});
         Iterator itr = dO.getRows(tableName, (Criteria)null);

         while (itr.hasNext()) {
            productDetails = null;
            Row row = (Row)itr.next();
            productID = (Long)row.get("PRODUCT_ID");
            if (productID.equals(CommonUtil.getProductId())) {
               JSONObject ipSettings = getSettings();
               ipSettings.put("ACCESSED_PRODUCT", true);
               ipDetails.put(ipSettings);
            } else {
               try {
                  Properties params = new Properties();
                  RestAPI api = new RestAPI();
                  api.execute(productID, "GET_IP_RESTRICTION_SETTINGS", params);
                  productDetails = api.getResponseJSON();
               } catch (Exception var10) {
                  logger.log(Level.INFO, "Exception caught in RestAPI execution", var10.getMessage());
                  if (!var10.getMessage().contains("00000006")) {
                     productDetails = new JSONObject();
                     productDetails.put("PRODUCT_NAME", CommonUtil.getProductName(productID));
                     productDetails.put("PRODUCT_ID", productID);
                     productDetails.put("COMPONENT_NAME", CommonUtil.getProductDisplayName(productID));
                     productDetails.put("STATUS", "ads.admin.logonsettings.status.unavailable");
                     productDetails.put("HAS_ERROR", true);
                     productDetails.put("IP_ADDRESS", "{\"uniqueAddress\":[],\"ipRange\":[]}");
                     productDetails.put("IS_ENABLED", false);
                     productDetails.put("IS_URL_ENABLED", false);
                     productDetails.put("IS_ALLOWED_IPS", true);
                     productDetails.put("IS_URL_BASED", false);
                  }
               }
            }

            if (productDetails != null) {
               if (!productDetails.has("COMPONENT_NAME")) {
                  productDetails.put("PRODUCT_NAME", CommonUtil.getProductName(productID));
                  productDetails.put("PRODUCT_ID", productID);
                  productDetails.put("COMPONENT_NAME", CommonUtil.getProductDisplayName(productID));
                  if (RestAPIUtil.isAuthorizationFailed(productDetails)) {
                     productDetails.put("STATUS", "ads.admin.logonsettings.status.unauthorized");
                  } else {
                     productDetails.put("STATUS", "ads.admin.logonsettings.status.communicationfailed");
                  }

                  productDetails.put("HAS_ERROR", true);
                  productDetails.put("IP_ADDRESS", "{\"uniqueAddress\":[],\"ipRange\":[]}");
                  productDetails.put("IS_ENABLED", false);
                  productDetails.put("IS_URL_ENABLED", false);
                  productDetails.put("IS_ALLOWED_IPS", true);
                  productDetails.put("IS_URL_BASED", false);
               }

               ipDetails.put(productDetails);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception while retrieving from ADSProducts ", (Throwable)var11);
      }

      return ipDetails;
   }

   public static JSONObject getSettings() {
      JSONObject ipSettings = new JSONObject();

      try {
         ipSettings.put("PRODUCT_NAME", CommonUtil.getProductName());
         ipSettings.put("PRODUCT_ID", CommonUtil.getProductId());
         ipSettings.put("COMPONENT_NAME", CommonUtil.getProductDisplayName());
         ipSettings.put("HAS_ERROR", false);
         ipSettings.put("IS_URL_BASED", true);
         DataObject obj = CommonUtil.getPersistence().get("ADSIPRestriction", (Criteria)null);
         if (obj != null && !obj.isEmpty()) {
            Row row = obj.getFirstRow("ADSIPRestriction");
            if (row != null) {
               ipSettings.put("IP_ADDRESS", row.get("IP_ADDRESS"));
               if (row.get("IP_ADDRESS") == null) {
                  ipSettings.put("IP_ADDRESS", "{\"uniqueAddress\":[],\"ipRange\":[]}");
               }

               ipSettings.put("URL_IP_ADDRESS", row.get("URL_ALLOWED_IP_ADDRESS"));
               if (row.get("URL_ALLOWED_IP_ADDRESS") == null) {
                  ipSettings.put("URL_IP_ADDRESS", "{\"urls\":[],\"ipRange\":[]}");
               }

               ipSettings.put("IS_ALLOWED_IPS", row.get("IS_ALLOWED_IPS"));
               ipSettings.put("IS_ENABLED", row.get("IS_ENABLED"));
               ipSettings.put("IS_URL_ENABLED", row.get("IS_URL_BASED_ENABLED"));
               JSONObject ipaddr = new JSONObject(ipSettings.optString("IP_ADDRESS", new JSONObject().toString()));
               JSONObject urlIPAddress = new JSONObject(ipSettings.optString("URL_IP_ADDRESS", new JSONObject().toString()));
               if (ipaddr.getJSONArray("uniqueAddress").length() == 0
                  && ipaddr.getJSONArray("ipRange").length() == 0
                  && urlIPAddress.getJSONArray("ipRange").length() == 0) {
                  ipSettings.put("STATUS", "ads.admin.logonsettings.status.nodata");
               } else {
                  ipSettings.put("STATUS", "-");
               }
            }
         } else {
            ipSettings.put("IP_ADDRESS", "{\"uniqueAddress\":[],\"ipRange\":[]}");
            ipSettings.put("IS_ALLOWED_IPS", true);
            ipSettings.put("IS_URL_BASED", true);
            ipSettings.put("IS_URL_ENABLED", false);
            ipSettings.put("URL_IP_ADDRESS", "{\"urls\":[],\"ipRange\":[]}");
            ipSettings.put("IS_ENABLED", false);
            ipSettings.put("STATUS", "ads.admin.logonsettings.status.nodata");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while retrieving ip address from DB.", (Throwable)var5);
      }

      return ipSettings;
   }

   public static JSONObject saveSettings(JSONObject ipSetting) {
      JSONObject result = new JSONObject();
      String error = "";
      Long productId = null;
      Boolean isAllowedIps = null;
      Boolean isEnabled = null;
      Boolean isUrlEnabled = null;
      String ipAddress = null;
      String urlIPAddress = null;

      try {
         String productName = ipSetting.optString("PRODUCT_NAME", null);
         if (!StrUtil.isEmpty(productName)) {
            productId = CommonUtil.getProductId(productName);
         } else {
            productId = ipSetting.has("PRODUCT_ID") ? ipSetting.getLong("PRODUCT_ID") : null;
         }

         if (Objects.equals(productId, CommonUtil.getProductId())) {
            if (ipSetting.has("IP_ADDRESS")) {
               isAllowedIps = ipSetting.getBoolean("IS_ALLOWED_IPS");
               JSONArray ipRange = ipSetting.getJSONObject("IP_ADDRESS").getJSONArray("ipRange");
               result = isValidIPRange(ipRange);
               if (result.has("eSTATUS")) {
                  return result;
               }

               JSONArray uniqueAddress = ipSetting.getJSONObject("IP_ADDRESS").getJSONArray("uniqueAddress");
               result = isValidIndividualIPs(uniqueAddress);
               if (result.has("eSTATUS")) {
                  return result;
               }

               isUrlEnabled = ipSetting.has("IS_URL_ENABLED") ? ipSetting.getBoolean("IS_URL_ENABLED") : false;
               if (isAllowedIps && isUrlEnabled) {
                  ipRange = ipSetting.getJSONObject("URL_IP_ADDRESS").getJSONArray("ipRange");
                  result = isValidIPRange(ipRange);
                  if (result.has("eSTATUS")) {
                     return result;
                  }

                  JSONArray urls = ipSetting.getJSONObject("URL_IP_ADDRESS").getJSONArray("urls");
                  result = isValidURLs(urls);
                  if (result.has("eSTATUS")) {
                     return result;
                  }

                  urlIPAddress = ipSetting.optString("URL_IP_ADDRESS", null);
               }

               ipAddress = ipSetting.optString("IP_ADDRESS", null);
            }

            isEnabled = ipSetting.getBoolean("IS_ENABLED");

            try {
               DataObject obj = CommonUtil.getPersistence().get("ADSIPRestriction", (Criteria)null);
               if (obj != null) {
                  if (ipAddress == null && obj.isEmpty() && !isEnabled) {
                     return result;
                  }

                  Row row = obj.isEmpty() ? new Row("ADSIPRestriction") : obj.getFirstRow("ADSIPRestriction");
                  if (ipAddress != null) {
                     row.set("IP_ADDRESS", ipAddress);
                     row.set("IS_ALLOWED_IPS", isAllowedIps);
                     row.set("IS_URL_BASED_ENABLED", isUrlEnabled);
                     row.set("URL_ALLOWED_IP_ADDRESS", urlIPAddress);
                  }

                  row.set("IS_ENABLED", isEnabled);
                  if (obj.isEmpty()) {
                     row.set("ID", 1L);
                     obj.addRow(row);
                     CommonUtil.getPersistence().add(obj);
                  } else {
                     obj.updateRow(row);
                     CommonUtil.getPersistence().update(obj);
                  }

                  lastUpdateTimestamp = System.currentTimeMillis();
               }

               enableRemoteIPValve();
            } catch (Exception var13) {
               error = "ads.admin.logonsettings.message.dbfailure";
               logger.log(Level.INFO, "Exception while saving details to DB.", (Throwable)var13);
            }
         } else {
            Properties params = new Properties();
            params.put("ipDetails", ipSetting);
            RestAPI api = new RestAPI();
            api.execute(productId, "SAVE_IP_RESTRICTION_SETTINGS", params);
            error = api.getResponseJSON().optString("eSTATUS", null);
         }
      } catch (Exception var14) {
         error = "ads.admin.logonsettings.status.unavailable";
         logger.log(Level.INFO, "Exception while retrieving from ADSProducts ", (Throwable)var14);
      }

      try {
         if (error.isEmpty()) {
            IPRestrictionFilter.isEnabled = null;
            if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive()) {
               ClusterWideChangeHandler.castIPRestrictionConfig(lastUpdateTimestamp);
            }
         }

         if (isEnabled != null && isEnabled && ipSetting.has("IP_ADDRESS") && error.isEmpty()) {
            result.put("sSTATUS", "ads.admin.logonsettings.message.success");
         }

         if (isEnabled != null && isEnabled && !ipSetting.has("IP_ADDRESS")) {
            result.put("sSTATUS", "ads.admin.logonsettings.message.enable");
         } else if (isEnabled != null && !isEnabled) {
            result.put("sSTATUS", "ads.admin.logonsettings.message.disable");
         } else {
            result.put("eSTATUS", error);
         }
      } catch (JSONException var15) {
         logger.log(Level.INFO, null, var15);
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return result;
   }

   public static JSONObject isValidIPRange(JSONArray ipRange) throws Exception {
      JSONObject result = new JSONObject();

      for (int i = 0; i < ipRange.length(); i++) {
         String fromIP = ipRange.getJSONObject(i).optString("fromIP", null);
         String toIP = ipRange.getJSONObject(i).optString("toIP", null);
         if (fromIP != null && toIP != null) {
            if (!ConnectionUtil.isValidIPV4(fromIP, false) || !ConnectionUtil.isValidIPV4(toIP, false)) {
               result.put("eSTATUS", "ads.admin.logonsettings.message.invalidiprange");
               return result;
            }

            if (!isSmallerIP(fromIP, toIP)) {
               result.put("eSTATUS", "ads.admin.logonsettings.message.smalleripaddress");
               return result;
            }
         }
      }

      return result;
   }

   public static JSONObject isValidIndividualIPs(JSONArray uniqueAddress) throws Exception {
      JSONObject result = new JSONObject();

      for (int i = 0; i < uniqueAddress.length(); i++) {
         String ip = uniqueAddress.optString(i, null);
         if (!isValidHostName(ip) && !ConnectionUtil.isValidIPV4(ip, true)) {
            result.put("eSTATUS", "ads.admin.logonsettings.message.invalidipaddress");
            return result;
         }
      }

      return result;
   }

   public static boolean isValidIPV4(String ip, boolean isWildcardAllowed) {
      if (Pattern.matches("0*", ip.substring(0, ip.indexOf(".")))) {
         return false;
      } else {
         String ipPattern = null;
         if (isWildcardAllowed) {
            ipPattern = "^(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)(\\.((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)|(\\*))){3}$";
         } else {
            ipPattern = "^(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)(\\.(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)){3}$";
         }

         return Pattern.matches(ipPattern, ip);
      }
   }

   public static boolean isValidHostName(String hostName) {
      String serverNamePattern = "^[a-zA-Z0-9\\-](\\.?[\\-a-zA-Z0-9])*$";
      if (hostName.length() < 255 && Pattern.matches(serverNamePattern, hostName)) {
         hostName = hostName + "-";

         for (String label : hostName.split("\\.")) {
            if (label.length() > 63) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean isSmallerIP(String fromIP, String toIP) {
      String[] ip1 = fromIP.split("\\.");
      String[] ip2 = toIP.split("\\.");

      for (int i = 0; i < ip1.length; i++) {
         if (Integer.parseInt(ip1[i]) > Integer.parseInt(ip2[i])) {
            return false;
         }

         if (Integer.parseInt(ip1[i]) < Integer.parseInt(ip2[i])) {
            return true;
         }
      }

      return true;
   }

   public static JSONArray getProductDetails(String column) {
      JSONArray param = new JSONArray();

      try {
         String tableName = "ADSProductDetails";
         DataObject obj = CommonUtil.getPersistence().get(tableName, (Criteria)null);
         if (obj != null && !obj.isEmpty()) {
            Iterator itr = obj.getRows(tableName);

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               param.put(row.get(column));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception caught while retrieving product details", var6.getMessage());
      }

      return param;
   }

   public static boolean enableRemoteIPValve() {
      try {
         JSONObject ipRestrictionSettings = getSettings();
         if (ipRestrictionSettings.has("IS_ENABLED") && ipRestrictionSettings.getBoolean("IS_ENABLED")) {
            updateRemoteIpValve();
         }

         return true;
      } catch (JSONException var1) {
         logger.log(Level.INFO, "Exception in IPRestrictionHandler.enableRemoteIPValve()" + var1.getMessage());
         return false;
      }
   }

   public static void disableRemoteIPValve() {
      ServerHandler.remove("Valve", "className", "org.apache.catalina.valves.RemoteIpValve");
   }

   private static void updateRemoteIpValve() {
      try {
         Properties remoteIpValveProps = ServerHandler.getAllValues("Valve", "className", "org.apache.catalina.valves.RemoteIpValve");
         String hostAddress = InetAddress.getLocalHost().getHostAddress().replaceAll("\\.", "\\\\.");
         if (!remoteIpValveProps.isEmpty()) {
            if (remoteIpValveProps.containsKey("internalProxies")) {
               String internalProxies = remoteIpValveProps.getProperty("internalProxies");
               if (!internalProxies.contains(hostAddress)) {
                  remoteIpValveProps.put("internalProxies", internalProxies + "|" + hostAddress);
               }
            } else {
               remoteIpValveProps.put("internalProxies", hostAddress);
            }
         } else {
            remoteIpValveProps.put("className", "org.apache.catalina.valves.RemoteIpValve");
            remoteIpValveProps.put("internalProxies", hostAddress);
         }

         if (!remoteIpValveProps.containsKey("protocolHeader") || !StrUtil.isEmpty(remoteIpValveProps.getProperty("protocolHeader"))) {
            remoteIpValveProps.put("protocolHeader", "");
         }

         ServerHandler.updateValues("Valve", "className", "org.apache.catalina.valves.RemoteIpValve", remoteIpValveProps);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in IPRestrictionHandler.updateRemoteIpValve()" + var3.getMessage());
      }
   }

   public static JSONObject isValidURLs(JSONArray urls) throws Exception {
      JSONObject result = new JSONObject();
      String pattern = "^(/)[A-Za-z0-9/._]+([A-Za-z.0-9]|[.][*]|[/])$|^[/][.][*]";

      for (int i = 0; i < urls.length(); i++) {
         String url = urls.optString(i, null);
         if (!Pattern.matches(pattern, url)) {
            result.put("eSTATUS", "ads.admin.logonsettings.message.invalidurl");
            return result;
         }
      }

      return result;
   }

   public static void resetConfig(Long lastUpdateTimestamp) {
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         IPRestrictionHandler.lastUpdateTimestamp = 0L;
         IPRestrictionFilter.isEnabled = null;
      }
   }

   static boolean isLocalMachineAddress(InetAddress reqAddr) {
      try {
         Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();

         while (networkInterfaces.hasMoreElements()) {
            NetworkInterface networkInterface = networkInterfaces.nextElement();
            if (isLocalMachineAddress(networkInterface, reqAddr)) {
               return true;
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Unable to retrieve all network interfaces. ", (Throwable)var3);
      }

      return false;
   }

   private static boolean isLocalMachineAddress(NetworkInterface networkInterface, InetAddress address) {
      try {
         Enumeration<NetworkInterface> subInterfaces = networkInterface.getSubInterfaces();

         while (subInterfaces.hasMoreElements()) {
            NetworkInterface subInterface = subInterfaces.nextElement();
            if (isLocalMachineAddress(subInterface, address)) {
               return true;
            }
         }

         Enumeration<InetAddress> inetAddresses = networkInterface.getInetAddresses();

         while (inetAddresses.hasMoreElements()) {
            if (inetAddresses.nextElement().equals(address)) {
               return true;
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Unable to retrieve all network interfaces. ", (Throwable)var4);
      }

      return false;
   }

   public static boolean isIPMatches(ArrayList<InetAddress> addresses, String addressStr) {
      try {
         JSONObject ipAddresses = new JSONObject(addressStr);
         JSONArray uniqueAddresses = ipAddresses.getJSONArray("uniqueAddress");
         JSONArray ipRanges = ipAddresses.getJSONArray("ipRange");

         for (InetAddress addr : addresses) {
            String host = addr.getHostName();
            String netBios = host.contains(".") ? host.substring(0, host.indexOf(".")) : host;
            boolean dnsForwardLookup = false;

            for (int k = 0; k < uniqueAddresses.length(); k++) {
               String address = uniqueAddresses.optString(k).trim();

               try {
                  dnsForwardLookup = address.contains("*") ? false : InetAddress.getByName(address).getHostAddress().equalsIgnoreCase(addr.getHostAddress());
               } catch (Exception var13) {
                  logger.log(Level.INFO, null, var13);
               }

               if (address.contains("*") && addr instanceof Inet4Address && isIPMacroMatches(address, addr.getHostAddress())) {
                  return true;
               }

               if (address.equals(addr.getHostAddress()) || address.equalsIgnoreCase(host) || address.equalsIgnoreCase(netBios) || dnsForwardLookup) {
                  return true;
               }
            }

            if (isIPRangeMatches(ipRanges, addr)) {
               return true;
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, null, var14);
      }

      return false;
   }

   public static boolean isIPRangeMatches(JSONArray ipRanges, InetAddress addr) throws Exception {
      for (int k = 0; k < ipRanges.length(); k++) {
         JSONObject range = ipRanges.getJSONObject(k);
         String fromIP = range.optString("fromIP", null);
         String toIP = range.optString("toIP", null);
         if (isIPInRange(InetAddress.getByName(fromIP), InetAddress.getByName(toIP), addr)) {
            return true;
         }
      }

      return false;
   }

   private static boolean isIPMacroMatches(String ipMacro, String ipAddress) {
      String[] ipMacroDivs = ipMacro.split("\\.");
      String[] ipDivs = ipAddress.split("\\.");

      for (int i = 0; i < 4; i++) {
         if (!ipMacroDivs[i].equals("*") && !ipMacroDivs[i].equals(ipDivs[i])) {
            return false;
         }
      }

      return true;
   }

   public static boolean isIPInRange(InetAddress startIP, InetAddress endIP, InetAddress givenIP) {
      byte[] startIPBytes = startIP.getAddress();
      long startIPValue = 0L;

      for (byte ipBytes : startIPBytes) {
         startIPValue <<= 8;
         startIPValue |= ipBytes & 255;
      }

      byte[] endIPBytes = endIP.getAddress();
      long endIPValue = 0L;

      for (byte ipBytes : endIPBytes) {
         endIPValue <<= 8;
         endIPValue |= ipBytes & 255;
      }

      byte[] givenIPBytes = givenIP.getAddress();
      long givenIPValue = 0L;

      for (byte ipBytes : givenIPBytes) {
         givenIPValue <<= 8;
         givenIPValue |= ipBytes & 255;
      }

      return startIPValue <= givenIPValue && givenIPValue <= endIPValue;
   }

   public static boolean isIntegratedProductMachineAddress(InetAddress remoteAddress) {
      try {
         JSONArray productAddress = getProductDetails("HOST");

         for (int i = 0; i < productAddress.length(); i++) {
            InetAddress ipAddr = InetAddress.getByName(productAddress.optString(i, null));
            if (ipAddr.equals(remoteAddress)) {
               return true;
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, null, var4);
      }

      return false;
   }

   public static boolean isSameClientIp(String remoteIp, JSONObject ipDetails) throws Exception {
      if (ipRestrictionAdapter == null) {
         ipRestrictionAdapter = (IPRestrictionAdapter)ObjectFactory.getInstance().getImpl("IPRESTRICTION_IMPL_CLASS");
      }

      if (ipDetails.optBoolean("CHECK_USERIP", false)) {
         JSONObject ipSettingsDetails = new JSONObject();
         if (ipDetails.has("IP_ADDRESS")) {
            ipSettingsDetails = ipDetails;
         } else {
            for (Object ipIndividualSettings : getIntegProductSettings()) {
               JSONObject ipSettings = (JSONObject)ipIndividualSettings;
               if (ipSettings.getLong("PRODUCT_ID") == ipDetails.getLong("PRODUCT_ID")) {
                  ipSettingsDetails = ipSettings;
                  break;
               }
            }
         }

         ArrayList<InetAddress> address = new ArrayList<>();
         address.add(InetAddress.getByName(remoteIp));
         JSONObject ipAddresses = ipSettingsDetails.get("IP_ADDRESS") instanceof String
            ? new JSONObject(ipSettingsDetails.getString("IP_ADDRESS"))
            : ipSettingsDetails.getJSONObject("IP_ADDRESS");
         if (ipDetails.getBoolean("IS_ENABLED")) {
            boolean isIpRangeRestricted = ipSettingsDetails.getBoolean("IS_ALLOWED_IPS") != isIPMatches(address, ipAddresses.toString());
            boolean isURLIpRangeRestricted = ipSettingsDetails.getBoolean("IS_URL_ENABLED")
               && !isIPRangeMatches(
                  (ipSettingsDetails.get("IP_ADDRESS") instanceof String
                        ? new JSONObject(ipSettingsDetails.getString("URL_IP_ADDRESS"))
                        : ipSettingsDetails.getJSONObject("URL_IP_ADDRESS"))
                     .getJSONArray("ipRange"),
                  InetAddress.getByName(remoteIp)
               );
            if (!isLocalMachineAddress(InetAddress.getByName(remoteIp))
               && !isIntegratedProductMachineAddress(InetAddress.getByName(remoteIp))
               && !ipRestrictionAdapter.isOtherInternalRequest(InetAddress.getByName(remoteIp))
               && (ipSettingsDetails.getBoolean("IS_URL_ENABLED") ? isURLIpRangeRestricted : isIpRangeRestricted)) {
               String message = "ads.admin.logonsettings.ip_restriction.samehost.info";
               if ((ipAddresses.getJSONArray("ipRange").length() <= 0 && ipAddresses.getJSONArray("uniqueAddress").length() <= 0 || !isIpRangeRestricted)
                  && ipSettingsDetails.getBoolean("IS_URL_ENABLED")
                  && isURLIpRangeRestricted) {
                  message = "ads.admin.logonsettings.ip_restriction.url.samehost.info";
               }

               throw new Exception(message);
            }
         }
      }

      return false;
   }

   public static void redirectTo(HttpServletRequest request, HttpServletResponse response, String url) throws Exception {
      if ("XMLHttpRequest".equalsIgnoreCase(request.getHeader("X-Requested-With"))) {
         response.setStatus(401);
         CommonUtil.setResponseJSON(response, new JSONObject().put("Location", url));
      } else {
         request.getRequestDispatcher(url).forward(request, response);
      }
   }

   public static void setForceIPRestrictionStatus(boolean isEnable) {
      try {
         CommonUtil.setProductParamValue("IS_FORCE_IP_RESTRICTION_ENABLED", String.valueOf(isEnable));
         isForceIPRestrictionEnabled = null;
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in IPRestrictionHandler.setForceIPRestrictionStatus()" + var2.getMessage());
      }
   }

   protected static boolean isForceIPRestrictionEnabled() {
      try {
         if (isForceIPRestrictionEnabled == null) {
            String forceIPRestrictionParam = CommonUtil.getProductParamValue("IS_FORCE_IP_RESTRICTION_ENABLED");
            if (forceIPRestrictionParam != null) {
               isForceIPRestrictionEnabled = Boolean.parseBoolean(forceIPRestrictionParam);
            } else {
               isForceIPRestrictionEnabled = false;
            }
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }

      return isForceIPRestrictionEnabled;
   }
}
