package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Message;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClusterPreChecks {
   private static ADSResourceBundle adsResourceBundle;

   static void preCheckForCreateCluster(JSONObject request) throws Exception {
      if (ClusterUtil.isClusteringEnabled()) {
         throw new ClusterException("ads.cluster.prechecks.cluster_already_enabled");
      } else {
         LoadBalancerPreCheck lbPreCheckInterface = ADSObjectBuilder.getInstance().getLBPrecheckInnterface();
         lbPreCheckInterface.createClusterPreCheck();
         JSONObject config = new JSONObject(request.optString("CONFIG", new JSONObject().toString()));
         if (HAHandler.isHAEnabled()) {
            throw new ClusterException("ads.cluster.precheck.ha_enabled");
         } else if (!BalancerHandler.checkPort(config.getJSONObject("BALANCER"))) {
            throw new ClusterException(adsResourceBundle.getString("ads.cluster.balancer.port_occupied"));
         } else {
            String host = StartupUtil.getProductDetails("HOST", null);
            if (host != null && !CommonUtil.isLoopbackAddress(host) && !host.equals("localhost")) {
               try {
                  JSONArray secondaries = config.getJSONArray("SECONDARIES");
                  JSONObject primary = config.getJSONObject("PRIMARY");
                  primary = ClusterHandler.getCurrNodeDetails(primary);
                  if (!primary.getBoolean("IS_PRIMARY")) {
                     throw new ClusterException("ads.cluster.precheck.only_curr_node_primary");
                  } else {
                     String protocol = primary.optString("NODE_PROTOCOL", null);

                     for (int i = 0; i < secondaries.length(); i++) {
                        if (!secondaries.getJSONObject(i).get("NODE_PROTOCOL").equals(protocol)) {
                           throw new ClusterException("ads.cluster.precheck.sec_protocol_different");
                        }
                     }

                     List<String> nodeNames = new ArrayList<>();

                     for (int ix = 0; ix < secondaries.length(); ix++) {
                        JSONObject node = secondaries.getJSONObject(ix);
                        String nodeName = node.optString("NODE_NAME", null);
                        if (nodeNames.contains(nodeName)) {
                           throw new ClusterException("ads.cluster.precheck.node_name_unique");
                        }

                        nodeNames.add(nodeName);
                     }

                     for (int ix = 0; ix < secondaries.length(); ix++) {
                        JSONObject node = secondaries.getJSONObject(ix);
                        if (node.optBoolean("IS_PRIMARY")) {
                           throw new ClusterException("ads.cluster.precheck.invalid_node_details");
                        }
                     }

                     for (int ixx = 0; ixx < secondaries.length(); ixx++) {
                        int count = 0;
                        JSONObject node = secondaries.getJSONObject(ixx);
                        if (node.optString("NODE_IP").equalsIgnoreCase(primary.optString("NODE_IP"))
                           && node.optString("NODE_PORT").equalsIgnoreCase(primary.optString("NODE_PORT"))) {
                           count++;
                        }

                        for (int j = 0; j < secondaries.length(); j++) {
                           JSONObject sec = secondaries.getJSONObject(j);
                           if (node.optString("NODE_IP").equalsIgnoreCase(sec.optString("NODE_IP"))
                              && node.optString("NODE_PORT").equalsIgnoreCase(sec.optString("NODE_PORT"))) {
                              count++;
                           }
                        }

                        if (count > 1) {
                           throw new ClusterException("ads.cluster.precheck.same_node_not_allowed");
                        }
                     }
                  }
               } catch (JSONException var13) {
                  throw new ClusterException("ads.cluster.precheck.invalid_node_details");
               }
            } else {
               throw new ClusterException("ads.cluster.prechecks.check_primary_ip_for_non_loopback");
            }
         }
      }
   }

   static void updatePreCheck(JSONObject updatedNodeDetails) throws ClusterException {
      if (!ClusterUtil.isPrimaryNode()) {
         throw new ClusterException("ads.cluster.precheck.node_update_primary");
      } else {
         try {
            Map e = ClusterUtil.getNodeDetails(CommonUtil.getProductId().toString(), updatedNodeDetails.optString("NODE_NAME", null));
         } catch (Exception var2) {
            throw new ClusterException("ads.cluster.precheck.invalid_node_details");
         }
      }
   }

   static void addNewNodesPreCheck(JSONArray newNodes) throws Exception {
      if (!ClusterUtil.isPrimaryNode()) {
         throw new ClusterException("ads.cluster.precheck.node_update_primary");
      } else {
         List<Map<String, Object>> existingNodes = ClusterUtil.getAllNodeDetails();
         List<String> existingNodeNames = new ArrayList<>();

         for (int i = 0; i < existingNodes.size(); i++) {
            Map<String, Object> temp = existingNodes.get(i);
            existingNodeNames.add((String)temp.get("NODE_NAME"));
         }

         for (int i = 0; i < newNodes.length(); i++) {
            JSONObject nodeData = newNodes.getJSONObject(i);
            if (!nodeData.optString("NODE_PROTOCOL").equals(ClusterUtil.getPrimaryNodeDetails().get("NODE_PROTOCOL"))) {
               throw new ClusterException("ads.cluster.precheck.sec_protocol_different");
            }

            if (nodeData.optBoolean("IS_PRIMARY")) {
               throw new ClusterException("ads.cluster.externaldb.error_fetching_db_config");
            }

            String nodeName = nodeData.optString("NODE_NAME");
            if (existingNodeNames.contains(nodeName)) {
               throw new ClusterException("ads.cluster.externaldb.error_fetching_db_config");
            }
         }
      }
   }

   static void preRemoveCheck(String nodeName) throws Exception {
      if (!ClusterUtil.isPrimaryNode()) {
         throw new ClusterException("ads.cluster.precheck.node_update_primary");
      } else if (ClusterUtil.getPrimaryNodeDetails().get("NODE_NAME").equals(nodeName)) {
         throw new ClusterException("ads.cluster.externaldb.error_fetching_db_config");
      }
   }

   public static JSONArray clusterStartupChecks() {
      JSONArray err = new JSONArray();
      if (!ClusterUtil.isClusteringEnabled()) {
         return err;
      } else {
         if (!checkBuildNumber()) {
            err.put(adsResourceBundle.getString("ads.cluster.cluster_status.build_num_mismatch"));
         }

         if (checkScheduler()) {
            err.put(adsResourceBundle.getString("ads.cluster.cluster_status.scheduler_not_running_restart_needed"));
         }

         return err;
      }
   }

   static boolean checkScheduler() {
      try {
         return ClusterUtil.isSchedulerNode() && "true".equalsIgnoreCase(System.getProperty("ignore.scheduler", "false"));
      } catch (Exception var1) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var1);
         return false;
      }
   }

   public static boolean checkBuildNumber() {
      String buildNo = ClusterUtil.getClusterParam("PRIMARY_BUILD_NO");
      return buildNo != null && buildNo.equals(CommonUtil.getBuildNumber());
   }

   public static void modifyPreCheck(JSONObject config) throws ClusterException, JSONException {
      JSONArray errArray = new JSONArray();
      if (!ClusterUtil.isPrimaryNode()) {
         errArray.put(adsResourceBundle.getString("ads.cluster.precheck.cluster_modify_only_primary"));
      }

      JSONArray updatedNodes = JSONUtil.getMatchingJSON(config.getJSONArray("SECONDARIES"), "STATE", "UPDATED");

      for (int i = 0; i < updatedNodes.length(); i++) {
         JSONObject node = updatedNodes.getJSONObject(i);
         String nodeName = node.optString("NODE_NAME", null);
         if (!ClusterUtil.isNodeActive(nodeName)) {
            errArray.put(nodeName + " : " + adsResourceBundle.getString("ads.cluster.precheck.node_inactive_cannot_modify"));
         } else {
            String protocol = (String)ClusterUtil.getNodeDetails(nodeName).get("NODE_PROTOCOL");
            String primaryProtocol = (String)ClusterUtil.getPrimaryNodeDetails().get("NODE_PROTOCOL");
            if (!protocol.equalsIgnoreCase(primaryProtocol)) {
               errArray.put(nodeName + " : " + adsResourceBundle.getString("ads.cluster.update_node_details.protocol_mismatch"));
            } else {
               HashMap<String, Object> data = ClusterUtil.constructData("VERIFY_SEC_DETAILS");
               data.put("NODE_DETAILS", node);

               try {
                  Message msg = ClusterManager.getInstance().sendMessage(data, nodeName);
                  Map<String, Object> response = SerializationUtil.deserailize(msg.getBuffer());
                  JSONObject resp = (JSONObject)response.get("RESPONSE_DATA");
                  if (resp.has("eSTATUS")) {
                     errArray.put(nodeName + " : " + resp.optString("eSTATUS", null));
                  }
               } catch (Exception var12) {
                  errArray.put(nodeName + " : " + adsResourceBundle.getString("ads.cluster.update_node_details.error"));
               }
            }
         }
      }

      JSONArray removed = JSONUtil.getMatchingJSON(config.getJSONArray("SECONDARIES"), "STATE", "REMOVED");
      if (removed.length() != config.getJSONArray("SECONDARIES").length() && !BalancerHandler.checkPort(config.getJSONObject("BALANCER"))) {
         errArray.put(adsResourceBundle.getString("ads.cluster.balancer.port_occupied"));
      }

      if (errArray.length() >= 1) {
         StringBuilder msg = new StringBuilder();

         for (int ix = 0; ix < errArray.length(); ix++) {
            msg.append("<li style=\"margin-left: 10px;\">").append(errArray.optString(ix, null)).append("</li>");
         }

         throw new ClusterException(msg.toString());
      }
   }

   static {
      try {
         adsResourceBundle = I18N.getInstance().getBundle();
      } catch (Exception var1) {
         Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var1);
      }
   }
}
