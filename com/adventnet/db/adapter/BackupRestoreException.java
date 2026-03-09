package com.adventnet.db.adapter;

public class BackupRestoreException extends Exception {
   private static final long serialVersionUID = 1L;
   private String errorCode = null;

   public BackupRestoreException(String message) {
      super(message);
   }

   public BackupRestoreException(BackupErrors error) {
      this(error.getMessage(), error.getCode());
   }

   public BackupRestoreException(BackupErrors error, Throwable t) {
      super(error.getMessage(), t);
      this.errorCode = error.getCode();
   }

   public BackupRestoreException(RestoreErrors error) {
      this(error.getMessage(), error.getCode());
   }

   public BackupRestoreException(RestoreErrors error, Throwable t) {
      super(error.getMessage(), t);
      this.errorCode = error.getCode();
   }

   public BackupRestoreException(String message, String errorCode) {
      super(message);
      this.errorCode = errorCode;
   }

   public BackupRestoreException(String message, Throwable t) {
      super(message, t);
   }

   public BackupRestoreException(String message, Throwable t, String errorCode) {
      super(message, t);
      this.errorCode = errorCode;
   }

   public String getErrorCode() {
      return this.errorCode;
   }

   @Override
   public String toString() {
      String s = this.getClass().getName();
      String message = this.getLocalizedMessage();
      if (this.errorCode != null) {
         return message != null ? s + ": " + this.errorCode + ": " + message : s;
      } else {
         return message != null ? s + ": " + message : s;
      }
   }
}
