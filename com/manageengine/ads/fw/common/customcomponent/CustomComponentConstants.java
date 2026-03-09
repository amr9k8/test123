package com.manageengine.ads.fw.common.customcomponent;

public class CustomComponentConstants {
   public final class ADSCLIENTMODULES {
      public static final String TABLE = "ADSClientModules";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String MODULE_NAME = "MODULE_NAME";
   }

   public final class ADSCOMPONENTPARAMS {
      public static final String TABLE = "ADSComponentParams";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String COMPONENT_MAPPING_ID = "COMPONENT_MAPPING_ID";
      public static final String PARAM_KEY = "PARAM_KEY";
      public static final String PARAM_VALUE = "PARAM_VALUE";
   }

   public final class ADSCUSTOMCOMPONENTSMAPPING {
      public static final String TABLE = "ADSCustomComponentsMapping";
      public static final String MAP_ID = "MAP_ID";
      public static final String RENDER_TO_ID = "RENDER_TO_ID";
      public static final String COMPONENT_NAME = "COMPONENT_NAME";
      public static final String HANDLER = "HANDLER";
   }

   public final class ADSCUSTOMCOMPONENTSRENDERTO {
      public static final String TABLE = "ADSCustomComponentsRenderTo";
      public static final String ID = "ID";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String RENDER_TO = "RENDER_TO";
   }
}
