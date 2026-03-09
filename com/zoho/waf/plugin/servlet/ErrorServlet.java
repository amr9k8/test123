package com.zoho.waf.plugin.servlet;

import com.zoho.waf.util.error.GeneralErrorCode;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

@WebServlet("/waferror")
public class ErrorServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(ErrorServlet.class.getName());
   private static final long serialVersionUID = 3097841081034351288L;
   private static Boolean developmentMode = null;

   private void processError(HttpServletRequest request, HttpServletResponse response) throws IOException {
      response.setContentType("application/json");

      try {
         ErrorRequest errorRequest = new ErrorRequest(request);
         if (developmentMode == null) {
            String devMode = System.getProperty("development.mode");
            if (Boolean.parseBoolean(devMode)) {
               developmentMode = true;
            } else {
               developmentMode = false;
            }
         }

         if (!errorRequest.isExceptionRequest()) {
            response.getWriter().println(GeneralErrorCode.UNKNOWN_ERROR);
            return;
         }

         if (developmentMode) {
            LOGGER.log(Level.SEVERE, "Error Cause : ", errorRequest.getCause());
         }

         response.setStatus(errorRequest.getStatus());
         JSONObject result = errorRequest.getResponse();
         if (result != null) {
            response.getWriter().println(result);
            return;
         }
      } catch (Throwable var5) {
         LOGGER.log(Level.SEVERE, "*** IMPORTANT *** Should not be occurred at any time. Unknown Error : ", var5);
      }

      response.getWriter().println(GeneralErrorCode.UNKNOWN_ERROR);
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }

   protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }

   protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }

   protected void doOptions(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }

   protected void doHead(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processError(request, response);
   }
}
