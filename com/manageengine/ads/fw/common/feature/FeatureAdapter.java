package com.manageengine.ads.fw.common.feature;

import java.lang.reflect.Method;
import org.json.JSONObject;

public interface FeatureAdapter {
   boolean isEnabled(String var1) throws Exception;

   boolean isConfigured(String var1) throws Exception;

   void validateFeatureLimit(String var1, Object... var2) throws Exception;

   void validateFeatureLimitAndPersist(String var1, boolean var2, long var3, Method var5, Object var6, Object... var7) throws Exception;

   void validateFeatureLimit(String var1, JSONObject var2, Object... var3) throws Exception;
}
