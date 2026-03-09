package com.adventnet.iam.security;

import com.zoho.waf.api.http.HttpAPIFileUpload;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.UploadedFileDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import java.io.IOException;
import java.util.List;

class WAFNGHttpAPIFileUpload extends HttpAPIFileUpload {
   private UploadedFileItem uploadedFileItem;

   public WAFNGHttpAPIFileUpload(UploadedFileItem uploadedFileItem) {
      this.uploadedFileItem = uploadedFileItem;
   }

   public String getFieldName() {
      return this.uploadedFileItem.getFieldName();
   }

   public UploadedFileDefinition getValidatedUploadedFile() {
      return new UploadedFileDefinition() {
         public String getFileName() {
            return WAFNGHttpAPIFileUpload.this.uploadedFileItem.getFileName();
         }

         public String getFileExtension() {
            return WAFNGHttpAPIFileUpload.this.uploadedFileItem.getExtension();
         }

         public String getHash() {
            return WAFNGHttpAPIFileUpload.this.uploadedFileItem.getFileHash();
         }

         public String getDetectedContentType() {
            return WAFNGHttpAPIFileUpload.this.uploadedFileItem.getDetectedContentType();
         }

         public String getUploadContentType() {
            return WAFNGHttpAPIFileUpload.this.uploadedFileItem.getRequestContentType();
         }

         public Object getContent() throws IOException {
            return null;
         }

         public boolean isMalicious() {
            return false;
         }

         public Object getValue() {
            return null;
         }

         public void setParsedComponentValue(Component component, ParsedObject componentValue) {
         }

         public ParsedObject getParsedComponentValue(Component component) {
            return null;
         }
      };
   }

   public FileScanResult getFileScanResult() {
      List<FileScanResult> fileScanResults = this.uploadedFileItem.getFileScanResults();
      return fileScanResults != null ? fileScanResults.get(0) : null;
   }
}
