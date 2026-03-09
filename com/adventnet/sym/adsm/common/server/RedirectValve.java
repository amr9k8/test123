package com.adventnet.sym.adsm.common.server;

import java.io.IOException;
import javax.servlet.ServletException;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;

public class RedirectValve extends ValveBase {
   public void invoke(Request request, Response response) throws IOException, ServletException {
      String url = request.getRequestURI();
      if (url.contains("checkURL.do")) {
         response.sendRedirect("/showLogin.cc");
      } else if (url.contains("home.do")) {
         response.sendRedirect("/adminLogin.cc");
      }

      this.getNext().invoke(request, response);
   }
}
