package com.manageengine.ads.fw.common.export.itext.datasource;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;

public interface DataSource {
   void init(int var1, long var2, ExportDataList var4) throws Exception;

   boolean hasNext() throws Exception;

   Object next() throws Exception;

   long getTotalCount();

   void handleTermination() throws Exception;
}
