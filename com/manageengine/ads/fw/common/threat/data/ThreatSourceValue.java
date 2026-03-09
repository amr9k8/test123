package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.Configuration;

public class ThreatSourceValue {
   public Configuration.ThreatFeedType threatFeedType;
   public String threatValue;

   public ThreatSourceValue(Configuration.ThreatFeedType threatFeedType, String threatValue) {
      this.threatFeedType = threatFeedType;
      this.threatValue = threatValue;
   }

   @Override
   public boolean equals(Object obj) {
      return obj instanceof ThreatSourceValue
         && this.threatFeedType.equals(((ThreatSourceValue)obj).threatFeedType)
         && this.threatValue.equals(((ThreatSourceValue)obj).threatValue);
   }

   @Override
   public int hashCode() {
      return (this.threatFeedType + this.threatValue).hashCode();
   }
}
