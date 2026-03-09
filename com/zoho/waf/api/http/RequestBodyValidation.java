package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.api.ma.client.AntiMalwareClient;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareScannerClient;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.parser.file.RequestFileUploadParser;
import com.zoho.waf.core.parser.file.WAFFileItemFormData;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.UploadFileRule;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.def.FileDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.util.CoreFileUtil;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.stream.LimitInputStreamReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class RequestBodyValidation {
   private static final Logger LOGGER = Logger.getLogger(RequestBodyValidation.class.getName());
   private WAFAppHttpAPI httpAPI;
   private Boolean validateBodyLast = null;
   private boolean wafFileUploadParser = false;
   private boolean isInitialised = false;
   private WAFAgentProxy agentProxy;
   private HttpAPIDefinition inputAPIDefinition;
   private HttpAPICustomProtectionValidator customProtectionValidator;
   private Map<String, List<HttpAPIFileUpload>> uploadedFiles;
   private Object body;
   private HttpAPIAccessTracker httpAPIAccessTracker;

   RequestBodyValidation(
      WAFAgentProxy agentProxy,
      WAFAppHttpAPI httpAPI,
      HttpAPICustomProtectionValidator customProtectionValidator,
      HttpAPIDefinition inputAPIDefinition,
      HttpAPIAccessTracker httpAPIAccessTracker
   ) {
      this.agentProxy = agentProxy;
      this.httpAPI = httpAPI;
      this.inputAPIDefinition = inputAPIDefinition;
      this.customProtectionValidator = customProtectionValidator;
      this.wafFileUploadParser = this.agentProxy.isApiHttpUploadFileWAFParserEnabled();
      this.httpAPIAccessTracker = httpAPIAccessTracker;
   }

   void parse() throws APIValidationException, APIParseException {
      if (!this.isInitialised) {
         this.isInitialised = true;
         if (this.inputAPIDefinition.isMultiPartRequest()) {
            try {
               if (!this.wafFileUploadParser) {
                  Map<String, List<UploadedFileItem>> parsedUploadedFiles = this.inputAPIDefinition.getParsedUploadedFiles();
                  if (parsedUploadedFiles != null) {
                     this.uploadedFiles = parsedUploadedFiles.entrySet().stream().collect(Collectors.toMap(Entry::getKey, entry -> {
                        return entry.getValue().stream().map(uploadedFileItemx -> {
                           HttpAPIFileUpload httpAPIFileUpload = new HttpAPIFileUpload(entry.getKey(), uploadedFileItemx);
                           this.httpAPIAccessTracker.trackFileUpload(httpAPIFileUpload);
                           return httpAPIFileUpload;
                        }).collect(Collectors.toList());
                     }));
                  } else {
                     this.uploadedFiles = Collections.emptyMap();
                  }
               } else {
                  this.uploadedFiles = new HashMap<>();
                  File location = CoreFileUtil.getWAFFileUploadTempDirectory();
                  RequestFileUploadParser uploadParser = new RequestFileUploadParser(location, this.inputAPIDefinition);
                  uploadParser.parse();

                  while (uploadParser.hasNext()) {
                     WAFFileItemFormData item = uploadParser.next();
                     String fieldName = item.getFieldName();
                     if (item.getFileName() != null) {
                        WAFAppHttpAPIFile fileConfig = this.httpAPI.getFile(fieldName);
                        if (fileConfig != null) {
                           UploadFileRule uploadFileRule = fileConfig.getValueRule();
                           int size = uploadFileRule.getMaxLength();
                           this.addAndGetUploadedFileItem(fieldName, item, location, size);
                        } else {
                           LOGGER.log(Level.SEVERE, "Http API File protection is not found for the field name : {0}", fieldName);
                           if (!this.agentProxy.isApiDiscoveryEnabled()) {
                              throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_FILE);
                           }

                           UploadedFileItem uploadedFileItem = this.addAndGetUploadedFileItem(fieldName, item, location, -1L);
                           WAFAppHttpAPIFile learnedFile = new WAFAppHttpAPIFile(fieldName, uploadedFileItem);
                           this.httpAPI.addFile(learnedFile);
                        }
                     } else {
                        this.inputAPIDefinition.addParsedBodyParam(fieldName, StreamUtil.convertInputStreamAsStringWithTrim(item.getInputStream()));
                     }
                  }
               }
            } catch (APIValidationException var9) {
               throw var9;
            } catch (GeneralException | IOException var10) {
               LOGGER.log(Level.SEVERE, "Multipart parsing error", (Throwable)var10);
               throw new APIParseException(ParseErrorCode.FILE_PARSING_FAILED, var10);
            }
         } else {
            try {
               this.body = this.inputAPIDefinition.getRequestBody();
            } catch (IOException var8) {
               LOGGER.log(Level.SEVERE, "Body parsing error", (Throwable)var8);
               throw new APIParseException(ParseErrorCode.REQUEST_BODY_PARSING_FAILED, var8);
            }
         }
      }
   }

   private void addHttpAPIFileUpload(HttpAPIFileUpload httpAPIFileUpload) {
      String fieldName = httpAPIFileUpload.getFieldName();
      List<HttpAPIFileUpload> list = this.uploadedFiles.get(fieldName);
      if (list == null) {
         list = new ArrayList<>();
         this.uploadedFiles.put(fieldName, list);
      }

      list.add(httpAPIFileUpload);
      this.httpAPIAccessTracker.trackFileUpload(httpAPIFileUpload);
   }

   private UploadedFileItem addAndGetUploadedFileItem(String fieldName, WAFFileItemFormData item, File location, long maxFileSize) throws IOException, GeneralException {
      File file = new File(location, "WAF_" + System.currentTimeMillis() + ".tmp");
      LimitInputStreamReader limitInputStreamReader = new LimitInputStreamReader(item.getInputStream(), new FileOutputStream(file), maxFileSize);
      limitInputStreamReader.read();
      item.setInputStream(new FileInputStream(file));
      UploadedFileItem fileItem = new UploadedFileItem(item, file);
      this.inputAPIDefinition.addParsedUploadedFile(fieldName, fileItem);
      this.addHttpAPIFileUpload(new HttpAPIFileUpload(fieldName, fileItem));
      return fileItem;
   }

   void validate() throws APIValidationException, ParseException, RuleException {
      if (!this.isInitialised) {
         this.parse();
      }

      this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM, this.inputAPIDefinition);
      HttpRequestBodyParamValidator requestParamValidator = new HttpRequestBodyParamValidator(
         this.agentProxy, this.inputAPIDefinition, this.httpAPI, this.inputAPIDefinition.getParsedBodyParameterMap()
      );
      requestParamValidator.validate();
      if (this.uploadedFiles == null) {
         if (this.body != null) {
            this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY, this.inputAPIDefinition);
            ValueRule bodyRule = this.httpAPI.getBodyRule();
            if (bodyRule != null) {
               ValidationResult result;
               try {
                  result = Validator.validate(bodyRule, this.body);
               } catch (ParseException var11) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Body Parsing Failed. Http API : {0}, Method : {1}, Remote IP : {2}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr()}
                  );
                  throw new APIParseException(ParseErrorCode.REQUEST_BODY_PARSING_FAILED, var11);
               } catch (ValidationException var12) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Body Validation Failed. Http API : {0}, Method : {1}, Remote IP : {2}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr()}
                  );
                  throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_BODY, var12);
               }

               if (!result.isMatched()) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Invalid Body. Http API : {0}, Method : {1}, Remote IP : {2}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr()}
                  );
                  throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_BODY);
               }

               this.inputAPIDefinition.setValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY, this.body);
            } else {
               LOGGER.log(Level.SEVERE, "Http API Body protection is not found");
               if (!this.agentProxy.isApiDiscoveryEnabled()) {
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_BODY_NOT_FOUND);
               }

               try {
                  RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
                  ValueRule learnedBodyRule = (ValueRule)ruleEngineManager.getRuleWithLearning(null, this.httpAPI.getName(), this.body);
                  this.httpAPI.setBodyRule(learnedBodyRule);
               } catch (RuleException var10) {
                  LOGGER.log(Level.SEVERE, "RuleEngine Manager cannot be initialized", (Throwable)var10);
                  throw new APIValidationException(APIValidationErrorCode.API_DISCOVERY_FAILED, var10);
               }
            }
         }
      } else {
         this.validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.FILE, this.inputAPIDefinition);

         for (Entry<String, List<HttpAPIFileUpload>> fileItemSet : this.uploadedFiles.entrySet()) {
            String fieldName = fileItemSet.getKey();
            WAFAppHttpAPIFile fileConfig = this.httpAPI.getFile(fieldName);
            if (fileConfig != null) {
               if (fileConfig.getMaxOccurrence() != -1 && fileItemSet.getValue().size() > fileConfig.getMaxOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Field {0} has count more than maximum requirement", fieldName);
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_FILE_MAX_OCCURRENCE_FAILED);
               }

               if (fileConfig.getMinOccurrence() != -1 && fileItemSet.getValue().size() < fileConfig.getMinOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Field {0} has count less than minimum requirement", fieldName);
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_FILE_MIN_OCCURRENCE_FAILED);
               }

               for (HttpAPIFileUpload httpAPIFileUpload : fileItemSet.getValue()) {
                  httpAPIFileUpload.setHttpAPIFileRule(fileConfig);
                  this.validateHttpAPIFile(fileConfig, fieldName, httpAPIFileUpload);
               }
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Http API File protection is not found. Http API : {0}, Method : {1}, Remote IP : {2}, File Field Name: {3}",
                  new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), fieldName}
               );
               if (!this.agentProxy.isApiDiscoveryEnabled()) {
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_FILE);
               }

               List<HttpAPIFileUpload> fileItems = fileItemSet.getValue();

               WAFAppHttpAPIFile learnedFile;
               try {
                  learnedFile = new WAFAppHttpAPIFile(fieldName, fileItems.get(0).getValidatedUploadedFile());
                  this.httpAPI.addFile(learnedFile);
               } catch (RuleException var13) {
                  LOGGER.log(
                     Level.SEVERE,
                     "App Http API File discovery failed. Http API : {0}, Method : {1}, Remote IP : {2}, Filed Field Name : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), fieldName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.API_DISCOVERY_FAILED, var13);
               }

               if (fileItems.size() > 1) {
                  for (int i = 1; i < fileItems.size(); i++) {
                     UploadFileRule uploadFileRule = learnedFile.getValueRule();
                     uploadFileRule.update(fileItems.get(i));
                  }
               }
            }
         }
      }

      if (this.httpAPI.getFileMapRule() != null) {
         for (Entry<String, WAFAppHttpAPIFile> fileRule : this.httpAPI.getFileMapRule().entrySet()) {
            if (fileRule.getValue().isMandatory() && (this.uploadedFiles == null || !this.uploadedFiles.containsKey(fileRule.getKey()))) {
               LOGGER.log(Level.SEVERE, "Mandatory File : {0} is missing in the request", fileRule.getKey());
               throw new APIValidationException(APIValidationErrorCode.MISSING_MANDATORY_HTTP_API_FILE);
            }
         }
      }
   }

   private void validateHttpAPIFile(WAFAppHttpAPIFile fileConfig, String fieldName, HttpAPIFileUpload httpAPIFileUpload) throws RuleException, APIValidationException, APIParseException {
      UploadFileRule uploadFileRule = fileConfig.getValueRule();

      ValidationResult result;
      try {
         result = Validator.validate(uploadFileRule, httpAPIFileUpload.getValidatedUploadedFile());
      } catch (ParseException var10) {
         LOGGER.log(
            Level.SEVERE,
            "Upload File Parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}, File Field Name: {3}",
            new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), fieldName}
         );
         throw new APIParseException(ParseErrorCode.FILE_PARSING_FAILED, var10);
      } catch (ValidationException var11) {
         LOGGER.log(
            Level.SEVERE,
            "Upload File validation failed. Http API : {0}, Method : {1}, Remote IP : {2}, File Field Name: {3}",
            new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), fieldName}
         );
         throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_FILE);
      }

      if (result.isMatched()) {
         if (uploadFileRule.getPropertyRule(FileDefinition.FILE_PROPERTY.MALICIOUS) != null
            && uploadFileRule.getPropertyRule(FileDefinition.FILE_PROPERTY.MALICIOUS).getReference().equals(false)
            && this.agentProxy.getZohoMalwareConfig() != null) {
            AntiMalwareClient malwareClient = ZohoMalwareScannerClient.getInstance(this.agentProxy.getZohoMalwareConfig());
            UploadedFileItem uploadedFileItem = (UploadedFileItem)httpAPIFileUpload.getValidatedUploadedFile();
            FileScanResult scanResult = malwareClient.scan(uploadedFileItem.getTmpFile());
            httpAPIFileUpload.setFileScanResult(scanResult);
            if (scanResult.status() == FileScanResult.Status.MALWARE_DETECTED) {
               throw new APIValidationException(APIValidationErrorCode.HTTP_API_MALICIOUS_FILE);
            }
         }

         this.inputAPIDefinition.addValidatedUploadedFile(fieldName, (UploadedFileItem)httpAPIFileUpload.getValidatedUploadedFile());
      } else {
         LOGGER.log(
            Level.SEVERE,
            "Invalid Upload File. Http API : {0}, Method : {1}, Remote IP : {2}, File Field Name: {3}",
            new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), fieldName}
         );
         if (result.getComponentResults() != null) {
            for (Entry<Component, ValidationResult> componentResult : result.getComponentResults().entrySet()) {
               Component fileComponent = componentResult.getKey();
               boolean componentMatched = componentResult.getValue().isMatched();
               if (!componentMatched && fileComponent.equals(FileDefinition.FILE_COMPONENT.FILE_NAME)) {
                  throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_FILENAME);
               }
            }
         }

         throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_FILE);
      }
   }

   private void validateCustomProtection(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpRequestComponent, HttpRequestDefinition requestDefinition) throws ParseException, APIValidationException, RuleException {
      if (this.customProtectionValidator != null) {
         this.customProtectionValidator.validateComponent(httpRequestComponent);
      }
   }

   boolean validateBodyLast() {
      if (this.validateBodyLast == null) {
         long contentLength = this.inputAPIDefinition.getContentLengthFromHeader();
         if (contentLength < 1048576L) {
            this.validateBodyLast = false;
         } else {
            this.validateBodyLast = true;
         }
      }

      return this.validateBodyLast;
   }
}
