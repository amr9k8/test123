package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;

public class SamlLogoutRequestServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(SamlLogoutRequestServlet.class.getName());

   private void processRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String isLoggedInThroughSaml = (String)request.getSession().getAttribute("saml");
      if (request.getUserPrincipal() != null) {
         if (StringUtils.isEmpty(isLoggedInThroughSaml) || !isLoggedInThroughSaml.equals("true")) {
            LOGGER.log(Level.INFO, "User is not logged-in through saml, hence redirected to home page!!");
            response.sendRedirect(SamlUtil.getContextPath(request));
            return;
         }

         Auth auth = new Auth(SamlUtil.getSamlAuthHandler().getSamlSettings(request), request, response);
         auth.logout(request);
      } else {
         response.sendRedirect(SamlUtil.getContextPath(request));
      }
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }
}
