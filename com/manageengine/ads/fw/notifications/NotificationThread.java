package com.manageengine.ads.fw.notifications;

import com.manageengine.ads.fw.common.notifications.NotificationConstants;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;

public class NotificationThread implements Callable<Object>, NotificationConstants {
   private Method method;
   private Class<?> implClass;
   private Object instanceObj;
   private Object returnObj;
   private Object params;
   private String mTCall;

   public NotificationThread(Object instanceObj, String mTCall, Object params) {
      this.instanceObj = instanceObj;
      this.implClass = instanceObj.getClass();
      this.mTCall = mTCall;
      this.params = params;
   }

   @Override
   public Object call() throws Exception {
      this.method = this.implClass.getMethod(this.mTCall, this.params.getClass());
      this.returnObj = this.method.invoke(this.instanceObj, this.params);
      return this.returnObj;
   }
}
