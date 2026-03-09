package com.adventnet.cp;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

public class ClientFilter implements Filter {
   private static Logger logger = Logger.getLogger(ClientFilter.class.getName());

   protected Integer initialValue() {
      return -1;
   }

   public void init(FilterConfig filterConfig) {
      logger.log(Level.FINEST, "Client Filter initialized");
   }

   public static Integer getThreadLocalDB() {
      return MultiDSUtil.getThreadLocal();
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
      MultiDSUtil.setThreadLocal();
      chain.doFilter(request, response);
      MultiDSUtil.removeThreadLocal();
   }

   public void destroy() {
   }
}
