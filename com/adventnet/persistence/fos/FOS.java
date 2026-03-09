package com.adventnet.persistence.fos;

import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.mfw.Shutdown;
import com.adventnet.mfw.Starter;
import com.adventnet.mfw.modulestartup.ModuleStartStopProcessor;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.fos.filereplication.FileReplicationHandler;
import com.adventnet.persistence.fos.slave.CoreMasterHealthDetector;
import com.adventnet.persistence.fos.slave.MasterHealthDetector;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TimerTask;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** @deprecated */
public class FOS implements ModuleStartStopProcessor {
   public static final String NODE_ALIVE = "alive";
   public static final String NODE_SERVING = "serving";
   public static final String NODE_DOWN = "down";
   public static final String REPL_NO_OP = "none";
   public static final String REPL_READY = "ready";
   public static final String REPL_IN_PROGRESS = "progress";
   private static final String RESTART_MESSAGE = "MLITE_FOS_RESTART";
   private static final Logger LOG = Logger.getLogger(FOS.class.getName());
   private FOS.Mode mode;
   private static FOS.Mode currentMode = null;
   private FOSConfig config = new FOSConfig();
   private ScheduledFuture<?> future;
   private String peerIP = null;
   private long lastCounterValueofMaster = 0L;
   private String lastSeenStatus;
   private FileReplicationHandler replHandler;
   private List<MasterHealthDetector> masterHealthDetectorList = null;
   private boolean ipBinded = false;
   private static com.zoho.clustering.failover.FOSUtil clusteringFOSUtil = null;
   private Thread replCheckThread;
   private boolean replStarted = false;
   private static String server_home = AppResources.SERVER_HOME;

   public void initialize() throws Exception {
      String confFilePath = PersistenceInitializer.getConfigurationValue("fos.conf.file") != null
         ? server_home + File.separator + PersistenceInitializer.getConfigurationValue("fos.conf.file")
         : server_home + File.separator + "conf" + File.separator + "fos.conf";
      LOG.log(Level.FINER, "Loading FOS properties from file {0}", new Object[]{confFilePath});
      Properties props = FileUtils.readPropertyFile(new File(confFilePath));
      this.config.initialize(props);
      this.mode = FOS.Mode.valueOf(this.config.mode().toUpperCase());
      currentMode = this.mode;
      DBUtil.initialize(this.config);
      if (clusteringFOSUtil == null) {
         com.zoho.clustering.failover.FOSUtil.initialize(this.config.toolsDir());
         clusteringFOSUtil = com.zoho.clustering.failover.FOSUtil.getInst();
      }

      if (this.config.httpPollEnabled()) {
         HttpPollUtil.initialize(this.config);
      }
   }

   public void postStartProcess() throws Exception {
      this.config.initializeVersionHandler();
      this.syncPatchDir();
      DBUtil.assertBuildNumber();
      if (this.config.replaceIP() != null) {
         DBUtil.removeEntry(this.config.replaceIP(), this.config.replaceHost());
      }

      DBUtil.addentry(this.config.ipaddr());
      TimerTask task = new FOS.updateTask();
      ScheduledExecutorService counter = Executors.newSingleThreadScheduledExecutor();
      this.future = counter.scheduleAtFixedRate(task, 0L, this.config.updateCounterInterval() * 1000, TimeUnit.MILLISECONDS);
      if (this.mode == FOS.Mode.NEUTRAL) {
         this.mode = this.getMode();
      }

      LOG.log(Level.INFO, " Node starting in [ {0} ] mode", new Object[]{this.mode});
      if (this.mode == FOS.Mode.MASTER) {
         if (this.masterModePrecheck()) {
            this.runInMasterMode();
         } else {
            this.runInSlaveMode();
         }
      }

      if (this.mode == FOS.Mode.SLAVE) {
         if (this.config.publicIPEnabled()) {
            IPHandler.deleteIP(this.config);
         }

         this.runInSlaveMode();
      }
   }

   public void stopProcess() throws Exception {
      LOG.log(Level.INFO, "Stopping FOS....");
      this.setStatusDown();
      if (this.ipBinded) {
         IPHandler.deleteIP(this.config);
      }

      this.future.cancel(false);
   }

   public void preStartProcess() throws Exception {
   }

