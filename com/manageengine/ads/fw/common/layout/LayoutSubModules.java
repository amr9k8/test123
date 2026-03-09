package com.manageengine.ads.fw.common.layout;

public enum LayoutSubModules {
   LHS_MODULES,
   RHS_MODULES,
   COMMON_MODULES;

   public int getPlaceHolder() {
      switch (this) {
         case LHS_MODULES:
            return 1;
         case RHS_MODULES:
            return 2;
         case COMMON_MODULES:
            return 3;
         default:
            throw new IllegalArgumentException("Invalid module");
      }
   }

   public static LayoutSubModules getModule(String moduleName) {
      for (LayoutSubModules module : LayoutSubModules.class.getEnumConstants()) {
         if (module.name().equals(moduleName)) {
            return module;
         }
      }

      throw new IllegalArgumentException("Invalid module name");
   }
}
