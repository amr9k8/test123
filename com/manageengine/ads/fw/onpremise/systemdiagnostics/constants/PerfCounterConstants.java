package com.manageengine.ads.fw.onpremise.systemdiagnostics.constants;

public class PerfCounterConstants {
   public static final String TOOLTIP = "TOOLTIP";
   public static final String SYSTEM_USAGE = "SYSTEM_USAGE";
   public static final String SYSTEM_TOOLTIP = "SYSTEM_TOOLTIP";
   public static final String PROCESSES = "PROCESSES";
   public static final int GAUGE_MIN = 40;
   public static final int GAUGE_MEDIUM = 80;
   public static final String TOTAL_USAGE = "TOTAL_USAGE";
   public static final String TOTAL_CPU_USED = "TotalCPUUsed";
   public static final String TOTAL_RAM_USED = "TotalRAMUsed";
   public static final String TOTAL_RAM_AVAILABLE = "TotalRAMAvailable";
   public static final String CPU_USAGE_STR = "CPU_USAGE";
   public static final String RAM_USAGE_STR = "MEMORY_USAGE";
   public static final String DISK_READ_TP = "READ_THROUGHPUT";
   public static final String DISK_READ_IOPS = "READ_IOPS";
   public static final String DISK_WRITE_TP = "WRITE_THROUGHPUT";
   public static final String DISK_WRITE_IOPS = "WRITE_IOPS";

   public static final class FWPCATTRIBUTES {
      public static final String TABLE = "FwPerfCounterAttributes";
      public static final String ATTRIBUTE_ID = "ATTRIBUTE_ID";
      public static final String ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
   }

   public static final class FWPCCATEGORIES {
      public static final String TABLE = "FwPerfCounterCategories";
      public static final String CATEGORY_ID = "CATEGORY_ID";
      public static final String CATEGORY_NAME = "CATEGORY_NAME";
      public static final String CATEGORY_FILENAME = "CATEGORY_FILENAME";
      public static final String CATEGORY_LOCATION = "CATEGORY_LOCATION";
      public static final String ADDITIONAL_OPTIONS = "ADDITIONAL_OPTIONS";
      public static final String CATEGORY_DESCRIPTION = "CATEGORY_DESCRIPTION";
      public static final String CATEGORY_IMPLEMENTATION = "CATEGORY_IMPLEMENTATION";
   }

   public static final class FWPCCATEGORYATTRIBUTEMAPPING {
      public static final String TABLE = "FwPerfCounterCategoryAttributeMapping";
      public static final String CATEGORY_ATTRIBUTE_ID = "CATEGORY_ATTRIBUTE_ID";
      public static final String CATEGORY_ID = "CATEGORY_ID";
      public static final String ATTRIBUTE_ID = "ATTRIBUTE_ID";
   }

   public static final class FWPCCONFIGCATEGORYMAPPING {
      public static final String TABLE = "FwPerfCounterConfigCategoryMapping";
      public static final String CONFIG_CATEGORY_ID = "CONFIG_CATEGORY_ID";
      public static final String CONFIG_ID = "CONFIG_ID";
      public static final String CATEGORY_ID = "CATEGORY_ID";
   }

   public static final class FWPCCONFIGPRODUCTMAPPING {
      public static final String TABLE = "FwPerfCounterConfigProductMapping";
      public static final String CONFIG_ID = "CONFIG_ID";
      public static final String PRODUCT_MAP_ID = "PRODUCT_MAP_ID";
   }

   public static final class FWPCTREND {
      public static final String TABLE = "FwPerfCounterTrend";
      public static final String ID = "ID";
      public static final String TIME = "TIME";
      public static final String CONFIG_CATEGORY_ID = "CONFIG_CATEGORY_ID";
      public static final String CATEGORY_ATTRIBUTE_ID = "CATEGORY_ATTRIBUTE_ID";
      public static final String VALUE = "VALUE";
   }
}
