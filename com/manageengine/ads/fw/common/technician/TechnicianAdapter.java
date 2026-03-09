package com.manageengine.ads.fw.common.technician;

import java.util.LinkedHashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public interface TechnicianAdapter {
   JSONObject getAllUsers(LinkedHashMap<Long, String> var1, boolean... var2) throws Exception;

   JSONArray getContactSuggestion(String var1) throws Exception;

   JSONObject formatSelectedUsers(List<String> var1, JSONArray var2, boolean var3) throws Exception;

   Long getCurrentUserRoleId() throws Exception;

   String getServerRoleName(String var1) throws Exception;

   String getDisplayRoleName(String var1) throws Exception;

   LinkedHashMap<Long, String> getRolesValues(LinkedHashMap<Long, String> var1) throws Exception;
}
