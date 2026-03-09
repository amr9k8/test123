package com.manageengine.ads.fw.common.table.constants;

public enum SearchType {
   REGULAR,
   KEYBASED;

   public static SearchType get(Integer value) {
      if (value == null) {
         return REGULAR;
      } else {
         switch (value) {
            case 1:
            default:
               return REGULAR;
            case 2:
               return KEYBASED;
         }
      }
   }
}
