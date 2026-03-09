package com.adventnet.sym.common.listener;

import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import javax.servlet.http.HttpSessionEvent;
import javax.servlet.http.HttpSessionListener;

public class ADSMSessionListener implements HttpSessionListener {
   public void sessionCreated(HttpSessionEvent httpSessionEvent) {
   }

   public void sessionDestroyed(HttpSessionEvent e) {
      try {
         if (e.getSession().getAttribute("AAA_SESSION_ID") != null) {
            Authenticator auth = new Authenticator();
            auth.closeAccSession((Long)e.getSession().getAttribute("AAA_SESSION_ID"));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}
