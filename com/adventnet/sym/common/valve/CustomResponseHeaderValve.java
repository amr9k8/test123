package com.adventnet.sym.common.valve;

import com.adventnet.sym.adsm.common.server.security.SecurityManager;
import java.io.IOException;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.valves.ValveBase;

public class CustomResponseHeaderValve extends ValveBase {
   private static final Logger LOGGER = Logger.getLogger(CustomResponseHeaderValve.class.getName());

   public void invoke(Request request, Response response) throws IOException, ServletException {
      String uri = request.getRequestURI();
      String method = request.getMethod();
      LOGGER.fine("Incoming request: " + uri + " with method: " + method);
      if (uri.contains("j_security_check")) {
         SecurityManager.getInstance().setHeader(response);
         if ("GET".equalsIgnoreCase(method)) {
            LOGGER.warning("Blocked GET request to j_security_check");
            response.sendError(403);
            return;
         }
      }

      this.getNext().invoke(request, response);
   }
}
