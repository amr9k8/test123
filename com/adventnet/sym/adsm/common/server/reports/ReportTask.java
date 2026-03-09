package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;

public interface ReportTask {
   void init(Row var1);

   void executeTask(ArrayList var1, Hashtable var2, Hashtable var3);

   Integer getResultCount();

   Long getGenerationId();

   ArrayList getGuidList();

   void shutDownQueue();

   Boolean exportReport(int var1, Long var2, Long var3, Long var4, ReportTask var5, Hashtable var6, Hashtable var7);

   Boolean exportSSPReports(Hashtable var1);

   String getErrorMessage();

   Properties getUserManagerProps(Integer var1, Long var2, String var3, Hashtable var4);
}
