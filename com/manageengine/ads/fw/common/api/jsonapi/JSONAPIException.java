package com.manageengine.ads.fw.common.api.jsonapi;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import org.json.JSONObject;

public class JSONAPIException extends RuntimeException {
   private String errorMsg;
   private String errorCode;
   private String title;
   private JSONObject errorObject;

   public JSONAPIException(String message) {
      this(message, null);
   }

   public JSONAPIException(String message, String title) {
      this(message, String.valueOf(422), null, title);
   }

   public JSONAPIException(String message, String errorCode, String attr, String title) {
      this(message, errorCode, attr, title, null);
   }

   public JSONAPIException(String message, String errorCode, String attr, String title, JSONObject errorProps) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         this.errorMsg = rb.getString(message);
         this.errorCode = errorCode;
         this.title = title;
         this.errorObject = constructErrorObject(errorCode, attr, title, message, errorProps);
      } catch (Exception var7) {
         throw new RuntimeException(var7);
      }
   }

   private static JSONObject constructErrorObject(String status, String attr, String title, String detail, JSONObject meta) throws Exception {
      JSONObject errorObj = JSONAPIUtil.getErrorObject(detail);
      errorObj.put("title", title);
      errorObj.put("status", status);
      errorObj.put("meta", meta);
      return errorObj;
   }

   @Override
   public String getMessage() {
      return this.errorMsg;
   }

   public String getTitle() {
      return this.title;
   }

   public JSONObject getErrorObject() {
      return this.errorObject;
   }

   public JSONAPIError getJSONApiError() {
      return new JSONAPIError.Builder()
         .setCode(this.errorCode)
         .setSource(this.errorObject.optJSONObject("source"))
         .setTitle(this.title)
         .setDetail(this.errorMsg)
         .setMeta(this.errorObject.optJSONObject("meta"))
         .build();
   }

   public void setMeta(JSONObject metaObj) {
      if (this.errorObject != null) {
         this.errorObject.put("meta", metaObj);
      }
   }
}
