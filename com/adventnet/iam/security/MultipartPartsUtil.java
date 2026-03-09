package com.adventnet.iam.security;

import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.http.Part;
import org.apache.commons.lang3.mutable.MutableLong;

public class MultipartPartsUtil {
   private static final Pattern FILE_NAME_SPLIT_PATTERN = Pattern.compile("[\\/\\\\]");
   private static final Logger LOGGER = Logger.getLogger(MultipartPartsUtil.class.getName());

   public static void initParts(
      SecurityRequestWrapper securityRequestWrapper, Collection<Part> parts, Map<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecord
   ) throws IOException, ServletException {
      try {
         Map<String, List<UploadedFilePart>> paramToPartsMap = new HashMap<>();
         securityRequestWrapper.setPartsMap(paramToPartsMap);
         MutableLong uploadedFilesSizeInBytes = new MutableLong();
         if (parts.isEmpty()) {
            LOGGER.log(
               Level.WARNING,
               "Getting empty parts list, cause of this problem is whether multipart not confgured to this servlet or request not contains multipart data"
            );
         }

         for (Part part : parts) {
            String submittedFileName = UploadedFilePart.getSubmittedFileName(part);
            if (submittedFileName != null) {
               UploadedFilePart uploadedFilePart = createBasicValidatedUploadedFilePart(
                  securityRequestWrapper, part, submittedFileName, fileUploadRecord, uploadedFilesSizeInBytes
               );
               if (uploadedFilePart != null) {
                  if (paramToPartsMap.get(uploadedFilePart.getFieldName()) == null) {
                     paramToPartsMap.put(uploadedFilePart.getFieldName(), new ArrayList<>());
                  }

                  paramToPartsMap.get(uploadedFilePart.getName()).add(uploadedFilePart);
               }
            }
         }

         LOGGER.log(Level.INFO, "Parts are successfully validated and mapped to UploadedFileParts");
      } finally {
         for (Part partx : parts) {
            partx.delete();
         }

         parts.clear();
      }
   }

