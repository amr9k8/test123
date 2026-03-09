package com.manageengine.ads.fw.util.status;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class DefaultStatusMessage implements StatusMessage {
   @Override
   public JSONObject getStatusMsg(HttpServletRequest request, JSONObject dataSource) {
      return dataSource;
   }
}
