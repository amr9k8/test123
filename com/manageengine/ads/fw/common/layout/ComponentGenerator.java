package com.manageengine.ads.fw.common.layout;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import org.json.JSONObject;

public interface ComponentGenerator {
   JSONObject generate(JSONObject var1, ADSResourceBundle... var2) throws Exception;
}
