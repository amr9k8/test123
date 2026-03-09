package com.manageengine.ads.fw.common.incident;

import javax.servlet.http.HttpServletRequest;

public interface IncidentManagementListener {
   void onSave(HttpServletRequest var1, String var2, boolean var3);
}