   private static UploadedFilePart createBasicValidatedUploadedFilePart(
      SecurityRequestWrapper securityRequestWrapper,
      Part part,
      String submittedFileName,
      Map<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecord,
      MutableLong uploadedFilesSizeInBytes
   ) throws IOException {
      File file = SecurityUtil.createTempFile(new TempFileName(securityRequestWrapper.getURLActionRule()));
      String[] str = FILE_NAME_SPLIT_PATTERN.split(submittedFileName);
      String validatedFileName = str[str.length - 1];
      UploadedFilePart uploadedFilePart = new UploadedFilePart(validatedFileName, part.getName(), part.getContentType());
      HttpAPIAccessTracker httpAPIAccessTracker = WAFAPITransaction.getInstance().getHttpAPIAccessTracker();
      if (httpAPIAccessTracker != null) {
         WAFNGHttpAPIFileUpload httpAPIFileUpload = new WAFNGHttpAPIFileUpload(uploadedFilePart);
         httpAPIAccessTracker.trackFileUpload(httpAPIFileUpload);
      }

      UploadFileRule uploadRule = securityRequestWrapper.getURLActionRule().getUploadFileRule(part.getName());
      if (uploadRule == null) {
         uploadRule = SecurityFilterProperties.getInstance(securityRequestWrapper)
            .getSecurityProvider()
            .getDynamicFileRule(securityRequestWrapper, securityRequestWrapper.getURLActionRule(), uploadedFilePart);
      }

      if (uploadRule == null) {
         LOGGER.log(
            Level.INFO, "Upload rule for the file {0} is not configured for the URL {1}", new Object[]{part.getName(), securityRequestWrapper.getRequestURI()}
         );
         throw new IAMSecurityException(
            "UPLOAD_RULE_NOT_CONFIGURED",
            securityRequestWrapper.getRequestURI(),
            securityRequestWrapper.getRemoteAddr(),
            securityRequestWrapper.getHeader("Referer"),
            part.getName(),
            uploadRule
         );
      } else {
         try {
            long maxAllowedSize = SecurityFilterProperties.getInstance(securityRequestWrapper)
               .getSecurityProvider()
               .getMaximumUploadSize(securityRequestWrapper, securityRequestWrapper.getURLActionRule());
            long maxAllowedSizeInBytes = maxAllowedSize != -1L ? maxAllowedSize : uploadRule.getMaxSizeInKB();
            if (maxAllowedSizeInBytes > 0L) {
               maxAllowedSizeInBytes *= 1024L;
            }

            if (part.getSize() > maxAllowedSizeInBytes) {
               LOGGER.log(Level.SEVERE, "Size of uploaded file is more than the allowed-file-size limit of \"{0}\" kb ", new Object[]{maxAllowedSizeInBytes});
               throw new IAMSecurityException(
                  "FILE_SIZE_MORE_THAN_ALLOWED_SIZE",
                  securityRequestWrapper.getRequestURI(),
                  securityRequestWrapper.getRemoteAddr(),
                  securityRequestWrapper.getHeader("Referer"),
                  null,
                  submittedFileName,
                  part.getSize(),
                  uploadRule.getFieldName(),
                  uploadRule
               );
            } else {
               securityRequestWrapper.validateNumberOfUploads(uploadedFilePart, uploadRule, fileUploadRecord);
               if (part.getSize() > -1L) {
                  uploadedFilesSizeInBytes.add(part.getSize());
                  if (securityRequestWrapper.getURLActionRule().isFileUploadMaxSizeExceeded(uploadedFilesSizeInBytes.getValue() / 1024L)) {
                     throw new IAMSecurityException("URL_FILE_UPLOAD_MAX_SIZE_LIMIT_EXCEEDED");
                  }
               }

               if (part.getSize() == 0L && submittedFileName.length() > 0 && !uploadRule.isAllowedEmptyFile()) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Empty file is not allowed for the field : \"{0}\" for the request URI \"{1}\"",
                     new Object[]{part.getName(), securityRequestWrapper.getRequestURI()}
                  );
                  throw new IAMSecurityException(
                     "EMPTY_FILE_NOT_ALLOWED",
                     securityRequestWrapper.getRequestURI(),
                     securityRequestWrapper.getRemoteAddr(),
                     securityRequestWrapper.getHeader("Referer"),
                     null,
                     validatedFileName,
                     0L,
                     part.getName(),
                     uploadRule
                  );
               } else {
                  boolean ignoreEmptyFile = SecurityFilterProperties.getInstance(securityRequestWrapper).isIgnoreEmptyFile();
                  if (part.getSize() <= 0L && ignoreEmptyFile) {
                     LOGGER.log(
                        Level.WARNING,
                        "This uploaded file [filename: \"{0}\" filedname:\"{1}\"] skipped due to empty file content",
                        new Object[]{submittedFileName, uploadRule.getFieldName()}
                     );
                     return null;
                  } else {
                     part.write(file.getAbsolutePath());
                     ExecutionTimer cdtimer = ExecutionTimer.startInstance();
                     String contentType = SecurityUtil.getMimeType(securityRequestWrapper, file, validatedFileName);
                     ZSEC_PERFORMANCE_ANOMALY.pushMimeDetection(securityRequestWrapper.getRequestURI(), validatedFileName, contentType, cdtimer);
                     uploadedFilePart.setFileSize(part.getSize());
                     uploadedFilePart.setUploadedFile(file);
                     uploadedFilePart.setContentTypeDetected(contentType);
                     return uploadedFilePart;
                  }
               }
            }
         } catch (Exception var18) {
            file.delete();
            IAMSecurityException ise = null;
            if (var18 instanceof IAMSecurityException) {
               ise = (IAMSecurityException)var18;
            } else {
               if (!(var18 instanceof IOException)) {
                  LOGGER.log(
                     Level.INFO,
                     "The files uploaded for the request URI {0} consumed {1} bytes",
                     new Object[]{securityRequestWrapper.getRequestURI(), uploadedFilesSizeInBytes}
                  );
                  throw var18;
               }

               LOGGER.log(
                  Level.INFO,
                  "The files uploaded for the request URI {0} consumed {1} bytes",
                  new Object[]{securityRequestWrapper.getRequestURI(), uploadedFilesSizeInBytes}
               );
               ise = new IAMSecurityException(var18.getMessage());
            }

            if (uploadRule.continueOnError()) {
               uploadedFilePart.addSecurityException(ise);
               return uploadedFilePart;
            } else {
               throw ise;
            }
         }
      }
   }
}
