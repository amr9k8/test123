package com.manageengine.ads.fw.common.api.rest.response;

import com.manageengine.ads.fw.common.api.rest.ADSRestConstants;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import java.io.InputStream;
import java.util.Objects;

public class APIFileResponse extends APIResponse {
   private InputStream responseFileStream;

   public APIFileResponse(InputStream responseFileStream) {
      this(200, responseFileStream, null);
   }

   public APIFileResponse(InputStream responseFileStream, String filename) {
      this(200, responseFileStream, filename);
   }

   public APIFileResponse(Integer statusCode, InputStream responseFileStream, String fileName) {
      super.setStatus(statusCode);
      super.setContentType(ADSRestConstants.ContentType.OCTET_STREAM.getValue());
      super.setCharacterEncoding("UTF-8");
      this.setFileNameHeader(fileName);
      this.responseFileStream = responseFileStream;
   }

   @Override
   public String getContent() {
      throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION, "This method is not supported");
   }

   @Override
   public InputStream getStreamContent() {
      return this.responseFileStream;
   }

   @Override
   public boolean isStreamContent() {
      return true;
   }

   public InputStream getResponseFileStream() {
      return this.responseFileStream;
   }

   public void setResponseFileStream(InputStream responseFileStream) {
      this.responseFileStream = responseFileStream;
   }

   private void setFileNameHeader(String fileName) {
      if (!Objects.isNull(fileName)) {
         super.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
      }
   }
}
