package com.manageengine.ads.fw.common.threat.data;

import java.util.List;
import java.util.Map;

interface DataMap {
   Map<Long, ThreatSourceData> getThreatSourceData(String var1, List<Long> var2);

   Map<String, ThreatSourceData> getThreatSourceData(String var1, String[] var2);

   void putIPThreatSourceData(String var1, Map<Long, ThreatSourceData> var2);

   void putIPRangeThreatSourceData(String var1, Map<SubnetRange, ThreatSourceData> var2);

   void putURLThreatSourceData(String var1, Map<String, ThreatSourceData> var2);
}
