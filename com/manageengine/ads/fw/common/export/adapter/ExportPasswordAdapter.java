package com.manageengine.ads.fw.common.export.adapter;

public interface ExportPasswordAdapter {
   String getPassword(long var1) throws Exception;

   void createOrUpdatePassword(long var1, String var3) throws Exception;

   void deletePassword(long var1) throws Exception;
}
