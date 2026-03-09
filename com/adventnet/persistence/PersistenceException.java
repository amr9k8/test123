package com.adventnet.persistence;

public class PersistenceException extends Exception {
   public PersistenceException(String str, Throwable cause) {
      super(str, cause);
   }

   public PersistenceException(String str) {
      super(str);
   }
}
