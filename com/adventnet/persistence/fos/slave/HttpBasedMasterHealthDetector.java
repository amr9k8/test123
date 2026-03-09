package com.adventnet.persistence.fos.slave;

import com.adventnet.persistence.fos.FOSConfig;
import com.adventnet.persistence.fos.FOSErrorCode;
import com.adventnet.persistence.fos.FOSException;
import com.adventnet.persistence.fos.HttpPollUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

/** @deprecated */
public class HttpBasedMasterHealthDetector implements MasterHealthDetector {
   private FOSConfig config;
   private static final Logger LOG = Logger.getLogger(HttpBasedMasterHealthDetector.class.getName());

   @Override
   public void initialize(FOSConfig config) throws FOSException {
      this.config = config;
   }

   @Override
   public boolean isMasterDown(String masterIP) throws FOSException {
      LOG.log(Level.INFO, "invoking Http based Master health detector");

      try {
         return !HttpPollUtil.getInst().isAlive();
      } catch (Exception var3) {
         if (var3.getMessage().startsWith("HTTP ERROR")) {
            this.config.errorHandler().handleError(new FOSException(FOSErrorCode.ERROR_INCORRECT_POLL_URL, var3.getMessage()));
         } else {
            var3.printStackTrace();
         }

         return true;
      }
   }

   @Override
   public String getName() {
      return "HttpBasedMasterHealthDetector";
   }
}
