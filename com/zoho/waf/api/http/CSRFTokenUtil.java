package com.zoho.waf.api.http;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.api.HttpSetCookie;
import com.zoho.waf.api.auth.SessionToken;
import com.zoho.waf.api.auth.Token;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.cache.CacheManager;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class CSRFTokenUtil {
   private static final long SIZE = 1000L;
   private static final long EXPIRE_TIME_IN_HOURSS = Duration.ofHours(1L).toHours();
   private static final String SET_COOKIE = "Set-Cookie";
   private static final Cache<String, String> CSRF_TOKEN_TO_TICKET_MAP = CacheManager.createCache(
      "csrfTokenToTicketCache", 1000L, EXPIRE_TIME_IN_HOURSS, TimeUnit.HOURS, "monitor", "csrf_token_to_ticket"
   );

   public static boolean isUserSessionCSRFToken(HttpRequestDefinition request, String clientID) {
      String ticket = getTicket((HttpAPIDefinition)request);
      String csrfToken = getUserSessionCSRFToken(request, ticket);
      if (clientID.equals(csrfToken)) {
         addAuthCSRFTokenToMap(csrfToken, ticket, request.getServerName());
         return true;
      } else {
         return false;
      }
   }

   static void validateAndSetCSRFCookie(String clientIdName, HttpRequestDefinition request) {
      String cookieValue = request.getCookie(clientIdName);
      String ticket = getTicket((HttpAPIDefinition)request);
      String salt = getSalt(request);
      String serverName = request.getServerName();
      if (cookieValue == null) {
         generateAndSetCSRFToken(request, clientIdName, ticket, salt);
      } else if (ticket != null) {
         String storedTicket = getTicketFromCSRFTokenMap(cookieValue, serverName);
         if (storedTicket == null) {
            generateAndSetCSRFToken(request, clientIdName, ticket, salt);
         } else if (!ticket.equals(storedTicket)) {
            regenerateAndSetCSRFToken(request, clientIdName, cookieValue, ticket, salt);
         }
      }
   }

   private static String getUserSessionCSRFToken(HttpRequestDefinition request, String ticket) {
      String serverName = request.getServerName();
      if (ticket != null) {
         String csrfToken = getTicketFromCSRFTokenMap(ticket, serverName);
         if (csrfToken == null) {
            String salt = getSalt(request);
            csrfToken = generateAuthCSRFToken(serverName, ticket, salt);
         }

         return csrfToken;
      } else {
         return null;
      }
   }

   private static String getTicket(HttpAPIDefinition api) {
      Token token = api.getAuthenticatedToken();
      return token != null && token instanceof SessionToken ? token.getValue() : null;
   }

   private static String getSalt(HttpRequestDefinition request) {
      HttpAPIDefinition api = (HttpAPIDefinition)request;
      UserPrincipal userPrincipal = (UserPrincipal)api.getRemoteUserPrincipal();
      return userPrincipal != null ? userPrincipal.getUserRegisteredTime() + "" : null;
   }

   private static void generateAndSetCSRFToken(HttpRequestDefinition request, String clientIdName, String ticket, String salt) {
      String serverName = request.getServerName();
      String csrfToken;
      if (WAFCommonUtil.isValid(ticket)) {
         csrfToken = generateAuthCSRFToken(serverName, ticket, salt);
         addAuthCSRFTokenToMap(csrfToken, ticket, serverName);
      } else {
         csrfToken = generateUnauthCSRFToken();
      }

      setCsrfCookie(request, clientIdName, csrfToken);
   }

   private static void regenerateAndSetCSRFToken(HttpRequestDefinition request, String clientIdName, String cookieValue, String ticket, String salt) {
      String serverName = request.getServerName();
      String csrfToken = generateAuthCSRFToken(serverName, ticket, salt);
      removeAuthCSRFTokenFromMap(cookieValue, serverName);
      csrfToken = generateAuthCSRFToken(serverName, ticket, salt);
      addAuthCSRFTokenToMap(csrfToken, ticket, serverName);
      setCsrfCookie(request, clientIdName, csrfToken);
   }

   private static String generateAuthCSRFToken(String serverName, String ticket, String salt) {
      String password = ticket + ":" + serverName;
      return HashUtil.getHash(password, salt, HashUtil.HashType.SHA512);
   }

   private static String generateUnauthCSRFToken() {
      return UUID.randomUUID().toString();
   }

   private static void setCsrfCookie(HttpRequestDefinition request, String clientIdName, String csrfToken) {
      HttpResponseDefinition response = request.getResponse();
      HttpSetCookie cookie = new HttpSetCookie(clientIdName, csrfToken);
      cookie.setPath("/");
      response.addHeader("Set-Cookie", cookie.generateCookie());
   }

   private static void addAuthCSRFTokenToMap(String csrfToken, String ticket, String serverName) {
      CSRF_TOKEN_TO_TICKET_MAP.put(serverName + "-" + csrfToken, ticket);
   }

   private static void removeAuthCSRFTokenFromMap(String csrfToken, String serverName) {
      String key = serverName + "-" + csrfToken;
      if (CSRF_TOKEN_TO_TICKET_MAP.getIfPresent(key) != null) {
         CSRF_TOKEN_TO_TICKET_MAP.invalidate(key);
      }
   }

   private static String getTicketFromCSRFTokenMap(String csrfParamValue, String serverName) {
      return (String)CSRF_TOKEN_TO_TICKET_MAP.getIfPresent(serverName + "-" + csrfParamValue);
   }
}
