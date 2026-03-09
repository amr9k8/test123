package com.manageengine.ads.fw.common.export.adapter;

import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public interface ExportAdapter {
   long addToHistory(long var1, JSONObject var3) throws Exception;

   void updateExportHistory(long var1, JSONObject var3) throws Exception;

   boolean scheduleExport(long var1, long var3, boolean var5) throws Exception;

   void remove(Long var1, Long var2) throws Exception;

   boolean removeAll(Long var1) throws Exception;

   JSONArray getHistory(Long var1, Long var2) throws Exception;

   JSONObject getHistory(Long var1, Long var2, String var3, Long var4) throws Exception;

   JSONObject getHistory(Long var1) throws Exception;

   void updateExportStatus(Long var1, String var2) throws Exception;

   void updateExportStatus(Long var1, String var2, String var3, long var4) throws Exception;

   JSONObject getExportParams(Long var1) throws Exception;

   void setExportParams(Long var1, JSONObject var2) throws Exception;

   void setExportName(Long var1, String var2) throws Exception;

   void updateTotalEntries(long var1, long var3) throws Exception;

   long getTotalEntries(long var1) throws Exception;

   long getCompletedCount(long var1) throws Exception;

   boolean updateExportedEntries(long var1, long var3) throws Exception;

   @Deprecated
   String getFileName(Long var1, boolean var2) throws Exception;

   String getExportStatus(long var1) throws Exception;

   JSONObject getExportSetting(long var1, long var3) throws Exception;

   void addUpdateExportSetting(JSONObject var1, long var2) throws Exception;

   String getDefaultDescription(Long var1) throws Exception;

   Boolean getDefaultLogoInHeadersSetting(Long var1) throws Exception;

   String formReadableFileName(String var1) throws Exception;

   JSONObject getFileInfo(Long var1, boolean var2) throws Exception;

   boolean isExportDownloadAllowed(JSONObject var1) throws Exception;

   boolean shouldStopExport(long var1) throws Exception;

   ZipOutputStream getZipChildExportHandler(Long var1, Long var2, JSONArray var3, String var4, String var5) throws Exception;
}
