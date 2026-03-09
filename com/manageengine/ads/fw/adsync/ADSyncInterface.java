package com.manageengine.ads.fw.adsync;

import com.manageengine.ads.fw.onpremise.adsync.OnPremADSyncInterface;
import java.util.ArrayList;
import java.util.Hashtable;

@Deprecated
public interface ADSyncInterface extends OnPremADSyncInterface {
   String getTableName();

   void setMultiDCTableName(String var1);

   void setAttributeList(ArrayList var1);

   void setSyncType(String var1);

   String createMultiDCTable(String var1);

   void setOtherProperties(Hashtable var1);

   boolean isSyncSuccess();

   default void setADSyncListener(ADSyncListener adSyncListener) {
   }
}
