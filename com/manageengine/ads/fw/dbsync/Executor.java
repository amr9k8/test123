package com.manageengine.ads.fw.dbsync;

import org.json.JSONObject;

public interface Executor {
   boolean canExecute(JSONObject var1);

   String execute(JSONObject var1);
}
