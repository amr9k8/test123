package com.manageengine.ads.fw.reports;

public interface ParentProductReportsAdapter {
   void repopulateReport(String var1, Long var2) throws Exception;

   boolean isRePopulationNeeded(Long var1);
}
