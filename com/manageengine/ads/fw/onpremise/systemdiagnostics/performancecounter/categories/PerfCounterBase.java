package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.categories;

public interface PerfCounterBase {
   String getFileName();

   String getLocation();

   String getAdditionalOptions();

   String getCatDescription();
}
