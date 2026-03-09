package com.zoho.mickey.cp;

import com.zoho.cp.TraceInfo.TraceInfoMetaData;
import java.util.HashMap;
import java.util.Map;

public class DefaultTraceInfoMetaData implements TraceInfoMetaData {
   public Map<Object, Object> getMetaData() {
      Map<Object, Object> metaData = new HashMap<>();
      metaData.put("id", Thread.currentThread().getId());
      StackTraceElement[] stackTraceElements = Thread.currentThread().getStackTrace();
      int invoker = this.getInvoker(stackTraceElements, "RelationalAPI");
      if (invoker == 0) {
         invoker = this.getInvoker(stackTraceElements, "TxDataSource");
      }

      if (invoker != 0 && invoker != stackTraceElements.length) {
         metaData.put("invokedby", stackTraceElements[invoker + 1]);
      } else {
         metaData.put("invokedby", "Unknown");
      }

      return metaData;
   }

   private int getInvoker(StackTraceElement[] stackTraceElements, String className) {
      for (int i = 0; i < stackTraceElements.length; i++) {
         StackTraceElement stackTraceElement = stackTraceElements[i];
         if (stackTraceElement.getClassName().contains(className) && stackTraceElement.getMethodName().contains("getConnection")) {
            return i;
         }
      }

      return 0;
   }
}
