package com.manageengine.idmf.fw.error;

import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import org.json.JSONObject;

public class IDMException extends RuntimeException {
   private final IDMErrorCode errorCode;

   public IDMException(IDMErrorCode errorCode) {
      this.errorCode = errorCode;
   }

   public IDMException(IDMErrorCode errorCode, Throwable e) {
      super(e);
      this.errorCode = errorCode;
   }

   public IDMErrorCode getErrorCode() {
      return this.errorCode;
   }

   public JSONObject getBaseErrorObject() throws Exception {
      return JSONAPIUtil.getBaseErrorObject(this.errorCode.getI18nMsg());
   }

   public JSONObject getErrorObject(String attributeName) throws Exception {
      return JSONAPIUtil.getErrorObject(attributeName, this.errorCode.getI18nMsg());
   }

   @Override
   public String getMessage() {
      return this.errorCode.getMessage();
   }
}
