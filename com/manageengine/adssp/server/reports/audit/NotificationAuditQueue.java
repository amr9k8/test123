package com.manageengine.adssp.server.reports.audit;

import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NotificationAuditQueue extends Thread {
   public static Logger auditLogger = Logger.getLogger(NotificationAuditQueue.class.getName());
   private boolean shutDown = false;
   private Hashtable notificationStatus = new Hashtable();

   public NotificationAuditQueue() {
      auditLogger.log(Level.INFO, "Initializing NotificationAuditQueue");
      this.start();
   }

   @Override
   public void run() {
      try {
         while (true) {
            if (!this.shutDown) {
               this.checkAndProcess();
            } else {
               this.process();
               break;
            }
         }
      } catch (Exception var2) {
         auditLogger.log(Level.INFO, var2.getMessage());
      }
   }

   public void checkAndProcess() {
      this.waitForUpdate(500L);
      this.process();
   }

   public synchronized void waitForUpdate(long t) {
      try {
         super.wait(t);
      } catch (Exception var4) {
         auditLogger.log(Level.INFO, var4.getMessage());
      }
   }

   public void process() {
      try {
         Hashtable notificationProps = null;
         synchronized (this.notificationStatus) {
            notificationProps = this.notificationStatus;
            this.notificationStatus = new Hashtable();
         }

         SoonToExpireHandler.getInstance();
         SoonToExpireHandler.addSTEDeliveryReport(notificationProps);
      } catch (Exception var5) {
         auditLogger.log(Level.INFO, var5.getMessage());
      }
   }

   public void shutDown() {
      auditLogger.log(Level.INFO, "Shutdown the NotificationAuditQueue");
      this.shutDown = true;
   }

   public void addToQueue(String key, Hashtable statusProps) {
      synchronized (this.notificationStatus) {
         this.notificationStatus.put(key, statusProps);
      }
   }
}
