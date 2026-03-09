package com.manageengine.ads.fw.ha;

import com.adventnet.mfw.VersionHandler;
import com.manageengine.ads.fw.util.CommonUtil;

public class HAVersionHandler implements VersionHandler {
   public String getCurrentVersion() {
      return null;
   }

   public boolean isCompatible(String version) {
      return false;
   }

   public long getCurrentBuildNumber() {
      return Long.parseLong(CommonUtil.getBuildNumber());
   }
}
