package com.manageengine.ads.fw.common.layout.webTab;

import org.json.JSONObject;

public interface WebTabAdapter {
   Long addActionsForWebTab(JSONObject var1);

   Integer getTotalWebTabsCount();

   Long getMaxTabLimit();

   boolean isAllowedToAddWebTab();

   boolean isAllowedToEditWebTab(Long var1);
}
