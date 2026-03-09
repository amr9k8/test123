package com.zoho.mickey.tools;

public interface RuntimePatchUpdater {
   void loadOriginalClasses(String... var1) throws Exception;

   void reloadPatches() throws Exception;

   void loadPatches() throws Exception;
}
