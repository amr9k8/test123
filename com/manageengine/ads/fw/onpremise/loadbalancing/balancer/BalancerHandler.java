package com.manageengine.ads.fw.onpremise.loadbalancing.balancer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterException;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane.HttpBalancer;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class BalancerHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static Balancer balancer = null;
   private static ADSResourceBundle adsResourceBundle;
   private static JSONObject balancerConfig = null;
   private static String balancerHeaderValue = null;

   public static synchronized Balancer getBalancer() {
      if (balancer == null) {
         String className = ClusterUtil.getClusterParam("BALANCER_CLASS", HttpBalancer.class.getName());

         try {
            balancer = (Balancer)Class.forName(className).newInstance();
         } catch (Exception var2) {
            logger.log(Level.INFO, "", (Throwable)var2);
         }
      }

      return balancer;
   }

   public static synchronized JSONObject updateConfig(JSONObject config, boolean startBalancer) {
      JSONObject resp = new JSONObject();

      try {
         if (startBalancer && !checkPort(config)) {
            throw new ClusterException("ads.cluster.balancer.port_occupied");
         }

         boolean isEnabled = config.optBoolean("IS_BUILTIN_BALANCER_ENABLED", true);
         String primaryNodeIp = config.optString("IP", (String)ClusterUtil.getPrimaryNodeDetails().get("NODE_IP"));
         int port = config.optInt("PORT");
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject dataObject = persistence.get("ADSClusterBalancerConfig", (Criteria)null);
         if (dataObject.isEmpty()) {
            Row row = new Row("ADSClusterBalancerConfig");
            row.set("IP", primaryNodeIp);
            row.set("PORT", port);
            row.set("IS_ENABLED", isEnabled);
            row.set("PROTOCOL", config.optString("PROTOCOL", "http"));
            dataObject.addRow(row);
         } else {
            Row row = dataObject.getFirstRow("ADSClusterBalancerConfig");
            row.set("IP", primaryNodeIp);
            row.set("PORT", port);
            row.set("IS_ENABLED", isEnabled);
            row.set("PROTOCOL", config.optString("PROTOCOL", "http"));
            dataObject.updateRow(row);
         }

         persistence.update(dataObject);
         balancerConfig = null;
         if (startBalancer) {
            if (balancer == null) {
               getBalancer();
            }

            if (balancer.isRunning()) {
               if (isEnabled) {
                  balancer.restart();
               } else {
                  balancer.stop();
               }
            } else if (isEnabled) {
               balancer.start();
            }
         }

         StartupUtil.setProductDetails("BALANCER_PORT", String.valueOf(port));
         resp.put("sSTATUS", adsResourceBundle.getString("ads.cluster.balancer.updated_successfully"));
      } catch (ClusterException var11) {
         ClusterException e = var11;
         logger.log(Level.INFO, "Error in HttpBalancer.updateConfig ..", (Throwable)var11);

         try {
            resp.put("eSTATUS", e.getLocalizedMessage());
         } catch (Exception var10) {
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Error in HttpBalancer.updateConfig ..", (Throwable)var12);

         try {
            resp.put("eSTATUS", adsResourceBundle.getString("ads.cluster.externaldb.error_fetching_db_config"));
         } catch (JSONException var9) {
            logger.log(Level.INFO, "", (Throwable)var12);
         }
      }

      return resp;
   }

   public static boolean checkPort(JSONObject config) {
      int port = config.optInt("PORT", 80);
      boolean isRunning = isBalancerEnabled() && balancer != null && balancer.isRunning();
      boolean checkPort = !isBalancerEnabled() || !isRunning || port != getConfig().optInt("PORT");
      return !checkPort || PersistenceUtil.isPortFree(port, config.optString("IP"));
   }

   public static JSONObject getConfig() {
      try {
         if (balancerConfig == null) {
            JSONObject config = new JSONObject();
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterBalancerConfig", (Criteria)null);
            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow("ADSClusterBalancerConfig");
               config.put("PORT", row.get("PORT"));
               config.put("IS_ENABLED", row.get("IS_ENABLED"));
               config.put("PROTOCOL", row.get("PROTOCOL"));
               config.put("IP", row.get("IP"));
               config.put("STATUS", row.get("STATUS"));
               config.put("BALANCER_ACCESS_URL", ClusterUtil.getClusterParam("BALANCER_ACCESS_URL"));
            }

            balancerConfig = config;
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error in HttpBalancer.getConfig ..", (Throwable)var3);
      }

      return balancerConfig;
   }

   public static boolean isBalancerEnabled() {
      return getConfig().optBoolean("IS_ENABLED", false);
   }

   public static void updateStatus() {
      try {
         String status = adsResourceBundle.getString("ads.cluster.balancer.status.not_runnning");
         if (balancer != null && balancer.isRunning()) {
            status = adsResourceBundle.getString("ads.cluster.balancer.status.runnning");
         }

         updateStatus(status);
      } catch (Exception var1) {
         logger.log(Level.INFO, var1.getMessage(), (Throwable)var1);
      }
   }

   public static void updateStatus(String status) {
      try {
         DataObject balancerDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterBalancerConfig", (Criteria)null);
         if (!balancerDO.isEmpty()) {
            Row row = balancerDO.getFirstRow("ADSClusterBalancerConfig");
            row.set("STATUS", adsResourceBundle.getString(status));
            balancerDO.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(balancerDO);
         }

         balancerConfig = null;
      } catch (Exception var3) {
         logger.log(Level.INFO, var3.getLocalizedMessage(), (Throwable)var3);
      }
   }

   public static void deleteConfig() {
      try {
         Criteria deleteCrit = new Criteria(new Column("ADSClusterBalancerConfig", "IP"), getConfig().optString("IP"), 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
         balancerConfig = null;
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in BalancerHandler.deleteConfig", (Throwable)var1);
      }
   }

   public static void preCheck() throws Exception {
      String primaryProtocol = (String)ClusterUtil.getPrimaryNodeDetails().get("NODE_PROTOCOL");
      List<Map<String, Object>> allNodes = ClusterUtil.getAllNodeDetails();

      for (int i = 0; i < allNodes.size(); i++) {
         Map<String, Object> node = allNodes.get(i);
         if (!primaryProtocol.equalsIgnoreCase((String)node.get("NODE_PROTOCOL"))) {
            getBalancer().stop();
            updateStatus("ads.cluster.balancer.mixed_protocols_found");
            throw new ClusterException("ads.cluster.balancer.mixed_protocols_found");
         }
      }

      String balancerProtocol = getConfig().optString("PROTOCOL");

      for (int ix = 0; ix < allNodes.size(); ix++) {
         Map<String, Object> node = allNodes.get(ix);
         String nodeProtocol = (String)node.get("NODE_PROTOCOL");
         if (balancerProtocol.equalsIgnoreCase("http") && nodeProtocol.equalsIgnoreCase("https")) {
            getBalancer().stop();
            updateStatus("ads.cluster.balancer.update_protocol_to_https");
            throw new ClusterException("ads.cluster.balancer.update_protocol_to_https");
         }
      }
   }

   public static void updateBalancerDetails() {
      JSONObject config = getConfig();
      Map<String, Object> primary = ClusterUtil.getPrimaryNodeDetails();

      try {
         config.put("IP", primary.get("NODE_IP"));
         config.put("PROTOCOL", primary.get("NODE_PROTOCOL"));
         if (config.optInt("PORT", 80) == 80 && "https".equalsIgnoreCase((String)primary.get("NODE_PROTOCOL"))) {
            config.put("PORT", 443);
         }

         updateConfig(config, false);
      } catch (JSONException var3) {
         logger.log(Level.INFO, var3.getMessage(), (Throwable)var3);
      }
   }

   public static String getBalancerHeaderValue() {
      if (balancerHeaderValue == null) {
         balancerHeaderValue = ClusterUtil.getClusterParam("BALANCER_HEADER_VALUE", "");
      }

      return balancerHeaderValue;
   }

   public static void setBalancerHeaderValue() {
      balancerHeaderValue = UUID.randomUUID().toString();
      ClusterUtil.setClusterParam("BALANCER_HEADER_VALUE", balancerHeaderValue);
   }

   static {
      try {
         adsResourceBundle = I18N.getInstance().getBundle();
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }
}
