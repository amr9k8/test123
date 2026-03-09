package com.zoho.waf.old.rule;

import java.util.HashMap;
import java.util.Map;

public interface VoidValueType {
   Map<String, VoidValueType> CONFIG_TO_ENUM = toMap(VoidValueType.VOID_VALUE_TYPE.values(), VoidValueType.JSON_VOID_VALUE_TYPE.values());

   static Map<String, VoidValueType> toMap(VoidValueType[]... types) {
      Map<String, VoidValueType> configToMap = new HashMap<>();

      for (VoidValueType[] voidValues : types) {
         for (VoidValueType voidValue : voidValues) {
            configToMap.put(voidValue.getConfigName(), voidValue);
         }
      }

      return configToMap;
   }

   static VoidValueType getVoidValueType(String config) {
      return CONFIG_TO_ENUM.get(config);
   }

   String getConfigName();

   String getSampleValue();

   public static enum JSON_VOID_VALUE_TYPE implements VoidValueType {
      EMPTY_OBJECT("jsonobject.empty", "({ })"),
      EMPTY_ARRAY("jsonarray.empty", "([ ])");

      private final String sampleValue;
      private final String configName;

      private JSON_VOID_VALUE_TYPE(String config, String value) {
         this.sampleValue = config + " " + value;
         this.configName = config;
      }

      @Override
      public String getConfigName() {
         return this.configName;
      }

      @Override
      public String getSampleValue() {
         return this.sampleValue;
      }

      // $VF: synthetic method
      private static VoidValueType.JSON_VOID_VALUE_TYPE[] $values() {
         return new VoidValueType.JSON_VOID_VALUE_TYPE[]{EMPTY_OBJECT, EMPTY_ARRAY};
      }
   }

   public static enum VOID_VALUE_TYPE implements VoidValueType {
      EMPTY_VALUE("value.empty", "(\" \")"),
      NULL_VALUE("value.null", "(\"(null)\")");

      private final String sampleValue;
      private final String configName;

      private VOID_VALUE_TYPE(String config, String sampleValue) {
         this.sampleValue = config + " " + sampleValue;
         this.configName = config;
      }

      @Override
      public String getConfigName() {
         return this.configName;
      }

      @Override
      public String getSampleValue() {
         return this.sampleValue;
      }

      // $VF: synthetic method
      private static VoidValueType.VOID_VALUE_TYPE[] $values() {
         return new VoidValueType.VOID_VALUE_TYPE[]{EMPTY_VALUE, NULL_VALUE};
      }
   }
}
