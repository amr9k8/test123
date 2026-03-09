package com.manageengine.ads.fw.common.queryexecutor;

import java.util.TimeZone;

public interface QueryExecutor {
   void setCriteria(String var1);

   void setRange(long var1, long var3);

   void setDate(long var1, long var3);

   void setTimeZone(TimeZone var1);

   QueryResult execute() throws Exception;

   void setTimeSlice(String var1);

   void setAggregation(long var1, String var3);

   void setSortCriteria(String var1, boolean var2);

   void setLogType(String var1);

   void setApiName(String var1);

   void clear();

   void setDayHours(Object var1);

   void setExportId(long var1);

   void setRequestID(String var1);
}
