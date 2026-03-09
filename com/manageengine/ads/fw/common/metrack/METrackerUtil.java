package com.manageengine.ads.fw.common.metrack;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class METrackerUtil {
   private static final Logger LOGGER = Logger.getLogger(METrackerUtil.class.getName());

   public static void updateDetailsInMETracker(METrackerAdapter.Modules module, JSONObject details) {
      METrackerAdapter meTrackerAdapter = null;

      try {
         meTrackerAdapter = (METrackerAdapter)ObjectFactory.getInstance().getImpl("METRACKER_ADAPTER");
         if (meTrackerAdapter != null) {
            meTrackerAdapter.updateDetailsInMETracker(module, details);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getting METRACKER ADAPTER", (Throwable)var4);
      }
   }
}
