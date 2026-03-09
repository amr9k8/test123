package com.adventnet.persistence.xml;

public class DynamicValueHandlingException extends Exception {
   public DynamicValueHandlingException(String msg) {
      super(msg);
   }

   public DynamicValueHandlingException(String msg, Throwable th) {
      super(msg, th);
   }
}
