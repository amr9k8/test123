package com.manageengine.ads.fw.common.scheduleexport;

import java.util.Map;
import java.util.Objects;

public class ScheduleExportTransformHandler {
   public String getReadableExportFrequency(Object exportFrequency, Map<String, Object> value, Map<Object, Object> additionalArgs) {
      int freq = (Integer)exportFrequency;
      return Objects.requireNonNull(ScheduleExportConstants.ExportFrequency.getReadableExportFrequency(freq)).frequency;
   }
}
