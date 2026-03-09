package com.adventnet.iam.security;

import com.zoho.waf.api.ma.FileScanResult;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.fileupload.disk.DiskFileItem;

public class UploadedFileItem {
   private String fileName = null;
   private long fileSize = 0L;
   private File uploadedFile = null;
   private String fieldName = null;
   private String contentTypeFromRequest = null;
   private String contentTypeDetected = null;
   private boolean isValidated = false;
   private DiskFileItem diskFileItem = null;
   private IAMSecurityException exception = null;
   private Map<String, List<String>> headerFields = null;
   private List<FileScanResult> virusScanResult = null;
   private DataFormatValidator validator = null;
   private ZSecConstants.DataType type = null;
   private String fileHash = null;
   private String hashAlgorithm = null;
   private String extension = null;
   private Map<String, Object> infoMap = null;
   private Map<String, String> unValidatedZipEntries = null;

   public UploadedFileItem(
      String fileName, long fileSize, File uploadedFile, String fieldName, String contentTypeFromRequest, String contentTypeDetected, DiskFileItem item
   ) {
      this.fileName = fileName;
      this.fileSize = fileSize;
      this.uploadedFile = uploadedFile;
      this.fieldName = fieldName;
      this.contentTypeFromRequest = contentTypeFromRequest;
      this.contentTypeDetected = contentTypeDetected;
      this.diskFileItem = item;
   }

   UploadedFileItem(String fileName, String fieldName, String contentType, DiskFileItem fileItem) {
      this(fileName, -1L, null, fieldName, contentType, null, fileItem);
   }

   public String getFileName() {
      return this.fileName;
   }

   public void setFileName(String newName) {
      this.fileName = newName;
   }

   public long getFileSize() {
      return this.fileSize;
   }

   public void setFileSize(long fileSize) {
      this.fileSize = fileSize;
   }

   public File getUploadedFile() {
      return this.isValidated ? this.uploadedFile : null;
   }

   protected File getUploadedFileForValidation() {
      return this.uploadedFile;
   }

   protected void setValidated(boolean isValidated) {
      this.isValidated = isValidated;
   }

   public boolean isValidated() {
      return this.isValidated;
   }

   public void setValidatorType(ZSecConstants.DataType type) {
      this.type = type;
   }

   public ZSecConstants.DataType getValidatorType() {
      return this.type;
   }

   public void setValidator(DataFormatValidator validator) {
      this.validator = validator;
   }

   public DataFormatValidator getValidator() {
      return this.validator;
   }

   public String getFieldName() {
      return this.fieldName;
   }

   public String getRequestContentType() {
      return this.contentTypeFromRequest;
   }

   public String getDetectedContentType() {
      return this.contentTypeDetected;
   }

   public IAMSecurityException getException() {
      return this.exception;
   }

   public void addSecurityException(IAMSecurityException exception) {
      if (exception != null) {
         this.exception = exception;
         if (this.uploadedFile != null && this.uploadedFile.exists()) {
            this.uploadedFile.delete();
         }
      }
   }

   void deleteFile() {
      if (this.uploadedFile != null && this.uploadedFile.exists()) {
         this.uploadedFile.delete();
      }
   }

   public boolean hasErrors() {
      return this.exception != null;
   }

   public void setUploadedFile(File uploadedFile) {
      this.uploadedFile = uploadedFile;
   }

   public void setContentTypeDetected(String contentTypeDetected) {
      this.contentTypeDetected = contentTypeDetected;
   }

   public DiskFileItem getDiskFileItem() {
      return this.diskFileItem;
   }

   public void setDiskFileItem(DiskFileItem diskFileItem) {
      this.diskFileItem = diskFileItem;
   }

   public Map<String, List<String>> getHeaderFields() {
      return this.headerFields;
   }

   public void setHeaderFields(Map<String, List<String>> headerFields) {
      this.headerFields = headerFields;
   }

   public String getHeader(String header) {
      if (this.headerFields != null && this.headerFields.containsKey(header)) {
         List<String> values = this.headerFields.get(header);
         return values != null && values.size() != 0 ? values.get(0) : null;
      } else {
         return null;
      }
   }

   public List<String> getHeaders(String header) {
      return this.headerFields != null ? this.headerFields.get(header) : null;
   }

   protected void setVirusScanResult(List<FileScanResult> virusScanResult) {
      this.virusScanResult = virusScanResult;
   }

   public List<FileScanResult> getFileScanResults() {
      return this.virusScanResult;
   }

   public FileScanResult getFileScanResult() {
      return this.virusScanResult.get(0);
   }

   public Map<String, Object> toMap() {
      if (this.infoMap != null) {
         return this.infoMap;
      } else {
         this.infoMap = new HashMap<>();
         this.infoMap.put("field", this.fieldName);
         this.infoMap.put("name", this.fileName);
         this.infoMap.put("size", this.fileSize);
         this.infoMap.put("r_ctype", this.contentTypeFromRequest);
         this.infoMap.put("d_ctype", this.contentTypeDetected);
         if (this.fileHash != null) {
            this.infoMap.put("hash", this.fileHash);
            this.infoMap.put("algorithm", this.hashAlgorithm);
         }

         if (this.extension != null) {
            this.infoMap.put("extension", this.extension);
         }

         return this.infoMap;
      }
   }

   @Override
   public String toString() {
      return this.toMap().toString();
   }

   public void setFileHash(String hash) {
      this.fileHash = hash;
   }

   public void setFileHashAlgorithm(String hashAlgorithm) {
      this.hashAlgorithm = hashAlgorithm;
   }

   public String getFileHash() {
      return this.fileHash;
   }

   public String getExtension() {
      return this.extension;
   }

   public void setExtension(String extension) {
      this.extension = extension;
   }

   protected void setUnValidatedZipEntries(Map<String, String> unValidatedZipEntries) {
      this.unValidatedZipEntries = unValidatedZipEntries;
   }

   public Map<String, String> getUnValidatedZipEntries() {
      return this.unValidatedZipEntries;
   }
}
