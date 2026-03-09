package com.manageengine.ads.fw.sso.cookie;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.sso.CustomSSOConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.jgroups.Message;
import org.jgroups.util.Rsp;
import org.json.JSONException;
import org.json.JSONObject;

public class TicketHandler implements CustomSSOConstants {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static TicketHandler ticketHandler = null;
   private static TicketCache ticketCache = null;
   private static TicketGenerator ticketGenerator = null;
   private static int ticketExpiryTime = 0;

   public static TicketHandler init() {
      return init(null);
   }

   public static TicketHandler init(JSONObject config) {
      try {
         ticketHandler = ticketHandler == null ? new TicketHandler() : ticketHandler;
         if (config != null && ticketGenerator == null) {
            String cacheProvider = config.optString("TICKET_CACHE_PROVIDER", null);
            String ticketGeneratorClass = config.optString("TICKET_GENERATOR", null);
            ticketCache = (TicketCache)Class.forName(cacheProvider != null ? cacheProvider : "com.manageengine.ads.fw.sso.cookie.TicketCacheImpl")
               .newInstance();
            ticketGenerator = (TicketGenerator)Class.forName(
                  ticketGeneratorClass != null ? ticketGeneratorClass : "com.manageengine.ads.fw.sso.cookie.TicketGenerator"
               )
               .newInstance();
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return ticketHandler;
   }

   public static String getClientIP(HttpServletRequest request) {
      String clientIPAddress = request.getRemoteAddr();

      try {
         String clientUniqueId = CommonUtil.getCookie(request, "CLIENT_UNIQUE_ID");
         if (ReverseProxyHandler.isRequestFromReverseProxy(request) && clientUniqueId == null) {
            clientUniqueId = request.getHeader("CLIENT_UNIQUE_ID");
         }

         if (ReverseProxyHandler.isRequestFromReverseProxy(request) && clientUniqueId != null) {
            clientIPAddress = ReverseProxyHandler.getRPClientIP(clientUniqueId);
         } else {
            String forwardedHeaderValue = ProxyUtil.getForwardedHeaderValue(request);
            if (forwardedHeaderValue != null) {
               String forwardHeaderIP = new StringTokenizer(forwardedHeaderValue, ",").nextToken().trim();
               if (HostVerifier.isTrustedIpAddress(request.getRemoteAddr())) {
                  clientIPAddress = forwardHeaderIP;
               } else {
                  clientIPAddress = null;
               }
            }
         }
      } catch (Exception var5) {
         clientIPAddress = null;
         out.log(Level.INFO, "Exception in getClientIP() ", (Throwable)var5);
      }

      return clientIPAddress;
   }

   public String generateTicket() {
      Long cT = System.currentTimeMillis();
      return cT.toString();
   }

   public String getCookie(HttpServletRequest request, String name) {
      String ticket = null;
      Cookie[] cookies = request.getCookies();
      if (cookies != null) {
         for (int i = 0; i < cookies.length; i++) {
            if (cookies[i].getName().equals(name)) {
               ticket = cookies[i].getValue();
               break;
            }
         }
      }

      return ticket;
   }

   private Ticket getJSONToTicket(JSONObject obj) {
      Ticket ticketObj = new Ticket();

      try {
         ticketObj.userId = obj.getLong("userId");
         ticketObj.loginId = obj.getLong("loginId");
         ticketObj.loginName = obj.optString("loginName", null);
         ticketObj.domainName = obj.optString("domainName", null);
         ticketObj.roles = obj.getJSONArray("roles");
         ticketObj.localeId = obj.getLong("localeId");
         ticketObj.localeLanguage = obj.optString("localeLanguage", null);
         ticketObj.localeCountry = obj.optString("localeCountry", null);
         ticketObj.ticket = obj.optString("ticket", null);
         ticketObj.applicationName = obj.optString("applicationName", null);
         ticketObj.serviceName = obj.optString("serviceName", null);
         ticketObj.hostName = obj.optString("hostName", null);
         ticketObj.ipAddress = obj.optString("ipAddress", null);
         ticketObj.isValidTicket = obj.getBoolean("isValidTicket");
         ticketObj.isDomainAuthentication = obj.getBoolean("isDomainAuthentication");
         ticketObj.isTwoFactorAuthenticated = obj.getBoolean("isTwoFactorAuthenticated");

         try {
            ticketObj.validUpTo = obj.getLong("validUpTo");
         } catch (Exception var4) {
            ticketObj.validUpTo = new Long(-1L);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return ticketObj;
   }

   public Ticket getTicket(String ticket, String appName, HttpServletRequest request, JSONObject config) {
      Ticket ticketObj = null;

      try {
         ticketObj = this.getTicketFrmCache(ticket);
         if (ticketObj == null) {
            Properties params = new Properties();
            params.put("ticket", ticket);
            RestAPI api = new RestAPI();
            api.execute(CommonUtil.getProductId(appName), "GET_SSO_TICKET_DETAILS", params);
            if (api.isResponseAvailable()) {
               ticketObj = this.getJSONToTicket(api.getResponseJSON());
               ticketCache.add(ticketObj);
               if (SSOutHandler.isSSOutEnabled()) {
                  String domainConfigTable = config.optString("DOMAIN_CONFIG_TABLE", null);
                  SSOutHandler.addUserSession(request, request.getSession(), ticketObj, domainConfigTable);
               }
            }
         }

         if (ticketObj != null) {
            out.log(Level.INFO, "Authenticated Ticket Object : {0}", ticketObj.toString());
         }
      } catch (Exception var9) {
         out.log(Level.WARNING, "", (Throwable)var9);
      }

      return ticketObj;
   }

   public Ticket getTicketFrmCache(String ticket) {
      return ticketCache.get(ticket);
   }

   public JSONObject getTicketToJSON(Ticket ticketObj) {
      JSONObject jsonObj = new JSONObject();

      try {
         jsonObj.put("userId", ticketObj.userId);
         jsonObj.put("loginId", ticketObj.loginId);
         jsonObj.put("loginName", ticketObj.loginName);
         jsonObj.put("domainName", ticketObj.domainName);
         jsonObj.put("roles", ticketObj.roles);
         jsonObj.put("localeId", ticketObj.localeId);
         jsonObj.put("localeLanguage", ticketObj.localeLanguage);
         jsonObj.put("localeCountry", ticketObj.localeCountry);
         jsonObj.put("ticket", ticketObj.ticket);
         jsonObj.put("applicationName", ticketObj.applicationName);
         jsonObj.put("hostName", ticketObj.hostName);
         jsonObj.put("ipAddress", ticketObj.ipAddress);
         jsonObj.put("serviceName", ticketObj.serviceName);
         jsonObj.put("isValidTicket", ticketObj.isValidTicket);
         jsonObj.put("isDomainAuthentication", ticketObj.isDomainAuthentication);
         jsonObj.put("validUpTo", ticketObj.validUpTo);
         jsonObj.put("isTwoFactorAuthenticated", ticketObj.isTwoFactorAuthenticated);
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return jsonObj;
   }

   public void removeCookie(HttpServletRequest request, HttpServletResponse response, String name) {
      Cookie cookie = new Cookie(name, "removed");
      cookie.setMaxAge(0);
      cookie.setPath("/");
      response.addCookie(cookie);
   }

   public void removeTicket(HttpServletRequest request, HttpServletResponse response) {
      String ticket = ticketHandler.getCookie(request, "CUSTOM_SSO_TICKET");
      String appName = ticketHandler.getCookie(request, "CUSTOM_SSO_APP_NAME");
      String tagName = ticketHandler.getCookie(request, "CUSTOM_SSO_APP_TAG_NAME");
      if (ticket == null || appName == null && tagName == null) {
         out.log(Level.INFO, "Unable to delete the cookie; Ticket {0} for {1}", new Object[]{ticket, appName});
      } else {
         this.removeCookie(request, response, "CUSTOM_SSO_TICKET");
         this.removeCookie(request, response, "CUSTOM_SSO_APP_NAME");
         this.removeCookie(request, response, "CUSTOM_SSO_APP_TAG_NAME");
      }
   }

   public void renewCookieMaxAge(HttpServletRequest request, HttpServletResponse response, String name) throws JSONException {
      String ticketValue = this.getCookie(request, name);
      if (ticketValue != null) {
         Cookie cookie = new Cookie(name, ticketValue);
         cookie.setPath("/");
         if (CommonUtil.isSecureCookieEnabled() && IntegrationUtil.areIntegratedProductsUsingHttps()) {
            cookie.setSecure(request.isSecure());
         }

         response.addCookie(cookie);
      }
   }

   public void setCookie(HttpServletRequest request, HttpServletResponse response, String name, String value) {
      try {
         Cookie cookie = new Cookie(name, value);
         cookie.setPath("/");
         if (CommonUtil.isSecureCookieEnabled() && IntegrationUtil.areIntegratedProductsUsingHttps()) {
            cookie.setSecure(request.isSecure());
         }

         response.addCookie(cookie);
      } catch (IllegalArgumentException var6) {
         out.log(Level.INFO, "Setting " + name + " value in cookie is rejected for value : " + value);
      }
   }

   public void setTicket(HttpServletRequest request, HttpServletResponse response, JSONObject config) {
      try {
         Ticket ticketObj = ticketGenerator.generateTicket(request, AuthUtil.getUserCredential());
         String appName = CommonUtil.getProductName();
         String tagName = CommonUtil.getProductTagName();
         out.log(Level.INFO, "Custom SSO Ticket! Set cookies for {0} {1}!", new Object[]{appName, tagName});
         this.setCookie(request, response, "CUSTOM_SSO_TICKET", ticketObj.ticket);
         this.setCookie(request, response, "CUSTOM_SSO_APP_NAME", appName);
         this.setCookie(request, response, "CUSTOM_SSO_APP_TAG_NAME", tagName);
         ticketCache.add(ticketObj);
         if (SSOutHandler.isSSOutEnabled()) {
            String domainConfigTable = config.optString("DOMAIN_CONFIG_TABLE", null);
            SSOutHandler.addUserSession(request, request.getSession(), ticketObj, domainConfigTable);
         }
      } catch (Exception var8) {
         out.log(Level.WARNING, "", (Throwable)var8);
      }
   }

   public void setTicketExpiryTime(int time) {
      ticketExpiryTime = time * 60;
   }

   public void updateTicket(Ticket ticketObj) {
      ticketCache.update(ticketObj);
   }

   public void removeTicketFromCache(String ticket) {
      if (ticketCache != null) {
         ticketCache.delete(ticket);
      }
   }

   public Ticket getTicketFromCluster(String ticket) {
      Ticket tkt = null;

      try {
         HashMap<String, Object> data = ClusterUtil.constructData("GET_SSO_TICKET");
         data.put("TICKET_ID", ticket);

         for (Rsp<Object> response : ClusterManager.getInstance().sendMessage(data, (List)null, 10000L)) {
            if (!response.hasException()) {
               Message retMsg = (Message)response.getValue();
               Map<String, Object> result = SerializationUtil.deserailize(retMsg.getBuffer());
               tkt = (Ticket)result.get("RESPONSE_DATA");
               if (tkt != null) {
                  break;
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Error in getTicketFromCluster", (Throwable)var9);
      }

      return tkt;
   }
}
