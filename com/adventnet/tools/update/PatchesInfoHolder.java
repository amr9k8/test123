package com.adventnet.tools.update;

import java.util.HashMap;
import java.util.Map;

public class PatchesInfoHolder {
   private static Map<String, Boolean> patchInfoHolder = new HashMap<>();

   public static void addPatchInfo(String patchName, boolean isHotSwapped) {
      if (!patchInfoHolder.containsKey(patchName)) {
         patchInfoHolder.put(patchName, isHotSwapped);
      }
   }

   public static boolean isHotSwappablePatch(String patchName) {
      return patchInfoHolder.containsKey(patchName) ? patchInfoHolder.get(patchName) : false;
   }
}
