package com.adventnet.db.persistence.metadata;

import java.io.Serializable;

public class MetaDataException extends Exception implements Serializable {
   private int errorCode = -1;

   public int getErrorCode() {
      return this.errorCode;
   }

   public void setErrorCode(int errorCode) {
      this.errorCode = errorCode;
   }

   public MetaDataException(String message) {
      super(message);
   }

   public MetaDataException(String message, Throwable cause) {
      super(message, cause);
   }
}
