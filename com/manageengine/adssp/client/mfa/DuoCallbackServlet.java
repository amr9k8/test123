package com.manageengine.adssp.client.mfa;

import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mobile.MobileUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class DuoCallbackServlet extends HttpServlet {
   private static Logger logger = Logger.getLogger(DuoCallbackServlet.class.getName());

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      HttpSession session = request.getSession();

      try {
         String duoCode = request.getParameter("duo_code");
         String duoState = request.getParameter("state");
         String transactionID = request.getParameter("duoV4TransactionID");
         if (transactionID != null) {
            JSONObject duoV4Props = new JSONObject();
            duoV4Props.put("DUO_CODE", duoCode);
            duoV4Props.put("DUO_SESSION_STATE_RECEIVED", duoState);
            DUOAuthenticator.updateDuoV4TransactionDetails(duoV4Props, transactionID);
            if (MobileUtil.isNappWebview(request)) {
               String redirectURI = "napp://result?status=success";
               response.sendRedirect(redirectURI);
            }
         } else if (session.getAttribute("REQUEST_URL") != null && session.getAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI") != null) {
            String accessUrl = session.getAttribute("REQUEST_URL").toString();
            String redirectURI = session.getAttribute("DUO_V4_TO_PRODUCT_REDIRECT_URI").toString();
            session.setAttribute("DUO_CODE", duoCode);
            session.setAttribute("DUO_SESSION_STATE_RECEIVED", duoState);
            if (!DUOAuthenticator.isDuoV4VerificationInSeparateWebSession(session)) {
               response.sendRedirect(accessUrl + redirectURI);
            }
         } else {
            response.setContentType("text/html");
            request.getRequestDispatcher("/jsp/accounts/SessionExpire.jsp").include(request, response);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in DuoCallback : ", var9.getMessage());
      }
   }
}
