package com.manageengine.adssp.server.reports;

import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Hashtable;
import org.json.JSONObject;

public interface ReportTaskInterface {
   void init(Row var1);

   void executeTask(ArrayList var1, Hashtable var2, JSONObject var3);

   void executeTask(ArrayList var1, JSONObject var2, JSONObject var3);

   Integer getResultCount();

   Long getGenerationId();

   ArrayList getGuidList();

   void shutDownQueue();

   Boolean exportReport(int var1, Long var2, Long var3, Long var4, ReportTaskInterface var5, JSONObject var6, Hashtable var7);

   Boolean exportSSPReports(JSONObject var1);

   String getErrorMessage();

   JSONObject getUserManagerProps(Integer var1, Long var2, String var3, JSONObject var4);
}
