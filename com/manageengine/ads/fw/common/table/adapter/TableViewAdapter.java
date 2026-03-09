package com.manageengine.ads.fw.common.table.adapter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import org.json.JSONObject;

public interface TableViewAdapter {
   boolean isViewAccessGranted(Long var1, Long var2) throws BaseStatusCode;

   boolean isUpdateAccessGranted(Long var1, Long var2) throws BaseStatusCode;

   boolean isDeleteAccessGranted(Long var1, Long var2) throws BaseStatusCode;

   void processRequestData(JSONObject var1);
}