   private void syncPatchDir() {
      LOG.log(Level.FINER, "Checking for sync patch dir process");
      File syncPatch = new File(server_home + File.separator + "sync_patch_dir");
      if (syncPatch.exists()) {
         LOG.log(Level.INFO, "Syncing patch directory from peer during first start up after ppm applying on other machine");

         try {
            FileReplicationHandler replHandler = (FileReplicationHandler)Class.forName(this.config.ReplicationHandler()).newInstance();
            List<String> files = new ArrayList<>();
            files.add("patch");
            replHandler.replicateOnce(this.config, files);
         } catch (Exception var4) {
            var4.printStackTrace();
            throw new RuntimeException("ERROR_IN_SYNCING_PATCH_AFTER_PPM " + var4.getMessage());
         }

         LOG.log(Level.FINER, "deleting sync_patch_dir");
         syncPatch.delete();
      }
   }

   private boolean masterModePrecheck() throws InterruptedException, DataAccessException {
      if (this.IsOtherNodeRunning()) {
         if (!this.config.isPreferredMasterEnabled()) {
            LOG.log(Level.SEVERE, " Starting as Master failed..Trying to start as Slave");
            return false;
         }

         LOG.log(Level.INFO, "Preferred master not supported yet");
      }

      return true;
   }

   private void runInMasterMode() throws Exception {
      currentMode = FOS.Mode.MASTER;
      DBUtil.updateStatus(this.config.ipaddr(), "serving");
      if (this.config.replicationEnabled() && !this.isLastServingNode()) {
         LOG.log(Level.FINER, "completing pending replication process begin");
         this.replHandler = (FileReplicationHandler)Class.forName(this.config.ReplicationHandler()).newInstance();
         this.replHandler.initialize(this.config, this.config.replConf());
         DBUtil.updateReplState(this.config.ipaddr(), "progress");
         if (!this.replHandler.completePendingReplication()) {
            throw new FOSException(
               FOSErrorCode.ERROR_IN_COMPLETE_PENDING_REPLICATION,
               "Cannot PULL latest changes from peer node. Either the peer node isnot available or due to replication failure. Refer logs for more details."
            );
         }

         DBUtil.updateReplState(this.config.ipaddr(), "ready");
      }

      if (this.config.publicIPEnabled()) {
         LOG.log(Level.FINER, " Binding public IP");
         this.ipBinded = IPHandler.addIP(this.config);
      }

      DBUtil.updateServingTime(this.config.ipaddr());
   }

   private void runInSlaveMode() throws Exception {
      currentMode = FOS.Mode.SLAVE;
      if (this.IsOtherNodeRunning()) {
         this.initializeMasterHealthDetectors();
         this.initializeSlaveReplication();
         this.waitForMaster();
         if (this.lastSeenStatus.equals("serving")) {
            DBUtil.updateStatus(this.peerIP, "down");
         }

         DBUtil.updateStatus(this.config.ipaddr(), "serving");
         if (this.config.isPreferredMasterEnabled()) {
            LOG.info("Preferred master not supported yet");
         }

         this.stopSlaveReplication();
      }

      this.slaveTakeOver();
      LOG.log(Level.SEVERE, "This node has taken over as Master..");
      currentMode = FOS.Mode.MASTER;
      LOG.log(Level.INFO, "Loading EDT DataTypes");
      DataTypeManager.reload();
      LOG.log(Level.INFO, "Loading Custom Attributes");
      MetaDataUtil.loadCustomAttributes(null, false, true);
      if (this.config.publicIPEnabled()) {
         this.ipBinded = IPHandler.addIP(this.config);
      }

      DBUtil.updateServingTime(this.config.ipaddr());
   }

   public void initializeMasterHealthDetectors() throws FOSException, InstantiationException, IllegalAccessException, ClassNotFoundException {
      this.masterHealthDetectorList = new ArrayList<>();
      this.masterHealthDetectorList.add((MasterHealthDetector)Class.forName("com.adventnet.persistence.fos.slave.CoreMasterHealthDetector").newInstance());
      this.masterHealthDetectorList.get(0).initialize(this.config);

      for (String detectorClass : this.config.masterHealthDetectors()) {
         MasterHealthDetector detector = (MasterHealthDetector)Class.forName(detectorClass).newInstance();
         detector.initialize(this.config);
         this.masterHealthDetectorList.add(detector);
      }
   }

