package com.manageengine.ads.fw.servlet;

import com.manageengine.ads.fw.sso.cookie.Ticket;
import com.manageengine.ads.fw.sso.cookie.TicketHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class GetSSOTicket extends HttpServlet {
   private static Logger out = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String ticket = request.getParameter("ticket");
         String productName = request.getParameter("PRODUCT_NAME");
         String sequenceId = request.getParameter("SEQUENCE_ID");
         Long productId = sequenceId == null ? CommonUtil.getProductId(productName) : CommonUtil.getProductIdBySequenceNo(sequenceId);
         TicketHandler ticketHandler = TicketHandler.init();
         Ticket ticketObj = ticketHandler.getTicketFrmCache(ticket);
         if (ticketObj == null && FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            ticketObj = ticketHandler.getTicketFromCluster(ticket);
         }

         if (ticketObj != null && ADSObjectBuilder.getInstance().getProductDataProviderImpl().isAuthorizedSSOTicket(ticketObj.userId, productId)) {
            if (ticketObj.validUpTo != -1L && System.currentTimeMillis() / 1000L > ticketObj.validUpTo) {
               ticketObj.isValidTicket = false;
            } else if (ticketObj.isValidTicket) {
               JSONObject jsonObj = ticketHandler.getTicketToJSON(ticketObj);
               out.log(Level.FINE, "SSO Ticket Object : {0}", jsonObj.toString());
               CommonUtil.setResponseText(response, jsonObj.toString());
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, var10.getMessage());
      }
   }
}
