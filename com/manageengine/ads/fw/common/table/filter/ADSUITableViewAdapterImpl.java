package com.manageengine.ads.fw.common.table.filter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.TableViewAdapter;
import org.json.JSONObject;

public class ADSUITableViewAdapterImpl implements TableViewAdapter {
   @Override
   public boolean isViewAccessGranted(Long userId, Long viewId) throws BaseStatusCode {
      return false;
   }

   @Override
   public boolean isUpdateAccessGranted(Long userId, Long viewId) throws BaseStatusCode {
      return false;
   }

   @Override
   public void processRequestData(JSONObject reqJSONObject) {
   }

   @Override
   public boolean isDeleteAccessGranted(Long userId, Long viewId) throws BaseStatusCode {
      return false;
   }
}
