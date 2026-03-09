package com.adventnet.authentication.filter;

import com.adventnet.authentication.util.AuthUtil;
import java.io.IOException;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

public class RememberMeFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(RememberMeFilter.class.getName());

   public void init(FilterConfig filterConfig) throws ServletException {
      LOGGER.log(Level.FINER, "init invoked with Filter Config : {0}", filterConfig);
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      HttpServletRequest hreq = (HttpServletRequest)servletRequest;
      HttpServletResponse hres = (HttpServletResponse)servletResponse;
      HttpSession session = hreq.getSession();
      Object addRememberMeCookie = session != null ? session.getAttribute("UpdateRemCookie") : false;
      if (Objects.equals(addRememberMeCookie, true) && hreq.getUserPrincipal() != null) {
         AuthUtil.getRememberMeService().updateRememberMeInfo(hreq, hres);
         session.removeAttribute("UpdateRemCookie");
      }

      filterChain.doFilter(servletRequest, servletResponse);
   }

   public void destroy() {
   }
}
