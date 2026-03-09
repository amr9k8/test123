package com.adventnet.authentication.twofactor;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.util.AuthUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

public class TwoFactorFilter implements Filter {
   private static Logger logger = Logger.getLogger(TwoFactorFilter.class.getName());
   FilterConfig filterConfig = null;

   public void init(FilterConfig filterConfig) throws ServletException {
      this.filterConfig = filterConfig;
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws ServletException, IOException {
      Long userId = null;

      try {
         if (request.getParameter(PAM.DOMAINNAME) != null) {
            try {
               userId = AuthUtil.getUserId(request.getParameter("j_username"), request.getParameter(PAM.DOMAINNAME));
            } catch (Exception var7) {
               request.setAttribute("ERROR", "Error Occured kindly retry");
               RequestDispatcher trd = request.getRequestDispatcher(this.filterConfig.getInitParameter("firstpage").toString());
               trd.include(request, response);
            }
         } else {
            userId = AuthUtil.getUserId(request.getParameter("j_username"));
         }
      } catch (Exception var8) {
         userId = null;
      }

      RequestDispatcher rd = null;

      try {
         if (request.getParameter("j_username") != null && userId != null) {
            this.handleTwoFactorAuth(request, response, userId);
            rd = request.getRequestDispatcher(this.filterConfig.getInitParameter("secondpage").toString());
         } else {
            request.setAttribute("ERROR", "Error Occured kindly retry");
            rd = request.getRequestDispatcher(this.filterConfig.getInitParameter("firstpage").toString());
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "username entered is not valid");
         rd = request.getRequestDispatcher(this.filterConfig.getInitParameter("firstpage").toString());
      }

      rd.include(request, response);
   }

   public void handleTwoFactorAuth(ServletRequest request, ServletResponse response, Long userId) {
      try {
         ((TwoFactorAuth)AuthUtil.getTwoFactorImpl(userId)).handle(userId, request, response);
      } catch (NullPointerException var5) {
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while instantiating Two Factor implementation class");
      }
   }

   public void destroy() {
   }
}
