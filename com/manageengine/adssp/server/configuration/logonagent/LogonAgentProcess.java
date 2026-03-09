package com.manageengine.adssp.server.configuration.logonagent;

import java.util.List;
import java.util.Properties;

public abstract class LogonAgentProcess {
   protected List<Properties> computersList;
   protected LogonAgentListener listener;
   protected String sessionId;
   protected String domainName;

   public LogonAgentProcess(String sessionId, String domainName, List<Properties> computersList, LogonAgentListener listener) {
      this.sessionId = sessionId;
      this.domainName = domainName;
      this.computersList = computersList;
      this.listener = listener;
   }

   public abstract void start();

   public abstract void stop();

   public abstract boolean isAlive();

   public String getSessionId() {
      return this.sessionId;
   }

   public List<Properties> getComputersList() {
      return this.computersList;
   }
}
