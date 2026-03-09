package com.manageengine.adssp.server.configuration.logonagent.installer;

import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DNSIPCache;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentProcess;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LogonAgentInstallationProcess extends LogonAgentProcess implements Runnable {
   private static Logger logger = Logger.getLogger(LogonAgentInstallationProcess.class.getName());
   private String installWith;
   private Thread process = null;

   public LogonAgentInstallationProcess(
      String sessionId, String domainName, List<Properties> computersList, LogonAgentInstallationListener listener, String installWith
   ) {
      super(sessionId, domainName, computersList, listener);
      this.installWith = installWith;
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
      try {
         ArrayList arrList = CommonUtil.getDomainUserDetails(this.domainName);
         ServerThreadPool serverPool = ServerThreadPool.getInstance();
         serverPool.addSessionId(this.sessionId);
         logger.log(Level.INFO, "ThreadPool Action starts");

         for (Properties machineProp : this.computersList) {
            try {
               String dnsHost = machineProp.getProperty("dNSHostName");
               if (dnsHost == null) {
                  machineProp.put("dNSHostName", "--");
               }

               String installWithProp = this.installWith != null && this.installWith.equalsIgnoreCase("2") ? "dNSHostName" : "sAMAccountName";
               String clientMachine = machineProp.getProperty(installWithProp);
               if (machineProp.getProperty("computerIP") == null) {
                  machineProp.setProperty("computerIP", DNSIPCache.getInstance().getIP(clientMachine));
               }

               LogonAgentInstallationHandler.generateAccessKey(machineProp);
               LogonAgentInstallationProcess.AgentRunnable agentRunnable = new LogonAgentInstallationProcess.AgentRunnable(
                  machineProp, (LogonAgentInstallationListener)this.listener, (String)arrList.get(0), (String)arrList.get(1), installWithProp
               );
               serverPool.runTask(this.sessionId, agentRunnable);
            } catch (Exception var9) {
               var9.printStackTrace();
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   class AgentRunnable implements Runnable {
      private LogonAgentInstallationListener listener;
      String userName;
      String passWord;
      String installWith;
      Properties machineProp;

      AgentRunnable(Properties machineProperty, LogonAgentInstallationListener lis, String adminUser, String password, String installWith) {
         this.machineProp = machineProperty;
         this.listener = lis;
         this.userName = adminUser;
         this.passWord = password;
         this.installWith = installWith;
      }

      @Override
      public void run() {
         try {
            this.listener.setAgentInstallCallCount();
            GinaUtil.installPackage(this.machineProp, this.userName, this.passWord, this.installWith);
            this.listener.updateDB(this.machineProp);
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }
   }
}
