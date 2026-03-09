package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import java.util.Map;

public interface ClusterMessageListener {
   Object onMessage(String var1, Map<String, Object> var2);
}
