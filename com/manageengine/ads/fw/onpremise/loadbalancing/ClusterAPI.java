package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ClusterAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ClusterAPI clusterAPI = new ClusterAPI();

   public static synchronized ClusterAPI getInstance() {
      return clusterAPI;
   }

   public void getDetails(HttpServletRequest request, HttpServletResponse response) {
      try {
         String balancer = request.getHeader("balancer");
         JSONObject clusterDetails = ClusterHandler.getClusterDetails();
         clusterDetails.put("IS_BALANCER", balancer != null);
         CommonUtil.setResponseJSON(response, clusterDetails.toString());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ClusterAPI.getDetails", (Throwable)var5);
      }
   }

   public void createCluster(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reqJSON = JSONUtil.convertRequestToJSON(request);
         reqJSON.put("CONTEXT", request.getContextPath());
         CommonUtil.setResponseJSON(response, ClusterHandler.createCluster(reqJSON));
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ClusterAPI.createCluster", (Throwable)var4);
      }
   }

   public void modifyCluster(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reqJSON = JSONUtil.convertRequestToJSON(request);
         reqJSON.putOpt("balancer", request.getHeader("balancer"));
         reqJSON.put("CONTEXT", request.getContextPath());
         CommonUtil.setResponseJSON(response, ClusterHandler.modifyCluster(reqJSON));
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }

   public void updateSchedulerNode(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reqJSON = JSONUtil.convertRequestToJSON(request);
         CommonUtil.setResponseJSON(response, ClusterHandler.updateSchedulerNode(reqJSON));
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }

   public void restartSchedulerNode(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject reqJSON = JSONUtil.convertRequestToJSON(request);
         CommonUtil.setResponseJSON(response, ClusterHandler.restartSchedulerNode(reqJSON));
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }
}
