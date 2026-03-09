package com.manageengine.ads.fw.common.util;

import java.util.Objects;

public final class AssertionUtil {
   public static void isNull(Object object, String errorMessage) {
      if (object != null) {
         throw new IllegalArgumentException(errorMessage);
      }
   }

   public static void isNotNull(Object object, String errorMessage) {
      try {
         Objects.requireNonNull(object);
      } catch (Exception var3) {
         if (var3 instanceof NullPointerException) {
            throw new NullPointerException(errorMessage);
         }
      }
   }

   public static void isNotNull(Object object) {
      isNotNull(object, "Assertion failed: " + object.getClass().getName() + " must not be null");
   }
}