   private void slaveTakeOver() throws FOSException, InstantiationException, IllegalAccessException, ClassNotFoundException {
      if (this.config.takeOverHandler() != null) {
         TakeOverHandler handler = (TakeOverHandler)Class.forName(this.config.takeOverHandler()).newInstance();
         handler.onTakeover();
      }
   }

   private void initializeSlaveReplication() throws FOSException, InstantiationException, IllegalAccessException, ClassNotFoundException, InterruptedException, DataAccessException {
      if (this.config.replicationEnabled()) {
         this.replHandler = (FileReplicationHandler)Class.forName(this.config.ReplicationHandler()).newInstance();
         this.replHandler.initialize(this.config, this.config.replConf());
         if (DBUtil.getReplicationState(this.peerIP).equals("progress")) {
            this.startReplWhenReady();
         } else {
            DBUtil.updateReplState(this.config.ipaddr(), "progress");
            this.replHandler.startReplication();
            this.replStarted = true;
         }
      }
   }

   private void stopSlaveReplication() throws FOSException, DataAccessException {
      if (this.config.replicationEnabled()) {
         if (!this.replStarted) {
            this.replCheckThread.interrupt();
         } else {
            this.replHandler.stopReplication();
            this.replHandler.completePendingReplication();
            DBUtil.updateReplState(this.config.ipaddr(), "ready");
         }
      }
   }

   private void waitForMaster() throws FOSException {
      int index = 0;

      while (index < this.masterHealthDetectorList.size()) {
         if (!this.masterHealthDetectorList.get(index).isMasterDown(this.peerIP)) {
            LOG.log(Level.INFO, "Master Health Detector: [ " + this.masterHealthDetectorList.get(index).getName() + " ] isMasterDown:[ false ]");
            index = 0;
         } else {
            LOG.log(Level.INFO, "Master Health Detector: [ " + this.masterHealthDetectorList.get(index).getName() + " ] isMasterDown:[ true ]");
            index++;
         }
      }

      List<String> healthStatus = DBUtil.getHealthStatus(this.peerIP);
      this.lastSeenStatus = healthStatus.get(0);
      this.lastCounterValueofMaster = Long.parseLong(healthStatus.get(1));
   }

   private void startReplWhenReady() {
      this.replCheckThread = new Thread() {
         @Override
         public void run() {
            try {
               while (true) {
                  FOS.LOG.log(Level.FINER, "Waiting for Replication since peer is in REPL_PROGRESS state");
                  if (!DBUtil.getReplicationState(FOS.this.peerIP).equals("ready")) {
                     Thread.sleep(60000L);
                  } else {
                     DBUtil.updateReplState(FOS.this.config.ipaddr(), "progress");
                     FOS.this.replHandler.startReplication();
                     FOS.this.replStarted = true;
                     break;
                  }
               }
            } catch (Throwable var2) {
               FOS.LOG.log(Level.SEVERE, "Exception in start Replication when peer node ready" + var2.getMessage());
            }
         }
      };
      this.replCheckThread.start();
   }

   public FOSConfig getFOSConfig() {
      return this.config;
   }

   public List getMasterHealthDetectors() {
      if (this.masterHealthDetectorList == null) {
         throw new IllegalStateException("MasterHealth detectors has not been initialized yet");
      } else {
         return this.masterHealthDetectorList;
      }
   }

   public boolean isLastServingNode() throws DataAccessException {
      String ip = DBUtil.getLastServingIP();
      if (ip != null && !ip.equals(this.config.ipaddr())) {
         this.peerIP = ip;
         this.config.setPeerIP(this.peerIP);
         return false;
      } else {
         return true;
      }
   }

   private boolean IsOtherNodeRunning() throws InterruptedException, DataAccessException {
      this.peerIP = DBUtil.getServingNodeIP();
      if (this.peerIP == null) {
         return false;
      } else {
         this.config.setPeerIP(this.peerIP);
         return true;
      }
   }

   public String getOtherAliveNode() throws InterruptedException, DataAccessException, FOSException {
      this.peerIP = DBUtil.getOtherNodeIP(true);
      if (this.peerIP != null) {
         this.config.setPeerIP(this.peerIP);
      }

      return this.peerIP;
   }

