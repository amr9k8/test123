package com.manageengine.ads.fw.common.exception;

import java.util.logging.Level;

public enum ADSError implements ADSErrorInterface {
   BAD_REQUEST("00"),
   UNAUTHORIZED("01", 401, "ads.common.error.unauthorized_error"),
   UNPROCESSABLE_ENTITY("02", 422, "ads.common.error.unprocessable_content"),
   UNSUPPORTED_MEDIA_TYPE("03", 415, "ads.common.error.unsupported_media_type"),
   RESOURCE_NOT_FOUND("04", 404, "ads.common.error.page_not_found"),
   INVALID_METHOD("05", 405, "ads.common.error.invalid_method"),
   FORBIDDEN("07", 403, "ads.common.error.forbidden"),
   INVALID_PARAM("08", "ads.common.error.invalid_parameter"),
   LENGTH_REQUIRED("09", 411, "ads.common.error.length_required"),
   TOO_MANY_REQUESTS("10", 429, "ads.common.error.too_many_requests");

   private static final String MODULE_CODE = "000001";
   private final int httpStatus;
   private final String code;
   private final String title;
   private final Level logLevel;

   private ADSError(String code) {
      this(code, "ads.common.error.bad_request");
   }

   private ADSError(String code, String title) {
      this(code, 400, title);
   }

   private ADSError(String code, int httpStatus, String title) {
      this(code, httpStatus, title, Level.INFO);
   }

   private ADSError(String code, int httpStatus, String title, Level logLevel) {
      this.httpStatus = httpStatus;
      this.code = "000001" + code;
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
