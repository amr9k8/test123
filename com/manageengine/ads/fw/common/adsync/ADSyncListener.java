package com.manageengine.ads.fw.common.adsync;

import com.manageengine.ads.fw.common.ldap.ad.ADSADListener;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.util.ArrayList;
import java.util.Properties;

public class ADSyncListener implements ADSADListener {
   private ADSyncCallbackInterface adSyncCallback = null;
   private Long lastRefreshTime = 0L;
   protected boolean isCompleted = true;

   @Override
   public void addRow(Properties prop) {
      if (this.lastRefreshTime != 0L) {
         ArrayList whenChanged = (ArrayList)prop.get("whenChanged");
         Long modifiedTimeInGMT = new Long((String)whenChanged.get(whenChanged.size() - 1));
         Long modifiedTime = TimeUtil.getSystemTime(modifiedTimeInGMT);
         if (modifiedTime > this.lastRefreshTime - 1L) {
            this.adSyncCallback.addRow(prop);
         }
      } else {
         this.adSyncCallback.addRow(prop);
      }
   }

   public void setAdSync(ADSyncCallbackInterface adSyncCallback) {
      this.adSyncCallback = adSyncCallback;
   }

   public void setLastRefreshTime(Long t) {
      this.lastRefreshTime = t;
   }

   @Override
   public boolean isCompleted() {
      return false;
   }

   @Override
   public ArrayList<String> getOUToTriggerFullSync() {
      return new ArrayList<>();
   }
}
