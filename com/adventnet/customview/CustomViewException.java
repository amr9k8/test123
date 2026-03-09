package com.adventnet.customview;

public class CustomViewException extends Exception {
   public CustomViewException(String msg, Throwable rootCause) {
      super(msg, rootCause);
   }

   public CustomViewException(Throwable rootCause) {
      super(rootCause);
   }

   public CustomViewException(String msg) {
      super(msg);
   }
}
