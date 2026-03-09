package com.manageengine.idmf.fw.iamapps.server.interfaces;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IDMAppModuleInterface {
   void validateFormDetails(JSONObject var1, boolean var2) throws Exception;

   void preAdd(JSONObject var1, boolean var2, boolean var3) throws Exception;

   void postAdd(JSONObject var1, boolean var2, Long var3);

   void clearAppConfigCache(Long var1);

   void disable(JSONObject var1);

   void handleAdvConfiguration(long var1, long var3);

   String getDefaultAttribForModule(long var1, String var3);

   void handleEntityAssignment(long var1, String var3, JSONObject var4, JSONArray var5);

   void handleEntityUnAssignment(long var1, String var3, JSONObject var4, JSONArray var5);

   void getModuleAppConfigProps(Long var1, String var2, JSONObject var3, Boolean var4, Boolean var5);

   void getIDPConfigDetails(JSONObject var1, JSONObject var2);

   boolean isAppAllowedForUserAccess(Long var1);

   void getDefaultConfigParams(List<String> var1);

   void constructIdpLoginUrl(Long var1, JSONObject var2, String var3);

   String[] getModuleConfigParams();

   Long[] getModuleSupportedBit();

   void removeModuleConfigParams(JSONObject var1);
}
