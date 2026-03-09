package com.manageengine.ads.fw.common.table.request.handler.data;

import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public interface RequestDataAdapter {
   Locale getLocale(HttpServletRequest var1);

   void getDateTimeFormat(Long var1, HttpServletRequest var2, JSONObject var3, String var4);
}
