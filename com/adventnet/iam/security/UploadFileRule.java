package com.adventnet.iam.security;

import com.zoho.security.api.Range;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.event.ZSEC_MALWARE_DETECTION;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.util.RangeUtil;
import com.zoho.security.validator.zip.ZSecZipSanitizer;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import com.zoho.waf.api.ma.AntiMalwareClientProvider;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.api.ma.FileScanResult.Status;
import com.zoho.waf.api.ma.MalwareScanFailureInfo.FailedCause;
import com.zoho.waf.api.ma.client.AntiMalwareClient;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareConfiguration;
import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class UploadFileRule {
   private String fieldName = null;
   private boolean nameRegex;
   private String[] allowedContentTypesName = null;
   private String[] allowedContentTypes;
   private String[] allowedExtensions = null;
   private String[] disAllowedExtensions = null;
   private ZSecConstants.DataType type = null;
   private String template = null;
   private String format = null;
   private long maxSizeInKB = -1L;
   private String xssPattern = null;
   private boolean removeExif = false;
   protected List<String> metadataRemovalPolicyNames = null;
   private Map<String, List<String>> metadataRemovalMap = null;
   private boolean imageDimensionCheck = false;
   private long maxImageAreaInPixels = -1L;
   private int maxSubImages = -1;
   private boolean decrypt = false;
   private boolean checkForVirus = true;
   private boolean continueOnError = false;
   private boolean isImportURL = false;
   private Boolean allowImportURLRedirect = null;
   private long avthreshold = 300L;
   private boolean allowEmptyFile = true;
   private ParameterRule fileNameRule = null;
   private Range limit = null;
   private static final int DEFAULT_RANGE_EXTENSION = 10;
   private boolean mandatory = false;
   private String zipSanitizerName = null;
   private static final Logger logger = Logger.getLogger(SecurityRequestWrapper.class.getName());

   public UploadFileRule(String fieldName, long maxSizeInKB) {
      this(fieldName, null, maxSizeInKB, null, null, null);
   }

   public UploadFileRule(String fieldName, String allowedContentTypeName, long maxSizeInKB) {
      this(fieldName, allowedContentTypeName, maxSizeInKB, null, null, null);
   }

   public UploadFileRule(String fieldName, String allowedContentTypeName, long maxSizeInKB, String[] allowedExtensions, String xssPattern, String fileNameRegex) {
      this(fieldName, allowedContentTypeName, maxSizeInKB, allowedExtensions, xssPattern, fileNameRegex, RangeUtil.createRange("0-1", "int"), false);
   }

   public UploadFileRule(
      String fieldName, String allowedContentTypeName, long maxSizeInKB, String[] allowedExtensions, String xssPattern, String fileNameRegex, boolean mandatory
   ) {
      this(fieldName, allowedContentTypeName, maxSizeInKB, allowedExtensions, xssPattern, fileNameRegex, RangeUtil.createRange("0-1", "int"), mandatory);
   }

   public UploadFileRule(
      String fieldName,
      String allowedContentTypeName,
      long maxSizeInKB,
      String[] allowedExtensions,
      String xssPattern,
      String fileNameRegex,
      Range limit,
      boolean mandatory
   ) {
      this.fieldName = fieldName;
      this.setAllowedContentTypeName(allowedContentTypeName);
      this.maxSizeInKB = maxSizeInKB;
      this.xssPattern = xssPattern;
      this.setAllowedExtensions(allowedExtensions);
      if (SecurityUtil.isValid(fileNameRegex)) {
         this.fileNameRule = new ParameterRule(fieldName, fileNameRegex);
      }

      this.limit = limit;
      this.mandatory = mandatory;
   }

   public UploadFileRule(Element element) {
      Element parent = (Element)element.getParentNode();
      this.fieldName = element.getAttribute("name");
      if (SecurityUtil.isValid(element.getAttribute("name-regex"))) {
         this.setNameRegex(Boolean.parseBoolean(element.getAttribute("name-regex")));
      }

      String maxSize_file = element.getAttribute("max-size");
      String max_import_file_size = element.getAttribute("max-import-file-size");
      String maxSize = SecurityUtil.isValid(maxSize_file) ? maxSize_file : max_import_file_size;
      if (SecurityUtil.isValid(maxSize)) {
         this.maxSizeInKB = Long.parseLong(maxSize);
      }

      this.isImportURL = "true".equalsIgnoreCase(element.getAttribute("import-url"));
      if (!this.isImportURL) {
         this.setType(element.getAttribute("type"));
         this.setTemplate(element.getAttribute("template"));
         this.setFormat(element.getAttribute("format"));
      }

      String allowImportURLRedirect = element.getAttribute("import-url-redirect");
      if (SecurityUtil.isValid(allowImportURLRedirect)) {
         this.allowImportURLRedirect = "true".equalsIgnoreCase(allowImportURLRedirect);
      }

      this.setAllowedContentTypeName(element.getAttribute("content-type-name"));
      this.setAllowedContentTypes(element.getAttribute("allowed-content-types"));
      this.mandatory = Boolean.valueOf(element.getAttribute("mandatory"));
      String limitStr = element.getAttribute("limit");
      this.setLimit(limitStr);
      if (element.getAttribute("allowed-extensions") != null && !"".equals(element.getAttribute("allowed-extensions"))) {
         this.setAllowedExtensions(element.getAttribute("allowed-extensions").split(","));
      }

      if (SecurityUtil.isValid(element.getAttribute("disallowed-extensions"))) {
         this.setDisAllowedExtensions(element.getAttribute("disallowed-extensions").split(","));
      }

      this.xssPattern = element.getAttribute("xss");
      if (element.getAttribute("antivirus") != null && !"".equals(element.getAttribute("antivirus"))) {
         this.checkForVirus = "true".equalsIgnoreCase(element.getAttribute("antivirus"));
      }

      if (element.getAttribute("av-threshold") != null && !"".equals(element.getAttribute("av-threshold"))) {
         this.avthreshold = Long.parseLong(element.getAttribute("av-threshold"));
         if (this.avthreshold <= 0L) {
            throw new RuntimeException("configured av-threshold [" + this.avthreshold + "] value should be positive");
         }
      }

      this.removeExif = "true".equalsIgnoreCase(element.getAttribute("remove-exif"));
      if (SecurityUtil.isValid(element.getAttribute("metadata-removal-policy"))) {
         if (this.removeExif) {
            logger.log(Level.SEVERE, "Should configure either metadata-removal-policy or remove-exif for field '{0}'", new Object[]{this.fieldName});
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.metadataRemovalPolicyNames = SecurityUtil.getStringAsList(element.getAttribute("metadata-removal-policy"), ",");
      }

      this.continueOnError = "true".equalsIgnoreCase(element.getAttribute("continue-onerror"));
      String allowEmpty = element.getAttribute("allow-empty");
      if (SecurityUtil.isValid(allowEmpty)) {
         this.setAllowEmptyFile("true".equalsIgnoreCase(allowEmpty));
      }

      String zipSanitizer = element.getAttribute("zip-sanitizer-name");
      if (SecurityUtil.isValid(zipSanitizer)) {
         this.setZipSanitizerName(zipSanitizer);
      }

      this.initFileNameRule(element);
      String imageDimensionCheck = element.getAttribute("image-dimensions-check");
      if (SecurityUtil.isValid(imageDimensionCheck)) {
         this.enableImageDimensionCheck("true".equalsIgnoreCase(imageDimensionCheck));
      }

      if (element.getAttribute("max-image-area-in-pixels") != null && !"".equals(element.getAttribute("max-image-area-in-pixels"))) {
         this.maxImageAreaInPixels = Long.parseLong(element.getAttribute("max-image-area-in-pixels"));
         if (this.maxImageAreaInPixels <= 0L) {
            throw new RuntimeException("configured max-image-area-in-pixels [" + this.maxImageAreaInPixels + "] value should be positive");
         }
      }

      if (element.getAttribute("max-sub-images") != null && !"".equals(element.getAttribute("max-sub-images"))) {
         this.maxSubImages = Integer.parseInt(element.getAttribute("max-sub-images"));
         if (this.maxSubImages <= 0) {
            throw new RuntimeException("max-sub-images [" + this.maxSubImages + "] value should be positive");
         }
      }

      this.decrypt = "true".equalsIgnoreCase(element.getAttribute("decrypt"));
   }

   public void setZipSanitizerName(String zipSanitizer) {
      this.zipSanitizerName = zipSanitizer;
   }

   public String getZipSanitizerName() {
      return this.zipSanitizerName;
   }

   private void initFileNameRule(Element element) {
      NodeList list = element.getElementsByTagName("filename");
      if (SecurityUtil.isValid(list)) {
         if (list.getLength() == 1) {
            Element paramEle = (Element)list.item(0);
            paramEle.setAttribute("name", this.fieldName);
            this.fileNameRule = new ParameterRule(paramEle);
         } else if (list.getLength() > 1) {
            throw new RuntimeException("FileName rule configuration more than one is not allowed for the file rule '" + this.fieldName + "'");
         }
      }
   }

   public ParameterRule getFileNameRule() {
      return this.fileNameRule;
   }

   public String getFieldName() {
      return this.fieldName;
   }

   public void setMandatory(boolean mandatory) {
      this.mandatory = mandatory;
   }

   public boolean isMandatory() {
      return this.mandatory;
   }

   public void setAsImportURL(boolean isImportURL) {
      this.isImportURL = isImportURL;
   }

   public boolean isImportURL() {
      return this.isImportURL;
   }

   public Boolean isAllowImportURLRedirect() {
      return this.allowImportURLRedirect;
   }

   public String getAllowedContentTypeName() {
      return this.allowedContentTypesName != null ? this.allowedContentTypesName[0] : null;
   }

   public String[] getAllowedContentTypesName() {
      return this.allowedContentTypesName;
   }

   public long getMaxSizeInKB() {
      return this.maxSizeInKB;
   }

   public String getXssPattern() {
      return this.xssPattern;
   }

   public Range getUploadLimit() {
      return this.limit;
   }

   protected void setMetadataRemovalMap(Map<String, List<String>> metadataRemovalMap) {
      this.metadataRemovalMap = metadataRemovalMap;
   }

   public String getXssPattern(SecurityRequestWrapper request, String matchedContentType) {
      return this.xssPattern != null && !"".equals(this.xssPattern)
         ? this.xssPattern
         : SecurityFilterProperties.getInstance(request).getContentTypesXSS(matchedContentType);
   }

   public boolean isEncryptedFile() {
      return this.decrypt;
   }

   public String getFileNameRegex() {
      return this.fileNameRule == null ? null : this.fileNameRule.getAllowedValueRegex();
   }

   public void validate(SecurityRequestWrapper request, UploadedFileItem fileItem) {
      List<FileScanResult> virusScanResultList = new ArrayList<>();

      try {
         fileItem.setValidated(true);
         if (this.fileNameRule == null) {
            String fileNameRegex = this.isImportURL ? "url" : "filename";
            this.fileNameRule = new ParameterRule(fileItem.getFieldName(), fileNameRegex);
         }

         try {
            String fieldName = fileItem.getFieldName();
            String fileName = fileItem.getFileName();
            if (this.fileNameRule.isContentReplacementEnabled()) {
               fileName = this.fileNameRule.matchAndReplace(request, fieldName, fileName);
            }

            fileName = this.fileNameRule.validateParamValue(request, fieldName, fileName, this.fileNameRule);
            fileItem.setFileName(fileName);
         } catch (IAMSecurityException var6) {
            fileItem.setFileName("");
            throw var6;
         }

         if (fileItem.hasErrors()) {
            return;
         }

         this.validateFileItem(request, fileItem, virusScanResultList);
         fileItem.setVirusScanResult(virusScanResultList.isEmpty() ? null : virusScanResultList);
      } catch (IAMSecurityException var7) {
         if ("VIRUS_DETECTED".equals(var7.getErrorCode())) {
            fileItem.setVirusScanResult(virusScanResultList);
         }

         if (!this.continueOnError()) {
            throw var7;
         }

         fileItem.addSecurityException(var7);
      }
   }

   private void validateFileItem(SecurityRequestWrapper request, UploadedFileItem fileItem, List<FileScanResult> virusScanResultList) {
      File f = fileItem.getUploadedFileForValidation();
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      String contentType = fileItem.getDetectedContentType();
      long fileSize = fileItem.getFileSize();
      String fileName = fileItem.getFileName();

      try {
         this.validateFile(filterConfig, request.getRequestURI(), fileItem, f, contentType, fileSize, fileName, virusScanResultList);
         if (this.zipSanitizerName != null && SecurityUtil.isZip(contentType) && f.exists()) {
            fileItem.setFileSize(f.length());
         }
      } catch (IAMSecurityException var11) {
         throw new IAMSecurityException(
            var11.getErrorCode(),
            request.getRequestURI(),
            request.getRemoteAddr(),
            request.getHeader("Referer"),
            contentType,
            fileName,
            fileSize,
            this.fieldName,
            this
         );
      }
   }

   void validateFile(
      SecurityFilterProperties filterConfig,
      String uri,
      UploadedFileItem uploadedFileItem,
      File file,
      String extractedContentType,
      long fileSize,
      String fileName,
      List<FileScanResult> virusScanResultList
   ) {
      if (file.exists()) {
         if (!this.validateExtension(fileName)) {
            logger.log(Level.SEVERE, "File extension do not match with the allowed extenions ");
            throw new IAMSecurityException("INVALID_FILE_EXTENSION");
         } else {
            if (uploadedFileItem != null && !this.isImportURL) {
               String extension = getExtension(fileName);
               if (extension != null) {
                  uploadedFileItem.setExtension(extension);
               }
            }

            if (filterConfig == null) {
               logger.log(Level.SEVERE, "context Path is invalid ");
               throw new IAMSecurityException("INVALID_CONTEXT_PATH");
            } else {
               long fileSizeInMB = fileSize / 1048576L;
               String matchedContentTypeName = this.getMatchedContentTypeName(filterConfig, extractedContentType);
               if ((this.getAllowedContentTypeName() != null || this.isAllowedContentTypeRuleConfigured()) && matchedContentTypeName == null) {
                  logger.log(Level.SEVERE, "file content type \"{0}\" is not allowed ", extractedContentType);
                  throw new IAMSecurityException("UNMATCHED_FILE_CONTENT_TYPE");
               } else {
                  if (this.checkForVirus) {
                     if (this.avthreshold > 0L && fileSizeInMB > this.avthreshold) {
                        logger.log(
                           Level.WARNING,
                           "anti-virus check has been skipped due to the file size exceeded the configured av-threshold value {0} MB and the file [{1}] size is {2} MB",
                           new Object[]{String.valueOf(this.avthreshold), fileName, String.valueOf(fileSizeInMB)}
                        );
                        virusScanResultList.add(
                           FileScanResult.failed(
                              FailedCause.SKIPPED, "anti-virus check has been skipped due to the file size exceeded the configured av-threshold value"
                           )
                        );
                     } else {
                        long startTime = System.currentTimeMillis();
                        this.scanForVirus(filterConfig.getAntiMalwareClientProvider(), file, fileName, extractedContentType, fileSize, uri, virusScanResultList);

                        for (FileScanResult fileScanResult : virusScanResultList) {
                           if (fileScanResult.getScanEngineName().equals("Zoho Malware")) {
                              this.logScanInfo(fileScanResult, filterConfig.getZohoMalwareConfig(), extractedContentType, startTime, fileSize);
                           }
                        }
                     }
                  }

                  if (this.zipSanitizerName != null && SecurityUtil.isZip(extractedContentType)) {
                     ZipSanitizerRule zipSanitizerRule = filterConfig.getZipSanitizerRule(this.zipSanitizerName);
                     ZSecZipSanitizer.extract(
                        zipSanitizerRule,
                        file,
                        null,
                        null,
                        "sanitize".equals(zipSanitizerRule.getAction()) ? ZSecConstants.DESTINATION_TYPE.ZIP : ZSecConstants.DESTINATION_TYPE.NONE,
                        SecurityUtil.is7Zip(extractedContentType),
                        uploadedFileItem.getFileName()
                     );
                     if (zipSanitizerRule.isSkipInvalidEntries()) {
                        Map<String, String> unValidatedZipEntries = SecurityUtil.getUnValidatedZipEntries();
                        if (unValidatedZipEntries.size() > 0) {
                           logger.log(
                              Level.WARNING,
                              "skip-invalid-entries :: enabled, number of corrupted zip entries not validated during extraction :: {0}",
                              unValidatedZipEntries.size()
                           );
                           uploadedFileItem.setUnValidatedZipEntries(unValidatedZipEntries);
                           SecurityUtil.resetUnValidatedZipEntries();
                        }
                     }
                  }

                  if (this.type != null && this.isCSVFile(extractedContentType, fileName)) {
                     if (uploadedFileItem != null) {
                        uploadedFileItem.setValidatorType(ZSecConstants.DataType.Csv);
                     }

                     CsvValidator validator = null;

                     try {
                        validator = TemplateRule.csvValidation(
                           this.fieldName,
                           filterConfig.getSecurityProvider().getUploadedFileContent(SecurityUtil.getCurrentRequest(), fileName, file),
                           this.template,
                           this.format,
                           false
                        );
                     } catch (IAMSecurityException var18) {
                        throw var18;
                     } catch (Exception var19) {
                        logger.log(Level.WARNING, "Unknown exception occurred while csv validation: Error: {0}", var19.getMessage());
                        throw new IAMSecurityException(ZSecConstants.DataType.errorcodeMap.get(this.type.value));
                     }

                     if (uploadedFileItem != null) {
                        uploadedFileItem.setValidator(validator);
                     }
                  }

                  if (!"API_CALL".equals(uri)) {
                     this.sanitizeFileContent((SecurityRequestWrapper)SecurityUtil.getCurrentRequest(), file, fileName, matchedContentTypeName);
                  }

                  if (this.isEnabledImageDimensionCheck()
                     && (
                        matchedContentTypeName != null && matchedContentTypeName.startsWith("image/")
                           || extractedContentType != null && extractedContentType.startsWith("image/")
                     )) {
                     try {
                        long tmpMaxImageAreaInPixels = this.getMaxImageAreaInPixels() > 0L ? this.getMaxImageAreaInPixels() : 36000000L;
                        int tmpMaxSubImages = this.getMaxSubImages() > 0 ? this.getMaxSubImages() : 25;
                        if (!ImageUtil.checkDimensions(file, tmpMaxImageAreaInPixels, tmpMaxSubImages)) {
                           throw new IAMSecurityException("IMAGE_DIMENSIONS_EXCEEDED");
                        }
                     } catch (IOException var17) {
                        logger.log(
                           Level.SEVERE,
                           "Unable to do Image Dimension Check. Reason : {0}. Skipping Check and returning original image file",
                           var17.getMessage()
                        );
                     }
                  }

                  if ((extractedContentType.equalsIgnoreCase("image/jpeg") || extractedContentType.equalsIgnoreCase("image/tiff"))
                     && (this.removeExif || this.metadataRemovalPolicyNames != null)) {
                     MetadataRemover.removeOrUpdateMetadata(file, extractedContentType, this.metadataRemovalMap);
                  }
               }
            }
         }
      }
   }

   private boolean isCSVFile(String contentType, String fileName) {
      int lastDotIndex = -1;
      return "text/csv".equals(contentType)
         ? true
         : fileName != null
            && "text/plain".equals(contentType)
            && (lastDotIndex = fileName.lastIndexOf(".")) != -1
            && "csv".equalsIgnoreCase(fileName.substring(lastDotIndex + 1, fileName.length()));
   }

   void scanForVirus(
      AntiMalwareClientProvider config, File file, String fileName, String contentType, long fileSize, String uri, List<FileScanResult> virusScanResultList
   ) {
      if (config != null && virusScanResultList != null) {
         String exceptionMessage = null;
         ExecutionTimer avtimer = ExecutionTimer.startInstance();
         FileScanResult result = null;

         try {
            List<AntiMalwareClient> antiMalwareClients = config.getAntiMalwareClients();
            if (antiMalwareClients == null) {
               logger.log(Level.SEVERE, "Invalid AV Vendor Provider");
               throw new IAMSecurityException("INVALID_AV_CONFIGURATION");
            }

            for (AntiMalwareClient antiMalwareClient : antiMalwareClients) {
               if (antiMalwareClient == null) {
                  logger.log(Level.WARNING, "{0} Exception Message: AV Vendor From Provider is null", "INVALID_AV_CONFIGURATION");
                  throw new IAMSecurityException("INVALID_AV_CONFIGURATION");
               }

               try {
                  result = antiMalwareClient.scan(file);
               } finally {
                  antiMalwareClient.close();
               }

               if (result == null) {
                  throw new IAMSecurityException("Return Null Result From Antivirus Scanner");
               }

               virusScanResultList.add(result);
               if (result.status() == Status.MALWARE_DETECTED) {
                  logger.log(Level.SEVERE, "Virus: \"{0}\" detected for file: \"{1}\"", new Object[]{result.getMalwareDetails().getMalwareName(), fileName});
                  throw new IAMSecurityException("VIRUS_DETECTED");
               }

               if (result.status() == Status.FAILED) {
                  logger.log(Level.WARNING, "Virus detection failed: \"{0}\" for file: \"{1}\"", new Object[]{result.getScanFailureInfo(), fileName});
               }
            }

            logger.log(Level.FINE, "NO virus detected for file: {0}", fileName);
            ZSEC_PERFORMANCE_ANOMALY.pushAvScan(uri, fileName, null, contentType, null, avtimer);
         } catch (IAMSecurityException var19) {
            exceptionMessage = var19.getMessage();
            ZSEC_PERFORMANCE_ANOMALY.pushAvScan(
               uri, fileName, result != null ? result.getMalwareDetails().getMalwareName() : null, contentType, exceptionMessage, avtimer
            );
            ZSEC_MALWARE_DETECTION.pushInfo(
               fileName, result != null ? result.getMalwareDetails().getMalwareName() : null, contentType, exceptionMessage, avtimer
            );
            logger.log(Level.WARNING, "Virus scan failed -> Exception : {0}", exceptionMessage);
            throw new IAMSecurityException(var19.getErrorCode());
         }
      }
   }

   public void logScanInfo(FileScanResult avResult, ZohoMalwareConfiguration config, String fileContentType, long startTime, long fileSize) {
      try {
         String scanType = config.isNonPersistentScan() ? "NonPersistentScan" : "PersistentScan";
         String exceptionMessage = null;
         Throwable thrown = null;
         if (avResult != null && avResult.getScanFailureInfo() != null) {
            exceptionMessage = avResult.getScanFailureInfo().message();
         }

         logger.log(
            Level.INFO,
            "ZohoSecurity ClamAV fileupload stats: ZSEC ContentType: {0} ZSEC FileSize(in bytes): {1} ZSEC StartTime(in millisec): {2} ZSEC Time taken for Scan(in millisec): {3} ZSEC Type of Scan: {4} ZSEC Host: {5} ZSEC Port: {6} ZSEC Exception: {7}",
            new Object[]{fileContentType, fileSize, startTime, avResult.getTotalTime(), scanType, config.getHost(), config.getPort(), exceptionMessage}
         );
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception at ClamAV scan info logging", (Throwable)var11);
      }
   }

   void sanitizeFileContent(SecurityRequestWrapper request, File file, String fileName, String matchedContentTypeName) {
      String content = null;
      String xssPatternName = this.getXssPattern(request, matchedContentTypeName);
      if (xssPatternName != null && !"".equals(xssPatternName)) {
         try {
            content = SecurityFilterProperties.getInstance(request).getSecurityProvider().getUploadedFileContent(request, fileName, file);
         } catch (Exception var10) {
            file.delete();
            logger.log(Level.SEVERE, "Exception while reading the file content {0}", (Throwable)var10);
            return;
         }

         try {
            content = SecurityUtil.applyXSSPattern(request, xssPatternName, this.getFieldName(), content);
            SecurityUtil.writeToFile(file, content);
         } catch (IAMSecurityException var8) {
            logger.log(Level.SEVERE, "XSS detected in the file {0} in the request URI {1}.", new Object[]{this.getFieldName(), request.getRequestURI()});
            throw new IAMSecurityException("XSS_DETECTED");
         } catch (Exception var9) {
            file.delete();
            logger.log(Level.SEVERE, "Exception while reading the file content {0}", (Throwable)var9);
            return;
         }
      }
   }

   void validate(UploadedFileItem fileItem) {
      List<FileScanResult> virusScanResultList = new ArrayList<>(2);

      try {
         fileItem.setValidated(true);
         SecurityRequestWrapper request = (SecurityRequestWrapper)SecurityUtil.getCurrentRequest();
         this.validateFileItem(request, fileItem, virusScanResultList);
         fileItem.setVirusScanResult(virusScanResultList.isEmpty() ? null : virusScanResultList);
      } catch (IAMSecurityException var4) {
         if (!this.continueOnError()) {
            throw var4;
         }

         fileItem.addSecurityException(var4);
         if (var4.getErrorCode().equals("VIRUS_DETECTED")) {
            fileItem.setVirusScanResult(virusScanResultList);
         }
      }
   }

   public String getMatchedContentTypeName(SecurityFilterProperties filterConfig, String contentType) {
      if (!SecurityUtil.isValid(contentType)) {
         return null;
      } else {
         if (this.allowedContentTypesName != null) {
            for (String contentTypeName : this.allowedContentTypesName) {
               Pattern allowedContentTypeRegex = filterConfig.getContentTypes(contentTypeName);
               if (allowedContentTypeRegex == null) {
                  throw new IAMSecurityException("Content type rule for \"" + contentTypeName + "\" is not configured");
               }

               if (allowedContentTypeRegex.matcher(contentType).matches()) {
                  return contentTypeName;
               }
            }
         }

         if (this.isAllowedContentTypeRuleConfigured()) {
            for (String contentTypeName : this.allowedContentTypes) {
               ContentTypeRule contentTypeRule = filterConfig.getContentTypeRule(contentTypeName);
               if (contentTypeRule.contains(contentType)) {
                  return contentTypeName;
               }
            }
         }

         return null;
      }
   }

   public boolean validateExtension(String fileName) {
      if (this.allowedExtensions == null && this.disAllowedExtensions == null) {
         return true;
      } else {
         fileName = StringUtil.toLowerCase(fileName);
         if (this.allowedExtensions != null) {
            for (String allowedExtension : this.allowedExtensions) {
               if (fileName.endsWith(allowedExtension)) {
                  return true;
               }
            }
         } else if (this.disAllowedExtensions != null) {
            for (String disAllowedExtension : this.disAllowedExtensions) {
               if (fileName.endsWith(disAllowedExtension)) {
                  return false;
               }
            }
         }

         return this.allowedExtensions == null;
      }
   }

   String validateConfiguration(SecurityFilterProperties sfp) {
      if (this.fileNameRule != null
         && this.getFileNameXSSPattern() == null
         && (this.getFileNameRegex() == null || this.getFileNameRegex().length() == 0)
         && this.fileNameRule.getDataType() == null) {
         return "Missing input validation. At least any one of \"type\", \"regex\" or \"xss\" should be configured for the filename rule :\n"
            + this.toString()
            + "\n";
      } else if (this.getAllowedContentTypeName() == null) {
         return null;
      } else {
         String errorString = "";

         for (String contentType : this.allowedContentTypesName) {
            Pattern allowedContentTypes = sfp.getContentTypes(contentType);
            if (allowedContentTypes == null) {
               errorString = errorString + "Content type rule is not configured for the UploadFileRule :\n" + this.toString() + "\n";
            }
         }

         return !"".equals(errorString) ? errorString : null;
      }
   }

   @Override
   public String toString() {
      return "UploadFileRule ::  fieldName : \""
         + this.fieldName
         + "\" allowedContentTypeName : \""
         + ActionRule.PRINT(this.allowedContentTypesName)
         + "\" allowedFileTypes: \""
         + ActionRule.PRINT(this.allowedContentTypes)
         + "\" allowedExtensions  : \""
         + ActionRule.PRINT(this.allowedExtensions)
         + "\" maxSizeInKB : \""
         + this.maxSizeInKB
         + "\" xssPattern : \""
         + this.xssPattern
         + "\" antiVirusCheck : \""
         + this.checkForVirus
         + "\" fileNameRule :: \""
         + this.fileNameRule
         + "\"";
   }

   public void setFieldName(String fieldName) {
      this.fieldName = fieldName;
   }

   public void setNameRegex(boolean nameRegex) {
      this.nameRegex = nameRegex;
   }

   public boolean isNameRegex() {
      return this.nameRegex;
   }

   public void setContinueOnError(boolean continueOnError) {
      this.continueOnError = continueOnError;
   }

   public boolean continueOnError() {
      return this.continueOnError;
   }

   public void setType(String type) {
      if (SecurityUtil.isValid(type)) {
         if (!ZSecConstants.DataType.Csv.value.equalsIgnoreCase(type)) {
            logger.log(Level.WARNING, "Invalid file rule ''type'' configuration: {0}", new Object[]{type});
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.type = ZSecConstants.DataType.Csv;
      }
   }

   public ZSecConstants.DataType getType() {
      return this.type;
   }

   public void setFormat(String format) {
      this.format = format;
   }

   public String getFormat() {
      return this.format;
   }

   public void setTemplate(String template) {
      this.template = template;
   }

   public String getTemplate() {
      return this.template;
   }

   public void setAllowedContentTypeName(String allowedContentTypes) {
      if (allowedContentTypes != null && !"".equals(allowedContentTypes)) {
         this.allowedContentTypesName = allowedContentTypes.split(",");
      }
   }

   public void setAllowedContentTypes(String contentTypeRulesName) {
      if (SecurityUtil.isValid(contentTypeRulesName)) {
         this.allowedContentTypes = contentTypeRulesName.split(",");
      }
   }

   public String[] getAllowedContentTypes() {
      return this.allowedContentTypes;
   }

   public boolean isAllowedContentTypeRuleConfigured() {
      return this.allowedContentTypes != null;
   }

   public void setAllowedExtensions(String[] extensions) {
      if (extensions != null && extensions.length >= 1) {
         this.allowedExtensions = this.formatExtensions(extensions);
      }
   }

   public void setDisAllowedExtensions(String[] extensions) {
      if (extensions != null && extensions.length >= 1) {
         this.disAllowedExtensions = this.formatExtensions(extensions);
      }
   }

   private String[] formatExtensions(String[] extensions) {
      String[] formatedExtensions = new String[extensions.length];

      for (int i = 0; i < extensions.length; i++) {
         String extension = extensions[i];
         if (!extension.startsWith(".")) {
            extension = "." + extension;
         }

         extension = StringUtil.toLowerCase(extension);
         formatedExtensions[i] = extension;
      }

      return formatedExtensions;
   }

   public void setXssPattern(String xssPattern) {
      this.xssPattern = xssPattern;
   }

   public void checkForVirus(boolean checkForVirus) {
      this.checkForVirus = checkForVirus;
   }

   public void setFileNameRegex(String fileNameRegex) {
      if (this.fileNameRule == null) {
         this.fileNameRule = new ParameterRule();
      }

      this.fileNameRule.setAllowedValueRegex(fileNameRegex);
   }

   public void setFileNameXSSPattern(String fileNameXSSPattern) {
      if (this.fileNameRule == null) {
         this.fileNameRule = new ParameterRule();
      }

      this.fileNameRule.setXSSValidation(fileNameXSSPattern);
   }

   public String getFileNameXSSPattern() {
      return this.fileNameRule == null ? null : this.fileNameRule.getXSSValidation();
   }

   public String[] getAllowedExtensions() {
      return this.allowedExtensions;
   }

   public String[] getDisAllowedExtensions() {
      return this.disAllowedExtensions;
   }

   public void setFileNameRule(ParameterRule fileNameRule) {
      this.fileNameRule = fileNameRule;
   }

   public boolean isAllowedEmptyFile() {
      return this.allowEmptyFile;
   }

   public void setAllowEmptyFile(boolean allowEmptyFile) {
      this.allowEmptyFile = allowEmptyFile;
   }

   public void setRemoveExif(boolean removeExif) {
      if (removeExif && this.metadataRemovalPolicyNames != null) {
         logger.log(Level.SEVERE, "Should configure either metadata-removal-policy or remove-exif for field '{0}'", new Object[]{this.fieldName});
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      } else {
         this.removeExif = removeExif;
      }
   }

   public boolean removeExif() {
      return this.removeExif;
   }

   public String getLimit() {
      return this.limit != null ? this.limit.getRangeNotation() : null;
   }

   public void setLimit(String limitStr) {
      this.limit = RangeUtil.createFixedRangeForInteger("limit", limitStr, 10, this.mandatory);
   }

   public boolean isVirusCheckEnabled() {
      return this.checkForVirus;
   }

   public long getAVThreshold() {
      return this.avthreshold;
   }

   public void setAVThreshold(long avThreshold) {
      this.avthreshold = avThreshold;
   }

   static String getExtension(String fileName) {
      if (fileName != null && fileName.length() > 0) {
         int lastindex = fileName.lastIndexOf(".");
         if (lastindex != -1 && lastindex != 0) {
            return fileName.substring(lastindex + 1);
         }
      }

      return null;
   }

   public void enableImageDimensionCheck(boolean imageDimensionCheck) {
      this.imageDimensionCheck = imageDimensionCheck;
   }

   public boolean isEnabledImageDimensionCheck() {
      return this.imageDimensionCheck;
   }

   public long getMaxImageAreaInPixels() {
      return this.maxImageAreaInPixels;
   }

   public void setMaxImageAreaInPixels(long maxImageAreaInPixels) {
      this.maxImageAreaInPixels = maxImageAreaInPixels;
   }

   public int getMaxSubImages() {
      return this.maxSubImages;
   }

   public void setMaxSubImages(int maxsubImages) {
      this.maxSubImages = this.maxSubImages;
   }
}
