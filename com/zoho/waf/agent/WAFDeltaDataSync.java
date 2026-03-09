package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.listener.ConfigType;
import com.zoho.waf.agent.listener.ConfigurationListenerManager;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class WAFDeltaDataSync {
   private static final Logger LOGGER = Logger.getLogger(WAFDeltaDataSync.class.getName());
   private WAFLocalCacheStore localCacheStore;
   private WAFAgentProxy agentProxy;
   private long version;

   public WAFDeltaDataSync(WAFAgentProxy agentProxy, WAFLocalCacheStore localCacheStore) {
      this.localCacheStore = localCacheStore;
      this.agentProxy = agentProxy;
      this.version = agentProxy.getHeartBeat().getDataSyncedVersion();
   }

   public void updateData(DataFormat fetchedData) {
      Collection<DataFormat> dataObj = fetchedData.getAllChildAsFormat("sync_data");
      if (dataObj != null && !dataObj.isEmpty()) {
         try {
            this.removeVersion();

            for (DataFormat data : dataObj) {
               JSONObject jsonObj = (JSONObject)data.getOriginal();
               if (jsonObj.has("version")) {
                  this.version = jsonObj.getLong("version");
               } else if (ConfigType.CONTROL_MESSAGE.name().equals(jsonObj.optString("key"))) {
                  String controlMessage = this.getMessage(jsonObj.optJSONArray("data"));
                  this.setControlMessage(true, controlMessage);
               }

               if (!ConfigurationListenerManager.notifyData(jsonObj)) {
                  long version = jsonObj.optLong("version");
                  LOGGER.log(Level.SEVERE, "AGENT SKIPPED VERSION {0}.Data:{1}", new Object[]{version, jsonObj});
                  this.setControlMessageStatusStatus(false);
               }
            }
         } catch (Exception var18) {
            LOGGER.log(Level.SEVERE, "Agent sync failed with error: {0}", var18.toString());
         } catch (Throwable var19) {
            LOGGER.log(Level.SEVERE, "Agent sync failed with exception: {0}", var19.toString());
         } finally {
            try {
               this.updateVersion(this.version);
            } catch (WAFAgentException var17) {
               LOGGER.log(Level.SEVERE, "Agent sync failed with WAFAgentException: {0}", var17.toString());
            }
         }
      }

      DataFormat heartBeatData = fetchedData.getFirstChildAsFormat("heart_beat_data");
      if (heartBeatData != null) {
         Object agentVersion = heartBeatData.get("AGENT_VERSION");
         if (agentVersion != null && !agentVersion.equals(this.agentProxy.getHeartBeat().getAgentVersion())) {
            LOGGER.log(Level.SEVERE, "Agent version updated from {0} to {1}", new Object[]{this.agentProxy.getHeartBeat().getAgentVersion(), agentVersion});
            this.updateAgentVersion(agentVersion);
         }
      }
   }

   private void updateAgentVersion(Object agentVersion) {
      this.agentProxy.getHeartBeat().setAgentVersion((String)agentVersion);
      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);

      try {
         this.localCacheStore.storeHeartBeat(dataSync);
      } catch (WAFAgentException var4) {
         LOGGER.log(Level.SEVERE, "Milestone update in file failed with exception WAFAgentException: {0}", (Throwable)var4);
      }
   }

   private void setControlMessage(boolean status, String controlMessage) throws WAFAgentException {
      this.agentProxy.getHeartBeat().setControlMessage(controlMessage);
      this.setControlMessageStatusStatus(status);
   }

   private String getMessage(JSONArray arrData) {
      JSONObject obj = arrData.optJSONObject(0);
      return obj != null ? obj.optString("command") : null;
   }

   private void removeVersion() throws WAFAgentException {
      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      dataSync.put("DATA_SYNCED_VERSION", null);
      this.localCacheStore.storeHeartBeat(dataSync);
   }

   private void setControlMessageStatusStatus(Boolean status) throws WAFAgentException {
      this.agentProxy.getHeartBeat().setControlMessageStatus(status);
      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(dataSync);
   }

   private void updateVersion(long version) throws WAFAgentException {
      this.agentProxy.getHeartBeat().setDataSyncedVersion(version);
      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(dataSync);
   }
}
