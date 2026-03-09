package com.adventnet.sym.adsm.servlet;

import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ADSMServerStatusServlet extends HttpServlet {
   public void doPost(HttpServletRequest servReq, HttpServletResponse servResp) throws ServletException, IOException {
      this.doGet(servReq, servResp);
   }

   public void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
      try {
         String bindAddr = SDInstallUtil.getWebServerAddr(null);
         String remoteAddr = req.getRemoteAddr();
         if (!remoteAddr.equals("127.0.0.1") && !remoteAddr.equals("0:0:0:0:0:0:0:1") && !remoteAddr.equals(bindAddr)) {
            res.sendError(403, "You are not authorized to access this resource.");
            return;
         }

         res.setContentType("text/plain");
         res.getWriter().write("ADSMServerRunning");
      } catch (Exception var5) {
         Logger.getLogger("SSPLogger").log(Level.SEVERE, var5.getMessage());
      }
   }
}
