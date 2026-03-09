package com.manageengine.ads.fw.common.technicianaudit.adapter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public interface OperationAdapter {
   void handlePreOperation(HttpServletRequest var1, HttpServletResponse var2, JSONObject var3, JSONObject var4);

   void handlePostOperation(HttpServletRequest var1, HttpServletResponse var2, JSONObject var3, JSONObject var4);
}
