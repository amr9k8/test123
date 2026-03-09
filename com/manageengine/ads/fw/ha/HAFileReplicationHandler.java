package com.manageengine.ads.fw.ha;

import com.adventnet.persistence.fos.FOSConfig;
import com.adventnet.persistence.fos.FOSErrorHandler;
import com.adventnet.persistence.fos.FOSException;
import com.adventnet.persistence.fos.IPHandler;
import com.adventnet.persistence.fos.filereplication.DefaultFileReplicationHandler;
import java.util.logging.Logger;

public class HAFileReplicationHandler extends DefaultFileReplicationHandler {
   private static final Logger OUT = Logger.getLogger(HAFileReplicationHandler.class.getName());
   private String masterIP;
   private FOSErrorHandler replErrorHandler;

   public void initialize(FOSConfig config, String confPath) throws FOSException {
      super.initialize(config, confPath);
      this.masterIP = config.getPeerIP();
      this.replErrorHandler = config.errorHandler();
   }

   public boolean completePendingReplication() {
      OUT.info("HAFileReplicationHandler : Completing pending replication in slave");
      if (!IPHandler.ping(this.masterIP)) {
         OUT.info("HAFileReplicationHandler : Server not reachable, hence skipping replication on take over.");
         return true;
      } else {
         return super.completePendingReplication();
      }
   }
}
