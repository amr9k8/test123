package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SamlRequestServelt extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(SamlRequestServelt.class.getName());

   private void processRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (!SamlUtil.getSamlAuthHandler().isSamlEnabled(request)) {
         LOGGER.log(Level.INFO, "SAML authentication is disabled");
         request.getSession(false).setAttribute("SAML_errorCode", "SAML authentication is disabled");
         response.sendRedirect(SamlUtil.getContextPath(request));
      } else {
         Auth auth = new Auth(SamlUtil.getSamlAuthHandler().getSamlSettings(request), request, response);
         auth.login();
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
