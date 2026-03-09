package com.manageengine.ads.fw.common.product;

import java.util.Locale;

public interface ProductAdapter {
   Locale getDefaultLocale(boolean var1) throws Exception;

   boolean isDemo();

   String getTranslatedText(String var1, String var2, Locale var3) throws Exception;

   boolean useDomainIdForMappingADSyncTables();

   boolean isDBServerRunning();
}
