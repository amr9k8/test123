package com.manageengine.ads.fw.common.layout;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import org.json.JSONObject;

public class DefaultComponentGenerator implements ComponentGenerator {
   @Override
   public JSONObject generate(JSONObject dataModel, ADSResourceBundle... rb) {
      return new JSONObject();
   }
}
