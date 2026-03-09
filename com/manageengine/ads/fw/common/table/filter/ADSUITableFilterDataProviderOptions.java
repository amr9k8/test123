package com.manageengine.ads.fw.common.table.filter;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSUITableFilterDataProviderOptions {
   public JSONArray getFilterData(Class dynamicClass, String filterMethod, JSONObject requestObject) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException {
      Method method = dynamicClass.getDeclaredMethod(filterMethod, JSONObject.class);
      return (JSONArray)method.invoke(dynamicClass, requestObject);
   }
}
