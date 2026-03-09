package com.manageengine.ads.fw.common.api.rest.response;

import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public abstract class APIResponse {
   private int status = 0;
   private HashMap<String, String> headers = new HashMap<>();
   private String characterEncoding = "UTF-8";
   private String contentType = "application/json";

   public abstract String getContent();

   public InputStream getStreamContent() {
      throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION, "This method is not supported");
   }

   public boolean isStreamContent() {
      return false;
   }

   public int getStatus() {
      return this.status;
   }

   public void setStatus(int status) {
      this.status = status;
   }

   public String getCharacterEncoding() {
      return this.characterEncoding;
   }

   public void setCharacterEncoding(String characterEncoding) {
      this.characterEncoding = characterEncoding;
   }

   public Map<String, String> getHeaders() {
      return (Map<String, String>)(this.headers == null ? this.headers : Collections.unmodifiableMap(this.headers));
   }

   public String getContentType() {
      return this.contentType;
   }

   public void setContentType(String contentType) {
      this.contentType = contentType;
   }

   public void setHeader(String key, String value) {
      this.headers.put(key, value);
   }
}
