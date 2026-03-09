package com.manageengine.ads.fw.common.exception;

import java.util.logging.Logger;

public class ADSException extends RuntimeException {
   private static final long serialVersionUID = -1L;
   private static Logger adsLogger = Logger.getLogger("ADSLogger");
   private ADSErrorInterface adsError;
   private String detailMessage;

   public ADSException(ADSErrorInterface adsError) {
      this.adsError = adsError;
   }

   public ADSException(String detailMessage) {
      this(ADSInternalError.INTERNAL_ERROR, detailMessage);
   }

   public ADSException(String detailMessage, Throwable cause) {
      this(ADSInternalError.INTERNAL_ERROR, detailMessage, cause);
   }

   public ADSException(ADSErrorInterface adsError, String detailMessage) {
      super(detailMessage);
      this.adsError = adsError;
      this.detailMessage = detailMessage;
   }

   public ADSException(ADSErrorInterface adsError, Throwable cause) {
      super(cause);
      this.adsError = adsError;
   }

   public ADSException(ADSErrorInterface adsError, String detailMessage, Throwable cause) {
      super(detailMessage, cause);
      this.adsError = adsError;
      this.detailMessage = detailMessage;
   }

   public void logException() {
      this.logException(adsLogger);
   }

   public void logException(Logger logger) {
      logger.log(this.adsError.getLoggingLevel(), this.getMessage(), (Throwable)this);
   }

   public ADSErrorInterface getErrorObj() {
      return this.adsError;
   }

   public String getDetailMessage() {
      return this.detailMessage;
   }
}
