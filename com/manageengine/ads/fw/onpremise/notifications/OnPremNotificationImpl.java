package com.manageengine.ads.fw.onpremise.notifications;

import com.manageengine.ads.fw.common.notifications.NotificationAdapter;
import org.json.JSONObject;

public class OnPremNotificationImpl implements NotificationAdapter {
   private static JSONObject instanceObjects = new JSONObject();

   @Override
   public Object executeMethod(Class<?> implClass, String mTCall, Object params) throws Exception {
      String className = implClass.getName();
      Object instanceObj;
      if (instanceObjects.has(className)) {
         instanceObj = instanceObjects.get(className);
      } else {
         instanceObj = implClass.newInstance();
         instanceObjects.put(implClass.getName(), instanceObj);
      }

      return implClass.getMethod(mTCall, params.getClass()).invoke(instanceObj, params);
   }
}
