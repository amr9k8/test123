package com.manageengine.ads.fw.common.metrack;

import org.json.JSONObject;

public interface METrackerAdapter {
   void updateDetailsInMETracker(METrackerAdapter.Modules var1, JSONObject var2);

   public static enum Modules {
      COMPLIANCE,
      INCIDENT_WORKBENCH,
      GLOBAL_SEARCH;
   }
}
