package com.adventnet.iam.security;

import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.fileupload.UploadContext;

public class WAFMultipartRequestContext implements UploadContext {
   InputStream in;
   String contentType;
   int contentLength;
   String characterEncoding;

   WAFMultipartRequestContext(InputStream in, String contentType, int contentLength, String characterEncoding) {
      this.in = in;
      this.contentType = contentType;
      this.contentLength = contentLength;
      this.characterEncoding = characterEncoding;
   }

   public String getCharacterEncoding() {
      return this.characterEncoding;
   }

   public String getContentType() {
      return this.contentType;
   }

   public int getContentLength() {
      return this.contentLength;
   }

   public InputStream getInputStream() throws IOException {
      return this.in;
   }

   public long contentLength() {
      return this.contentLength;
   }
}
