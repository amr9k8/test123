package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import java.io.IOException;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class MDMTaskDispatcher extends HttpServlet {
   private static Logger out = Logger.getLogger(MDMTaskDispatcher.class.getName());
   private static final long serialVersionUID = 1L;

   public void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String installationID = request.getQueryString();
         IOSOperations.performAction(installationID, request, response);
      } catch (Exception var4) {
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }
   }
}
