package com.manageengine.adssp.server.configuration.logonagent;

import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class LogonAgentListener {
   private static final Logger LOGGER = Logger.getLogger(LogonAgentListener.class.getName());
   protected int installedCount;
   protected int agentInstallCallCount;
   protected String installAction;
   protected String sessionId;
   protected Long generationId;
   protected LogonAgentProcess processorThread = null;

   public void initialize(String sessionId, String installAction, LogonAgentProcess processorThread) {
      this.agentInstallCallCount = 0;
      this.installAction = installAction;
      this.sessionId = sessionId;
      this.processorThread = processorThread;
   }

   public abstract void start(String var1, List<Properties> var2, String var3, String var4, String var5);

   public abstract void updateDB(Properties var1);

   public void stop() {
      if (this.processorThread != null && this.processorThread.isAlive()) {
         this.processorThread.stop();
      }

      (new Thread() {
         @Override
         public void run() {
            while (!LogonAgentListener.this.isCompleted()) {
               try {
                  Thread.sleep(1000L);
               } catch (Exception var2) {
                  LogonAgentListener.LOGGER.log(Level.SEVERE, "LogonAgentListener :: stop :: Exception - ", (Throwable)var2);
               }
            }

            ServerThreadPool.getInstance().removeSessionId(LogonAgentListener.this.sessionId);
         }
      }).start();
   }

   public String getInstallAction() {
      return this.installAction;
   }

   public synchronized void setAgentInstallCallCount() {
      this.agentInstallCallCount++;
   }

   public Long getGenerationId() {
      return this.generationId;
   }

   public void setGenerationId(Long genId) {
      this.generationId = genId;
   }

   public List<Properties> getComputersList() {
      return this.processorThread.getComputersList();
   }

   public boolean isCompleted() {
      return this.installedCount >= this.agentInstallCallCount && !this.processorThread.isAlive();
   }

   public int getInstalledCount() {
      return this.installedCount;
   }

   public boolean isStopped() {
      return !this.processorThread.isAlive();
   }
}
