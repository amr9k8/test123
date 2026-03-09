package com.adventnet.persistence.migration;

import java.util.List;

public interface ConfigurationUpdater {
   void applyDBParamsChange(String var1, String var2, String var3, boolean var4, List<String> var5) throws Exception;

   void applyPersistenceConfChanges(String var1, String var2, String var3) throws Exception;

   void revertDBParamsChanges(String var1) throws Exception;

   void revertPersistenceConfChanges(String var1);
}
