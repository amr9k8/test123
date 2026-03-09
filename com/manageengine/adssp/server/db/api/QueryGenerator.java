package com.manageengine.adssp.server.db.api;

import org.json.JSONObject;

public interface QueryGenerator {
   String generateQuery(String var1, JSONObject var2) throws Exception;

   String getNavigationQuery(String var1, int var2, int var3, String var4);

   String getPreviousAttemptQuery(String var1);

   String moveOrRenameQuery(String var1, String var2);
}
