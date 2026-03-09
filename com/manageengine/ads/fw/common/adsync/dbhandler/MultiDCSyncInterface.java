package com.manageengine.ads.fw.common.adsync.dbhandler;

import java.util.ArrayList;

public interface MultiDCSyncInterface {
   void runMultiDCSync(String var1, String var2, ArrayList<String> var3, Long var4, Integer var5) throws Exception;

   void runMultiDCSync(String var1, String var2, ArrayList<String> var3, Long var4, Integer var5, String var6) throws Exception;
}
