package com.zoho.waf.agent;

import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFAgentHeartBeat {
   public static final String DATA_SYNCED_VERSION = "DATA_SYNCED_VERSION";
   public static final String AGENT_VERSION = "AGENT_VERSION";
   public static final String HEART_BEAT_RETRY = "HEART_BEAT_RETRY";
   public static final String CONTROLMESSAGE_STATUS = "CONTROLMESSAGE_STATUS";
   public static final String CONTROLMESSAGE = "CONTROLMESSAGE";
   private long dataVersion = -1L;
   private String agentVersion;
   private int retry = 0;
   private Boolean controlMessageStatus = null;
   private String controlMessage;

   public WAFAgentHeartBeat(DataFormat format) {
      if (format != null) {
         this.dataVersion = WAFCommonUtil.toLong(format.get("DATA_SYNCED_VERSION"));
         this.agentVersion = format.getString("AGENT_VERSION");
         this.retry = WAFCommonUtil.toInt(format.get("HEART_BEAT_RETRY"));
         Object commandStatus = format.get("CONTROLMESSAGE_STATUS");
         if (commandStatus != null) {
            this.controlMessageStatus = WAFCommonUtil.toBoolean(commandStatus);
         }

         Object commandMessage = format.get("CONTROLMESSAGE");
         if (commandMessage != null) {
            this.controlMessage = (String)commandMessage;
         }
      }
   }

   public long getDataSyncedVersion() {
      return this.dataVersion;
   }

   void setDataSyncedVersion(long agentSyncVersion) {
      this.dataVersion = agentSyncVersion;
   }

   public String getAgentVersion() {
      return this.agentVersion;
   }

   public int getRetry() {
      return this.retry;
   }

   public void increaseRetry() {
      this.retry++;
   }

   public void setRetry(int retry) {
      this.retry = retry;
   }

   void setAgentVersion(String agentSyncVersion) {
      this.agentVersion = agentSyncVersion;
   }

   public void setControlMessageStatus(Boolean commandStatus) {
      this.controlMessageStatus = commandStatus;
   }

   public Boolean getControlMessageStatus() {
      return this.controlMessageStatus;
   }

   public void setControlMessage(String commandMessage) {
      this.controlMessage = commandMessage;
   }

   public void cleanControlMessageData() {
      this.controlMessage = null;
      this.controlMessageStatus = null;
   }

   public String getControlMessage() {
      return this.controlMessage;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("DATA_SYNCED_VERSION", this.dataVersion);
      if (this.agentVersion != null) {
         data.put("AGENT_VERSION", this.agentVersion);
      }

      data.put("HEART_BEAT_RETRY", this.retry);
      if (this.controlMessageStatus != null) {
         data.put("CONTROLMESSAGE_STATUS", this.controlMessageStatus);
      }

      if (this.controlMessage != null) {
         data.put("CONTROLMESSAGE", this.controlMessage);
      }

      return data;
   }
}
