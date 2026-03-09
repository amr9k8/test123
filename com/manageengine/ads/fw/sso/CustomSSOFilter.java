package com.manageengine.ads.fw.sso;

import com.manageengine.ads.fw.sso.cookie.CookieSSOImpl;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import org.json.JSONObject;

public class CustomSSOFilter {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static void doAction(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject config) throws IOException, ServletException {
      try {
         CookieSSOImpl.doAction(servletRequest, servletResponse, config);
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in CustomSSOFilter: doAction()", var4.getMessage());
      }
   }
}
