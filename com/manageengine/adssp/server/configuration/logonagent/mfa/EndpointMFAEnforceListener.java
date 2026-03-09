package com.manageengine.adssp.server.configuration.logonagent.mfa;

import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentListener;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EndpointMFAEnforceListener extends LogonAgentListener {
   private static Logger logger = Logger.getLogger(EndpointMFAEnforceListener.class.getName());

   @Override
   public void start(String sessionId, List<Properties> selectedComputers, String domainName, String installWith, String installAction) {
      this.processorThread = new EndpointMFAEnforceProcess(sessionId, domainName, selectedComputers, this);
      this.initialize(sessionId, installAction, this.processorThread);
      this.processorThread.start();
   }

   @Override
   public synchronized void updateDB(Properties machineProps) {
      this.installedCount++;

      try {
         String machineGUID = machineProps.getProperty("objectGUID");
         boolean isMachineMFAEnforced = (Boolean)machineProps.get("isMachineMFAEnforced");
         MachineMFAHandler.setEnforcedStatusDB(new String[]{machineGUID}, isMachineMFAEnforced);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "EndpointMFAEnforceListener :: updateDB :: Exception - ", (Throwable)var5);
      }

      try {
         if (this.isCompleted()) {
            logger.log(Level.INFO, "MFA Enforcement completed for Generation Id " + this.generationId);
            ServerThreadPool.getInstance().removeSessionId(this.sessionId);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "EndpointMFAEnforceListener :: updateDB :: Exception - ", (Throwable)var4);
      }
   }
}
