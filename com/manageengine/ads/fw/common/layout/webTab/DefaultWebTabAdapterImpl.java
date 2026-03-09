package com.manageengine.ads.fw.common.layout.webTab;

import org.json.JSONObject;

public class DefaultWebTabAdapterImpl implements WebTabAdapter {
   @Override
   public Long addActionsForWebTab(JSONObject layoutParams) {
      return null;
   }

   @Override
   public Integer getTotalWebTabsCount() {
      return 0;
   }

   @Override
   public Long getMaxTabLimit() {
      return 0L;
   }

   @Override
   public boolean isAllowedToAddWebTab() {
      return Boolean.FALSE;
   }

   @Override
   public boolean isAllowedToEditWebTab(Long webTabLayoutId) {
      return Boolean.FALSE;
   }
}
