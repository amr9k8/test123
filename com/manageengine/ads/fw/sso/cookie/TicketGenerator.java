package com.manageengine.ads.fw.sso.cookie;

import com.adventnet.authentication.Credential;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;

public class TicketGenerator {
   private static Logger out = Logger.getLogger("ADSLogger");

   public synchronized Ticket generateTicket(HttpServletRequest request, Credential cred) {
      String ticketId = UUID.randomUUID().toString();
      Ticket ticketObj = new Ticket();

      try {
         String appName = CommonUtil.getProductName();
         String appDN = CommonUtil.getApplicationDomainName();
         ticketObj.userId = cred.getUserId();
         ticketObj.loginId = cred.getLoginId();
         ticketObj.loginName = cred.getLoginName();
         ticketObj.roles = new JSONArray(cred.getRoles());
         if (cred.getDomainName() != null) {
            ticketObj.domainName = cred.getDomainName();
         }

         ticketObj.localeId = cred.getLocaleId();
         ticketObj.localeLanguage = cred.getUserLocale().getLanguage();
         ticketObj.localeCountry = cred.getUserLocale().getCountry();
         ticketObj.ticket = ticketId;
         ticketObj.applicationName = appName;
         ticketObj.hostName = cred.getHostName();
         ticketObj.ipAddress = TicketHandler.getClientIP(request);
         ticketObj.serviceName = cred.getServiceName();
         ticketObj.validUpTo = System.currentTimeMillis() / 1000L + request.getSession().getMaxInactiveInterval();
         ticketObj.isValidTicket = true;
         ticketObj.isTwoFactorAuthenticated = ADSTwoFactorHandler.isTwoFactorAuthEnabled()
            && ADSTwoFactorHandler.isUserEnrolledInTFA(cred.getLoginName(), cred.getDomainName());
         if (ticketObj.domainName.equals("") || ticketObj.domainName.equals(appDN)) {
            ticketObj.isDomainAuthentication = false;
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }

      return ticketObj;
   }
}
