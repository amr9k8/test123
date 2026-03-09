package com.adventnet.sym.adsm.common.server.metracker;

import com.adventnet.iam.security.IAMSecurityException;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;

public class METrackFilter implements Filter {
   private static Logger logger = Logger.getLogger(METrackFilter.class.getName());

   public void init(FilterConfig filterconfig) {
   }

   public void destroy() {
      METrackHandler.getInstance().update();
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      try {
         METrackHandler.getInstance().updateClicks((HttpServletRequest)servletrequest);
         filterchain.doFilter(servletrequest, servletresponse);
      } catch (IAMSecurityException var5) {
         throw var5;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage());
         throw new ServletException(var6);
      }
   }
}
