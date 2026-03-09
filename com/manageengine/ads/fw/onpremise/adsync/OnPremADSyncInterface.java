package com.manageengine.ads.fw.onpremise.adsync;

import com.manageengine.ads.fw.common.adsync.ADSyncCallbackInterface;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;

public interface OnPremADSyncInterface extends ADSyncCallbackInterface {
   boolean isCompleted();

   void initialize(String var1, ArrayList var2, boolean var3);

   String initialize(String var1, boolean var2, String var3, ArrayList var4, String var5);

   void waitForCompletion();

   boolean waitForCompletion(String var1);

   void postNativeUpdation(Hashtable var1);

   void handleDeletedObjects(String var1) throws Exception;

   void updateOtherObjects(Properties var1) throws Exception;

   boolean handleError(Properties var1);
}
