package com.manageengine.ads.fw.common.util;

import java.lang.reflect.Method;

public class MethodUtil {
   public static Object executeStaticMethod(String className, String methodName) throws Exception {
      return executeStaticMethod(className, methodName, null, null);
   }

   public static Object executeStaticMethod(String className, String methodName, Class[] methodArgTypes, Object[] methodArgs) throws Exception {
      Method method = Class.forName(className).getDeclaredMethod(methodName, methodArgTypes);
      return method.invoke(null, methodArgs);
   }
}
