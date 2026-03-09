package com.manageengine.ads.fw.common.queryexecutor;

import org.json.JSONObject;

public interface QueryResult {
   boolean isSuccess();

   JSONObject getContent();
}
