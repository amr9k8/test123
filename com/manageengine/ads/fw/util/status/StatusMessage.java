package com.manageengine.ads.fw.util.status;

import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface StatusMessage {
   JSONObject getStatusMsg(HttpServletRequest var1, JSONObject var2);
}
