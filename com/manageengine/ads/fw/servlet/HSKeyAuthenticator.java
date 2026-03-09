package com.manageengine.ads.fw.servlet;

import com.manageengine.ads.fw.api.RestAPIConstants;
import com.manageengine.ads.fw.api.RestAPIKey;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.jgroups.Message;

public class HSKeyAuthenticator extends HttpServlet implements RestAPIConstants {
   public static final String SUCCESS = "SUCCESS";
   public static final String FAILED = "FAILED";
   private static Logger out = Logger.getLogger("ADSLogger");

   public void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         String message = "FAILED";
         RestAPIKey.getInstance();
         String apiKey = RestAPIKey.getKey();
         String handShakeKey = request.getParameter("HANDSHAKE_KEY");
         if (handShakeKey.equals(apiKey)) {
            message = "SUCCESS";
         }

         boolean isClusteringActive = FeatureUtil.isFeatureConfigured("LOAD_BALANCING") && ClusterUtil.isClusteringActive();
         if (isClusteringActive && !"SUCCESS".equalsIgnoreCase(message)) {
            message = this.verifyKeyInOtherClusterNode(handShakeKey);
         }

         PrintWriter out = response.getWriter();
         response.setContentType("text/html");
         out.println(message);
         out.close();
      } catch (Exception var8) {
         HSKeyAuthenticator.out.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   private String verifyKeyInOtherClusterNode(String handShakeKey) {
      String message = "FAILED";

      try {
         String nodeName = handShakeKey.split("_")[1];
         HashMap data = ClusterUtil.constructData("VERIFY_HS_KEY");
         data.put("HS_KEY", handShakeKey);
         Message msg = ClusterManager.getInstance().sendMessage(data, ClusterManager.getInstance().getAddress(nodeName), 5000L);
         message = (String)SerializationUtil.deserailize(msg.getBuffer()).get("RESPONSE_DATA");
      } catch (Exception var6) {
         out.log(Level.INFO, "", (Throwable)var6);
      }

      return message;
   }
}
