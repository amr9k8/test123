package com.manageengine.ads.fw.common.exception;

import java.util.logging.Level;

public enum ADSInternalError implements ADSErrorInterface {
   INTERNAL_ERROR("00"),
   CLASS_NOT_FOUND("01"),
   DATA_ACCESS_EXCEPTION("02"),
   UNSUPPORTED_DATA_TYPE_CONVERSION("03"),
   INTERUPTED_EXCEPTION("04"),
   RESOURCE_BUNDLE_ERROR("05"),
   INVALID_CLASS_PARAMS("06"),
   I_O_EXCEPTION("07"),
   UNSUPPORTED_OPERATION("08");

   private static final String MODULE_CODE = "000000";
   private final int httpStatus;
   private final String code;
   private final String title;
   private final Level logLevel;

   private ADSInternalError(String code) {
      this(code, 500, "ads.common.error.internal_error", Level.SEVERE);
   }

   private ADSInternalError(String code, int httpStatus, String title) {
      this(code, httpStatus, title, Level.SEVERE);
   }

   private ADSInternalError(String code, int httpStatus, String title, Level logLevel) {
      this.httpStatus = httpStatus;
      this.code = "000000" + code;
      this.title = title;
      this.logLevel = logLevel;
   }

   @Override
   public int getStatus() {
      return this.httpStatus;
   }

   @Override
   public String getCode() {
      return this.code;
   }

   @Override
   public String getTitle() {
      return this.title;
   }

   @Override
   public Level getLoggingLevel() {
      return this.logLevel;
   }
}
