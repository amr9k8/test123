package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.Message;
import org.json.JSONObject;

public class ClusterWideChangeHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void castIPRestrictionConfig(long lastUpdateTimestamp) throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "IP_RESTRICT_CONFIG_UPDATE");
      data.put("LAST_UPDATE_TSTAMP", lastUpdateTimestamp);
      ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 0L);
   }

   public static void resetProductParams() throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "RESET_PRODUCT_PARAMS");
      ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 0L);
   }

   public static void resetProductCentralizedSettingsInCluster() throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "RESET_PRODUCT_CENT_SETTINGS");
      ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 0L);
   }

   public static void updateIsAnyProductIntegratedInCluster() throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "UPDATE_ANY_PDT_INTEGRATED");
      ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 0L);
   }

   public static void resetProductFeatures() throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "RESET_PRODUCT_FEATURES");
      ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 0L);
   }

   public static void sendEventToDBSyncNode(JSONObject eventObject, long eventTime) throws Exception {
      try {
         ClusterManager clusterManager = ClusterManager.getInstance();
         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "DB_SYNC_ADD_EVENT");
         data.put("EVENT", eventObject);
         data.put("EVENT_TIME", eventTime);
         Address address = clusterManager.getAddress((String)ClusterUtil.getPrimaryNodeDetails().get("NODE_NAME"));
         Message retMsg = clusterManager.sendMessage(data, address, 0L);
         Map<String, Object> result = SerializationUtil.deserailize(retMsg.getBuffer());
         JSONObject response = (JSONObject)result.get("RESPONSE_DATA");
         logger.log(Level.INFO, response.toString());
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in sendEventToDBSyncNode - ", (Throwable)var9);
      }
   }
}
