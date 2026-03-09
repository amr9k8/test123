package com.manageengine.adssp.server.configuration.logonagent.mfa;

import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.DNSIPCache;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentProcess;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EndpointMFAEnforceProcess extends LogonAgentProcess implements Runnable {
   private static Logger logger = Logger.getLogger(EndpointMFAEnforceProcess.class.getName());
   private Thread process = null;

   public EndpointMFAEnforceProcess(String sessionId, String domainName, List<Properties> computersList, EndpointMFAEnforceListener listener) {
      super(sessionId, domainName, computersList, listener);
      this.process = new Thread(this);
   }

   @Override
   public void start() {
      this.process.start();
   }

   @Override
   public boolean isAlive() {
      return this.process.isAlive();
   }

   @Override
   public void stop() {
      this.process.stop();
   }

   @Override
   public void run() {
      ServerThreadPool serverPool = ServerThreadPool.getInstance();

      try {
         serverPool.addSessionId(this.sessionId);
         logger.log(Level.INFO, "ThreadPool Action starts");

         for (Properties machineProp : this.computersList) {
            try {
               String dnsHost = machineProp.getProperty("dNSHostName");
               if (dnsHost == null) {
                  machineProp.put("dNSHostName", "--");
               }

               if (machineProp.getProperty("computerIP") == null) {
                  machineProp.setProperty("computerIP", DNSIPCache.getInstance().getIP(machineProp.getProperty("sAMAccountName")));
               }

               String computerGuid = machineProp.getProperty("objectGUID");
               Properties customProps = new Properties();
               if (machineProp.containsKey("isMachineMFAEnforced")) {
                  customProps.put("IS_MFA_ENFORCED", Boolean.toString((Boolean)machineProp.get("isMachineMFAEnforced")));
               } else {
                  customProps.put("IS_MFA_ENFORCED", "false");
               }

               EndpointMFAEnforceProcess.AgentCustomizer agentCustomizer = new EndpointMFAEnforceProcess.AgentCustomizer(
                  computerGuid, machineProp, customProps, (EndpointMFAEnforceListener)this.listener
               );
               serverPool.runTask(this.sessionId, agentCustomizer);
            } catch (Exception var8) {
               logger.log(Level.SEVERE, "EndpointMFAEnforceProcess :: run :: Exception - ", (Throwable)var8);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "EndpointMFAEnforceProcess :: run :: Exception - ", (Throwable)var9);
      }
   }

   class AgentCustomizer implements Runnable {
      private EndpointMFAEnforceListener listener;
      Properties machineProps;
      Properties customProps;
      String computerGuid;

      AgentCustomizer(String computerGuid, Properties machineProps, Properties customProps, EndpointMFAEnforceListener listener) {
         this.computerGuid = computerGuid;
         this.machineProps = machineProps;
         this.customProps = customProps;
         this.listener = listener;
      }

      @Override
      public void run() {
         try {
            this.listener.setAgentInstallCallCount();
            MachineMFAHandler.setEnforcedStatusAgent(this.computerGuid, this.customProps);
            String status = this.customProps.getProperty("status");
            this.machineProps.put("enforcementStatus", status);
            this.listener.updateDB(this.machineProps);
         } catch (Exception var2) {
            EndpointMFAEnforceProcess.logger.log(Level.SEVERE, "EndpointMFAEnforceProcess :: AgentCustomizer :: run :: Exception - ", (Throwable)var2);
         }
      }
   }
}
