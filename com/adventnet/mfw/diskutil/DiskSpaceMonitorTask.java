package com.adventnet.mfw.diskutil;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.ServerInterface;
import com.adventnet.mfw.Starter;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.net.handshake.HandShakeUtil;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DiskSpaceMonitorTask extends TimerTask {
   static final Logger LOGGER = Logger.getLogger(DiskSpaceMonitorTask.class.getName());
   private long lowerLimit = -1L;
   private long upperLimit = -1L;
   private List<String> monitorPathsList = new ArrayList<>();
   private ServerInterface serverInstance = null;
   private DiskSpaceMonitorHandler handler;
   private static String server_home = AppResources.SERVER_HOME;

   public DiskSpaceMonitorTask(long lowerLimit, long upperLimit, String path, DiskSpaceMonitorHandler handler) {
      try {
         this.lowerLimit = lowerLimit;
         this.upperLimit = upperLimit;
         this.handler = handler;
         this.serverInstance = this.getServerInstance();
         this.parseInputPath(path != null ? path : server_home);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception occured while initializing diskSpace Monitoring task ");
         var8.printStackTrace();
      }
   }

   private boolean isDiskMonitoringHandlerEnabled() {
      return this.handler != null;
   }

   private void parseInputPath(String path) {
      String[] tokens = path.split(",");

      for (String pathToMonitor : tokens) {
         if (pathToMonitor.length() > 0) {
            this.monitorPathsList.add(pathToMonitor);
         }
      }
   }

   private void shutDownServer(boolean normal, DiskSpaceStatus status) throws Exception {
      if (this.serverInstance != null) {
         ConsoleOut.println("DiskSpaceMonitor :: disk space is too low [Shutting down server]..free up disk and start again");
         LOGGER.log(Level.SEVERE, "Disk space is too low [Shutting down Server] :: " + status.toString());
         this.serverInstance.shutDown(normal);
      } else {
         this.shutDownDbServer(status);
      }
   }

   private void shutDownDbServer(DiskSpaceStatus status) throws Exception {
      if (this.serverInstance != null) {
         LOGGER.log(Level.FINE, "Trying to shutdown DB Server......");
         this.serverInstance.stopDB();
      }

      ConsoleOut.println("DiskSpaceMonitor :: disk space is too low [Shutting down JVM]..free up disk and start again");
      LOGGER.log(Level.SEVERE, "Disk space is too low [ Shutting down JVM ] :: " + status.toString());
      Runtime.getRuntime().exit(-1);
   }

   private void processExitOperations(DiskSpaceStatus status) throws Exception {
      if (Starter.isStarted()) {
         this.shutDownServer(true, status);
      } else if (HandShakeUtil.isServerListening()) {
         this.shutDownServer(false, status);
      } else {
         this.shutDownDbServer(status);
      }
   }

   private void processHandlerOperations(DiskSpaceStatus status) throws IOException, SecurityException {
      if (this.isDiskMonitoringHandlerEnabled()) {
         this.handler.monitoredDiskUsage(status);
         if (status.getDiskSpaceStatusConstant().equals(DiskSpaceMonitorConstants.DISKSPACE_STATUS.CRITICAL_LIMIT_EXCEEDED)) {
            DiskSpaceMonitorConstants.DISKSPACE_STATUS revalidateDiskSpace = this.handler.preInvokeServerShutDown();
            if (revalidateDiskSpace != null && revalidateDiskSpace.equals(DiskSpaceMonitorConstants.DISKSPACE_STATUS.REVALIDATE)) {
               status.setMessage(this.checkDiskSpaceLimit(status.getMonitoringPath(), this.lowerLimit, this.upperLimit));
            }
         }
      }
   }

   @Override
   public void run() {
      try {
         for (String monitoringPath : this.monitorPathsList) {
            DiskSpaceStatus status = new DiskSpaceStatus(
               monitoringPath,
               new Date().getTime(),
               this.lowerLimit,
               this.upperLimit,
               this.checkDiskSpaceLimit(monitoringPath, this.lowerLimit, this.upperLimit)
            );
            this.processHandlerOperations(status);
            if (status.getDiskSpaceStatusConstant().equals(DiskSpaceMonitorConstants.DISKSPACE_STATUS.CRITICAL_LIMIT_REACHED)) {
               LOGGER.log(Level.WARNING, "Low disk space [Free Up Disk] :: " + status.toString());
            } else if (status.getDiskSpaceStatusConstant().equals(DiskSpaceMonitorConstants.DISKSPACE_STATUS.CRITICAL_LIMIT_EXCEEDED)) {
               this.cancel();
               this.processExitOperations(status);
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   private ServerInterface getServerInstance() throws Exception {
      if (this.serverInstance == null) {
         this.serverInstance = Starter.getServerInstance();
         this.serverInstance = this.serverInstance != null ? this.serverInstance : Starter.getNewServerClassInstance();
      }

      return this.serverInstance;
   }

   public DiskSpaceMonitorConstants.DISKSPACE_STATUS checkDiskSpaceLimit(String pathToCheck, long lowerLimit, long upperLimit) throws IOException, SecurityException {
      long freeSpace = new File(pathToCheck).getFreeSpace();
      if (freeSpace > lowerLimit && freeSpace < upperLimit) {
         return DiskSpaceMonitorConstants.DISKSPACE_STATUS.CRITICAL_LIMIT_REACHED;
      } else {
         return freeSpace < lowerLimit
            ? DiskSpaceMonitorConstants.DISKSPACE_STATUS.CRITICAL_LIMIT_EXCEEDED
            : DiskSpaceMonitorConstants.DISKSPACE_STATUS.THRESHOLD_NOT_REACHED;
      }
   }
}
