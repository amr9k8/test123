package com.manageengine.ads.fw.reports.favourites;

import org.json.JSONArray;

public interface MyFavReports {
   void postAddReport(Long var1) throws Exception;

   JSONArray getReportDetails(int var1) throws Exception;
}
