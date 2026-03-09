package com.manageengine.ads.fw.sso.cookie;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class SSOutHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Map<String, ArrayList<HttpSession>> userSessions = new HashMap<>();
   private static String domainConfigTable = null;

   public static boolean saveSSOut(String settingsName, String settingsValue) {
      return CommonUtil.setCentralizedSettings(settingsName, settingsValue);
   }

   public static boolean isSSOutEnabled() throws Exception {
      return "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("SINGLE_SIGNOUT"));
   }

   public static boolean isIntegratedProductsAlive() {
      JSONObject integratedProducts = JumpToHandler.getProductSettingsWOPC();

      try {
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            boolean isIntegrated = settings.has("IS_INTEGRATED") ? settings.getBoolean("IS_INTEGRATED") : false;
            if (isIntegrated) {
               Long productId = settings.getLong("PRODUCT_ID");
               JSONObject obj = JumpToHandler.getProductStatus(CommonUtil.getProductName(productId.toString()));
               String value = (String)obj.get("ERROR_CODE");
               if (!value.equals("00000000")) {
                  return false;
               }
            }
         }
      } catch (Exception var8) {
         out.log(Level.INFO, "Exception in SSOutHandler: isIntegratedProductsAlive() " + var8.getMessage());
      }

      return true;
   }

   public void logoutIntegratedProducts(HttpServletRequest request) throws Exception {
      long waitTime = 30000L;

      try {
         ExecutorService executor = Executors.newCachedThreadPool();
         Credential cred = AuthUtil.getUserCredential();
         final HttpSession session = request.getSession();
         String loginName;
         String domainName;
         if (cred != null) {
            loginName = cred.getLoginName();
            domainName = getDomainName(cred.getDomainName());
         } else {
            Long loginId = (Long)session.getAttribute("SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getLoginProperties(loginId, "LOGIN_ID");
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            domainName = getDomainName(domainName);
         }

         if (session.getAttribute("DOMAIN_NAME_WITHOUT_PATTERN") != null) {
            domainName = (String)session.getAttribute("DOMAIN_NAME_WITHOUT_PATTERN");
         }

         if (session.getAttribute("LOGIN_NAME_WITHOUT_PATTERN") != null) {
            loginName = (String)session.getAttribute("LOGIN_NAME_WITHOUT_PATTERN");
         }

         String hostName = getHostName(request);
         String browserName = CommonUtil.getBrowserName(request);
         final String userHashValue = getHashValue(loginName + domainName + hostName + browserName);
         JSONObject integratedProducts = JumpToHandler.getProductSettingsWOPC();
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            boolean isIntegrated = settings.has("IS_INTEGRATED") ? settings.getBoolean("IS_INTEGRATED") : false;
            if (isIntegrated) {
               Properties params = new Properties();
               Long productId = settings.getLong("PRODUCT_ID");

               try {
                  params.put("USER_HASH_VALUE", URLEncoder.encode(userHashValue, "UTF-8"));
                  Runnable signOutObj = new SSOutHandler.SignOut(productId, "SINGLE_SIGNOUT", params);
                  executor.execute(signOutObj);
               } catch (Exception var20) {
                  out.log(Level.INFO, "Unable to logout - " + settings.optString("PRODUCT_NAME", null));
               }
            }
         }

         executor.shutdown();
         executor.awaitTermination(waitTime, TimeUnit.MILLISECONDS);
         Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
               SSOutHandler.removeUserSession(userHashValue, session);
            }
         });
         t.start();
      } catch (Exception var21) {
         out.log(Level.INFO, "Exception in SSOutHandler() :logoutIntegratedProducts()", var21.getMessage());
      }
   }

   public static void removeUserSession(String userHashValue) {
      removeUserSession(userHashValue, null);
   }

   public static void removeUserSession(String userHashValue, HttpSession sessionId) {
      try {
         TicketHandler ticketHandler = TicketHandler.init();
         ArrayList<HttpSession> sessionList = getSession(userHashValue);
         ArrayList<String> ticketObj = null;
         if (sessionList != null) {
            for (HttpSession session : sessionList) {
               try {
                  ticketObj = (ArrayList<String>)session.getAttribute("TICKET_LIST_FROM_CACHE");
                  if (ticketObj != null) {
                     for (String ticket : ticketObj) {
                        ticketHandler.removeTicketFromCache(ticket);
                     }

                     if (sessionId == null || !session.getId().equals(sessionId.getId())) {
                        session.invalidate();
                     }
                  }
               } catch (Exception var9) {
                  out.log(Level.INFO, "Could not invalidate the session", var9.getMessage());
               }
            }

            remove(userHashValue);
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in SSOutHandler() :destroy()", var10.getMessage());
      }
   }

   public static boolean addUserSession(HttpServletRequest request, HttpSession sessionObj, Ticket ticketObj, String tableName) {
      boolean result = false;

      try {
         domainConfigTable = tableName;
         String loginName = ticketObj.loginName;
         String domainName = !ticketObj.isDomainAuthentication ? CommonUtil.getApplicationDomainName() : ticketObj.domainName;
         domainName = getDomainName(domainName);
         String hostName = getHostName(request);
         String browserName = CommonUtil.getBrowserName(request);
         String userHashValue = getHashValue(loginName + domainName + hostName + browserName);
         ArrayList<String> ticketList;
         if (sessionObj.getAttribute("TICKET_LIST_FROM_CACHE") == null) {
            ticketList = new ArrayList<>();
            ticketList.add(ticketObj.ticket);
         } else {
            ticketList = (ArrayList<String>)sessionObj.getAttribute("TICKET_LIST_FROM_CACHE");
            if (ticketList.contains(ticketObj.ticket)) {
               ticketList.remove(ticketObj.ticket);
            }

            ticketList.add(ticketObj.ticket);
         }

         sessionObj.setAttribute("TICKET_LIST_FROM_CACHE", ticketList);
         sessionObj.setAttribute("TICKET_FROM_CACHE", ticketObj.ticket);
         if (getSession(userHashValue) == null) {
            ArrayList<HttpSession> sessionList = new ArrayList<>();
            sessionList.add(sessionObj);
            add(userHashValue, sessionList);
         } else {
            ArrayList<HttpSession> sessionList = getSession(userHashValue);
            if (sessionList.contains(sessionObj)) {
               sessionList.remove(sessionObj);
            }

            sessionList.add(sessionObj);
            add(userHashValue, sessionList);
         }

         result = true;
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in SSOutHandler() :addUserSession()", var12.getMessage());
      }

      return result;
   }

   public static String resolveDomainName(String tableName, String defaultNamingContext) {
      String domainName = null;

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "DEFAULT_NAMING_CONTEXT"), defaultNamingContext, 0);
         crit = crit.or(new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), defaultNamingContext, 0));
         crit = crit.or(new Criteria(Column.getColumn(tableName, "DOMAIN_FLAT_NAME"), defaultNamingContext, 0));
         crit = crit.or(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), defaultNamingContext, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, crit);
         Row r = dataObject.getFirstRow(tableName);
         domainName = (String)r.get("DOMAIN_DNS_NAME");
      } catch (Exception var6) {
         out.log(Level.INFO, "Exception in SSOutHandler() :resolveDomainName()" + var6.getMessage());
      }

      return domainName;
   }

   public static String getHostName(HttpServletRequest request) {
      String hostname = "";

      try {
         InetAddress inetAddr = InetAddress.getByName(ProxyUtil.getClientIpAddress(request));
         if (inetAddr.isLoopbackAddress()) {
            hostname = InetAddress.getLocalHost().getHostName();
         } else {
            hostname = inetAddr.getHostName();
         }

         StringTokenizer st = new StringTokenizer(hostname);
         hostname = st.nextToken(".");
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in SSOutHandler() :getHostName", var4.getMessage());
      }

      return hostname.toLowerCase();
   }

   public static String getDomainName(String domainName) {
      String domainNameFromTable = null;
      String appDN = CommonUtil.getApplicationDomainName();
      if (!domainName.equals("") && !domainName.equals(appDN)) {
         domainNameFromTable = resolveDomainName(domainConfigTable, domainName);
         return domainNameFromTable != null ? domainNameFromTable.toLowerCase() : domainName.toLowerCase();
      } else {
         return "ADSProductDomain";
      }
   }

   public static String getHashValue(String inputText) {
      String returnString = null;

      try {
         MessageDigest md = MessageDigest.getInstance("MD5");
         md.update(inputText.getBytes());
         byte[] byteData = md.digest();
         StringBuffer hexString = new StringBuffer();

         for (int i = 0; i < byteData.length; i++) {
            String hex = Integer.toHexString(255 & byteData[i]);
            if (hex.length() == 1) {
               hexString.append('0');
            }

            hexString.append(hex);
         }

         returnString = hexString.toString();
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception in SSOutHandler() :getHashValue", var7.getMessage());
      }

      return returnString;
   }

   public static void add(String key, ArrayList<HttpSession> sessionObj) {
      userSessions.put(key, sessionObj);
   }

   public static void remove(String key) {
      userSessions.remove(key);
   }

   public static ArrayList<HttpSession> getSession(String key) {
      return userSessions.get(key);
   }

   public class SignOut implements Runnable {
      private Long productID;
      private Properties properties;
      private String apiName;

      public SignOut() {
      }

      public SignOut(Long productID, String apiName, Properties properties) {
         this.productID = productID;
         this.apiName = apiName;
         this.properties = properties;
      }

      @Override
      public void run() {
         try {
            RestAPI api = new RestAPI();
            api.execute(this.productID, this.apiName, this.properties);
            if (api.isResponseAvailable()) {
               String result = api.getResponseText();
               SSOutHandler.out.log(Level.INFO, "Logout Status for product " + this.productID + " : " + result);
            }
         } catch (Exception var3) {
            SSOutHandler.out.log(Level.INFO, "Exception in SSOutHandler() : SignOut " + var3.getMessage());
         }
      }
   }
}
