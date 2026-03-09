package com.zoho.waf.api.http;

import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.core.type.def.UploadedFileDefinition;

public class HttpAPIFileUpload {
   private String fieldName;
   private UploadedFileDefinition uploadedFile;
   private WAFAppHttpAPIFile httpAPIFileRule;
   private FileScanResult fileScanResult;

   public HttpAPIFileUpload(String fieldName, UploadedFileDefinition uploadedFile) {
      this.fieldName = fieldName;
      this.uploadedFile = uploadedFile;
   }

   protected HttpAPIFileUpload() {
   }

   public String getFieldName() {
      return this.fieldName;
   }

   public UploadedFileDefinition getValidatedUploadedFile() {
      return this.uploadedFile;
   }

   void setHttpAPIFileRule(WAFAppHttpAPIFile httpAPIFileRule) {
      this.httpAPIFileRule = httpAPIFileRule;
   }

   public WAFAppHttpAPIFile getHttpAPIFileRule() {
      return this.httpAPIFileRule;
   }

   void setFileScanResult(FileScanResult fileScanResult) {
      this.fileScanResult = fileScanResult;
   }

   public FileScanResult getFileScanResult() {
      return this.fileScanResult;
   }
}
