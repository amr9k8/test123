package com.manageengine.ads.fw.roboupdate.process;

import java.util.Properties;
import org.json.JSONObject;

public interface ProcessorInterface {
   Properties preInstall(String var1, String var2, String var3);

   Properties install(JSONObject var1, RoboUpdateInfoParser var2);

   Properties revert(JSONObject var1, RoboUpdateInfoParser var2, Long var3);

   Properties postInstall(String var1, String var2, String var3, boolean var4);
}
