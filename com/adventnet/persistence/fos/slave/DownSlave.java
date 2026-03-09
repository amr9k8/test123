package com.adventnet.persistence.fos.slave;

import com.adventnet.persistence.fos.FOS;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/** @deprecated */
public class DownSlave extends HttpServlet {
   private static final long serialVersionUID = 1L;
   private static final Logger LOG = Logger.getLogger(DownSlave.class.getName());

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   private void Write(HttpServletResponse response, String message) throws Exception {
      response.setContentType("text/plain");
      response.getWriter().write(message);
   }

   private void processRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         LOG.log(Level.SEVERE, "Downslave called by " + request.getRemoteAddr());
         String message = request.getParameter("message");
         if (message != null) {
            this.Write(response, "ok");
            FOS.restart(message);
         } else {
            LOG.log(Level.SEVERE, "The parameter message required for processing this request is missing.");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
