package com.manageengine.idmf.fw.directory.sync;

import org.json.JSONObject;

public interface IDMDirectorySyncInterface {
   Long getDirectoryID();

   void executeSync() throws Exception;

   void onInit() throws Exception;

   void onSync();

   void onComplete();

   void addObject(JSONObject var1);
}
