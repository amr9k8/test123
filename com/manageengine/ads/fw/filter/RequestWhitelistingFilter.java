package com.manageengine.ads.fw.filter;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class RequestWhitelistingFilter implements Filter {
   private FilterConfig config = null;
   private static final Pattern WHITELISTED_PATTERN = Pattern.compile("^[a-zA-Z\\d-_/@%]+([.][a-zA-Z\\d-]+)*$");
   private static Logger out = Logger.getLogger("ADSLogger");

   public void init(FilterConfig filterConfig) throws ServletException {
      this.config = filterConfig;
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      String requestURI = request.getRequestURI();
      if (WHITELISTED_PATTERN.matcher(requestURI).matches()) {
         filterChain.doFilter(request, response);
      } else {
         out.log(Level.SEVERE, "Blocked restricted url {0}", requestURI);
         response.sendError(404);
      }
   }

   public void destroy() {
      this.config = null;
   }
}
