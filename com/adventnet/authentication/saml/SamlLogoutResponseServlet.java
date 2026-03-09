package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SamlLogoutResponseServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(SamlLogoutResponseServlet.class.getName());

   private void processRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
      Auth auth = new Auth(SamlUtil.getSamlAuthHandler().getSamlSettings(request), request, response);
      auth.processSLO();
      if (request.getParameter("SAMLRequest") == null) {
         response.sendRedirect(SamlUtil.getContextPath(request));
      }
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         LOGGER.log(Level.SEVERE, "Exception occurred while logout request/response handling.. redirecting to home page ");
         response.sendRedirect(SamlUtil.getContextPath(request));
      }
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         LOGGER.log(Level.SEVERE, "Exception occurred while logout response handling.. redirecting to home page ");
         response.sendRedirect(SamlUtil.getContextPath(request));
      }
   }
}
