package com.zoho.waf.core.parser.file;

import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.fileupload.UploadContext;

public class WAFRequestContext implements UploadContext {
   private final HttpRequestDefinition request;

   public WAFRequestContext(HttpRequestDefinition request) {
      this.request = request;
   }

   public String getCharacterEncoding() {
      return this.request.getCharacterEncoding();
   }

   public String getContentType() {
      return this.request.getContentType();
   }

   @Deprecated
   public int getContentLength() {
      return this.request.getContentLength();
   }

   public long contentLength() {
      long size;
      try {
         size = Long.parseLong(this.request.getHeader("Content-length"));
      } catch (NumberFormatException var4) {
         size = this.request.getContentLength();
      }

      return size;
   }

   public InputStream getInputStream() throws IOException {
      return this.request.getInputStream();
   }

   @Override
   public String toString() {
      return String.format("ContentLength=%s, ContentType=%s", this.contentLength(), this.getContentType());
   }
}
