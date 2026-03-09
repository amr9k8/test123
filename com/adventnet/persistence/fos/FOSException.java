package com.adventnet.persistence.fos;

/** @deprecated */
public class FOSException extends Exception {
   private int errorCode;

   public FOSException(int errCode, String message) {
      super(message);
      this.errorCode = errCode;
   }

   public FOSException(FOSErrorCode errCode, String message) {
      super(message);
      this.errorCode = errCode.intValue;
   }

   public String getErrDesc() {
      String code = FOSErrorCode.getErrorMsg(this.errorCode);
      return code == null ? "UNKNOWN ERROR CODE" : code;
   }

   public int getErrCode() {
      return this.errorCode;
   }

   @Override
   public String getMessage() {
      String msg = super.getMessage();
      return "[" + this.getErrCode() + "] [" + this.getErrDesc() + "]. " + (msg == null ? "" : msg);
   }
}
