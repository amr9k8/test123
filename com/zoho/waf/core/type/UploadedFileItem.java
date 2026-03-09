package com.zoho.waf.core.type;

import com.zoho.waf.core.parser.file.TikaMimeParser;
import com.zoho.waf.core.type.def.FileItem;
import com.zoho.waf.core.type.def.UploadedFileDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.error.GeneralException;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class UploadedFileItem extends FileItem implements UploadedFileDefinition {
   private Map<Component, ParsedObject> parsedComponents;
   private String detectedContentType;
   private String uploadContentType;
   private File tmpFile;

   public UploadedFileItem(FormData formData, File file) throws GeneralException {
      super(formData.fileName, formData.inputStream);
      this.tmpFile = file;
      this.uploadContentType = formData.getContentType();
      TikaMimeParser mimeParser = new TikaMimeParser(formData.inputStream, this.getFileName());
      this.detectedContentType = mimeParser.getMimeType();
   }

   public UploadedFileItem(String fileName) {
      super(fileName, null);
   }

   public void setDetectedContentType(String detectedContentType) {
      this.detectedContentType = detectedContentType;
   }

   @Override
   public String getDetectedContentType() {
      return this.detectedContentType;
   }

   @Override
   public String getUploadContentType() {
      return this.uploadContentType;
   }

   public File getTmpFile() {
      return this.tmpFile;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof UploadedFileDefinition.UPLOADED_FILE_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof UploadedFileDefinition.UPLOADED_FILE_COMPONENT) {
         UploadedFileDefinition.UPLOADED_FILE_COMPONENT fileComponent = (UploadedFileDefinition.UPLOADED_FILE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(fileComponent);
         if (parsedObject == null) {
            Object object = null;
            switch (fileComponent) {
               case DETECTED_CONTENT_TYPE:
                  object = this.getDetectedContentType();
                  break;
               case UPLOAD_CONTENT_TYPE:
                  object = this.getUploadContentType();
            }

            parsedObject = new ParsedObject(object);
            this.setParsedComponentValue(fileComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return super.getParsedComponentValue(component);
      }
   }

   @Override
   public void setValidatedComponentValue(Component component, Object value) {
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof UploadedFileDefinition.UPLOADED_FILE_COMPONENT) {
         UploadedFileDefinition.UPLOADED_FILE_COMPONENT fileComponent = (UploadedFileDefinition.UPLOADED_FILE_COMPONENT)component;
         switch (fileComponent) {
            case DETECTED_CONTENT_TYPE:
               return this.getDetectedContentType();
            case UPLOAD_CONTENT_TYPE:
               return this.getUploadContentType();
         }
      }

      return null;
   }
}
