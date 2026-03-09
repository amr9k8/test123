package com.adventnet.authentication.listener;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSessionEvent;
import javax.servlet.http.HttpSessionListener;

public class SessionListener implements HttpSessionListener {
   private static Logger logger = Logger.getLogger(SessionListener.class.getName());

   public SessionListener() {
      logger.log(Level.INFO, "initialized....");
   }

   public void sessionCreated(HttpSessionEvent httpSessionEvent) {
      logger.log(Level.FINEST, "sessionCreated invoked");
   }

   public void sessionDestroyed(HttpSessionEvent httpSessionEvent) {
      logger.log(Level.FINEST, "sessionDestroyed invoked");

      try {
         String ssoId = (String)httpSessionEvent.getSession().getAttribute("JSESSIONIDSSO");
         if (ssoId == null) {
            logger.log(Level.FINE, "sessionDestroyed ignored as ssoId obtained is null;");
            AuthUtil.flushCredentials();
            return;
         }

         logger.log(Level.FINEST, "JESSIONIDSSO obtained from httpSession : {0}", ssoId);
         httpSessionEvent.getSession().removeAttribute("JSESSIONIDSSO");
         PAM.logout(ssoId);
         AuthDBUtil.removeSession(ssoId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occured while logout : ", (Throwable)var3);
      }
   }
}
