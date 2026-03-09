package com.zoho.waf.agent;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Logger;

public class WAFAgent {
   private static final Logger LOGGER = Logger.getLogger(WAFAgent.class.getName());
   private static final String AGENT_ID = "AGENT_ID";
   private static final String USER = "USER";
   private static final String IP = "IP";
   private static final String PORT = "PORT";
   private static final String AGENT_ENABLED = "AGENT_ENABLED";
   public static final String CONTROL_SERVER_URL = "CONTROL_SERVER_URL";
   private String agentId;
   private String user;
   private String ip;
   private int port;
   private boolean agentEnabled;
   private String agentVersion;

   public WAFAgent(DataFormat format) {
      this.agentId = format.getString("AGENT_ID");
      this.user = format.getString("USER");
      this.ip = format.getString("IP");
      Object port = format.get("PORT");
      if (port != null) {
         this.port = port instanceof Integer ? (Integer)port : Integer.parseInt((String)port);
      }

      Object agentEnabled = format.get("AGENT_ENABLED");
      this.agentEnabled = agentEnabled instanceof Boolean ? (Boolean)agentEnabled : true;
   }

   public WAFAgent(String agentId, String user, String ip) {
      this(agentId, user, ip, 8080);
   }

   public WAFAgent(String agentId, String user, String ip, int port) {
      this.agentId = agentId;
      this.user = user;
      this.ip = ip;
      this.port = port;
      this.agentEnabled = true;
   }

   public String getAgentId() {
      return this.agentId;
   }

   public String getUser() {
      return this.user;
   }

   public String getIp() {
      return this.ip;
   }

   public int getPort() {
      return this.port;
   }

   public boolean isAgentEnabled() {
      return this.agentEnabled;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("AGENT_ID", this.getAgentId());
      data.put("USER", this.getUser());
      data.put("IP", this.getIp());
      data.put("PORT", this.getPort());
      data.put("AGENT_ENABLED", this.isAgentEnabled());
      return data;
   }
}