   public String getOtherNode() throws InterruptedException, DataAccessException, FOSException {
      this.peerIP = DBUtil.getOtherNodeIP(false);
      if (this.peerIP != null) {
         this.config.setPeerIP(this.peerIP);
      }

      return this.peerIP;
   }

   private FOS.Mode getMode() throws InterruptedException, DataAccessException {
      return this.IsOtherNodeRunning() ? FOS.Mode.SLAVE : FOS.Mode.MASTER;
   }

   public static String getCurrentMode() {
      if (currentMode == null) {
         throw new IllegalStateException("FOS has not been initialized yet.");
      } else {
         return currentMode.toString();
      }
   }

   private void setStatusDown() throws DataAccessException {
      DBUtil.updateStatus(this.config.ipaddr(), "down");
   }

   public static void restart(String message) {
      try {
         if (!Starter.extshutdown) {
            if (message.equals("MLITE_FOS_RESTART")) {
               Starter.restart = true;
               String[] arg = new String[]{"localhost", "2"};
               new Shutdown(arg);
            } else {
               LOG.log(Level.SEVERE, "Restart message is incorrect.");
            }
         } else {
            LOG.log(Level.SEVERE, "ShutDown Already Initiated...");
         }
      } catch (Exception var2) {
         LOG.log(Level.SEVERE, "Exception while shutting down requested by http request");
      }
   }

   public static void restart() {
      restart("MLITE_FOS_RESTART");
   }

   public static boolean standAloneMasterHealthCheck() {
      LOG.info("Testing peer node status in standalone mode");

      try {
         FOS fos = new FOS();
         fos.initialize();
         fos.initializeMasterHealthDetectors();
         String peerIP = fos.getOtherAliveNode();
         if (peerIP == null) {
            LOG.info("Standalonecheck : No other live node present in the system");
            return false;
         } else {
            List<MasterHealthDetector> detectorList = fos.getMasterHealthDetectors();
            CoreMasterHealthDetector detector = (CoreMasterHealthDetector)detectorList.get(0);
            if (!detector.checkMasterStatus(peerIP, true)) {
               LOG.log(Level.INFO, "Standalonecheck : Other node : [{0}] is alive.", new Object[]{peerIP});
               return true;
            } else {
               for (int index = 1; index < detectorList.size(); index++) {
                  if (!detectorList.get(index).isMasterDown(peerIP)) {
                     LOG.log(
                        Level.INFO,
                        "Standalonecheck : Master Health Detector: [ {0} ] isOherNodeDown:[ false ]",
                        new Object[]{detectorList.get(index).getName()}
                     );
                     LOG.log(Level.INFO, "Standalonecheck :Other node : [{0}] is alive.", new Object[]{peerIP});
                     return true;
                  }
               }

               LOG.log(Level.INFO, "Standalonecheck :Other node : [{0}] is down.", new Object[]{peerIP});
               return false;
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
         throw new RuntimeException("Error in getting health status of peer node from standalone mode");
      }
   }

   public static boolean isEnabled() throws Exception {
      File file = new File(server_home + File.separator + "conf" + File.separator + "Persistence" + File.separator + "module-startstop-processors.xml");
      if (!file.exists()) {
         return false;
      } else {
         try {
            DocumentBuilder docBuilder = SecurityUtil.createDocumentBuilder(true, false, null);
            Document doc = docBuilder.parse(file);
            Element root = doc.getDocumentElement();
            NodeList connList = root.getElementsByTagName("ModuleStartStopProcessor");
            int length = connList.getLength();
            if (length > 0) {
               for (int i = 0; i < length; i++) {
                  Element connectorEl = (Element)connList.item(i);
                  if (connectorEl.getAttribute("PROCESSOR_NAME").equals("FOS")) {
                     return true;
                  }
               }
            }

            return false;
         } catch (Exception var8) {
            var8.printStackTrace();
            throw var8;
         }
      }
   }

   public static enum Mode {
      MASTER,
      SLAVE,
      NEUTRAL;
   }

   public class updateTask extends TimerTask {
      @Override
      public void run() {
         try {
            this.update();
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }

      private void update() {
         try {
            DBUtil.updateCounter(FOS.this.config.ipaddr());
         } catch (Throwable var2) {
            var2.printStackTrace();
            FOS.restart();
         }
      }
   }
}
