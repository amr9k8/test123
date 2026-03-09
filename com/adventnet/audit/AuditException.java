package com.adventnet.audit;

public class AuditException extends Exception {
   public AuditException(String msg) {
      super(msg);
   }

   public AuditException(String msg, Exception ex) {
      super(msg, ex);
   }
}
