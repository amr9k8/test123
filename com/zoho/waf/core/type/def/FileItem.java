package com.zoho.waf.core.type.def;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.validator.ParsedObject;
import java.util.HashMap;
import java.util.Map;

public class FileItem implements FileDefinition {
   private Map<Component, ParsedObject> parsedComponents;
   private String fileName;
   private String fileExtension;
   protected Object content;
   private String hash;

   public FileItem(String fileName, Object content) {
      this.fileName = fileName;
      this.content = content;
      this.initFileExtension();
   }

   private void initFileExtension() {
      if (this.fileName != null) {
         int idx = this.fileName.lastIndexOf(".");
         if (idx != -1) {
            this.fileExtension = this.fileName.substring(idx + 1);
         }
      }
   }

   public void setFileName(String fileName) {
      this.fileName = fileName;
   }

   @Override
   public String getFileName() {
      return this.fileName;
   }

   @Override
   public String getFileExtension() {
      return this.fileExtension;
   }

   @Override
   public Object getContent() {
      return this.content;
   }

   @Override
   public Object getValue() {
      return this;
   }

   public void setHash(String hash) {
      this.hash = hash;
   }

   @Override
   public String getHash() {
      return this.hash;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof FileDefinition.FILE_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof FileDefinition.FILE_COMPONENT) {
         FileDefinition.FILE_COMPONENT fileComponent = (FileDefinition.FILE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(fileComponent);
         if (parsedObject == null) {
            Object object = null;
            switch (fileComponent) {
               case FILE_NAME:
                  object = this.fileName;
                  break;
               case FILE_EXTENSION:
                  object = this.fileExtension;
                  break;
               case CONTENT:
                  object = this.content;
                  break;
               case HASH:
                  object = this.hash;
            }

            parsedObject = new ParsedObject(object);
            this.setParsedComponentValue(fileComponent, parsedObject);
         }

         return parsedObject;
      } else {
         return null;
      }
   }

   @Override
   public void setValidatedComponentValue(Component component, Object value) {
   }

   @Override
   public Object getValidatedComponentValue(Component component) {
      if (component instanceof FileDefinition.FILE_COMPONENT) {
         FileDefinition.FILE_COMPONENT fileComponent = (FileDefinition.FILE_COMPONENT)component;
         switch (fileComponent) {
            case FILE_NAME:
               return this.getFileName();
            case FILE_EXTENSION:
               return this.getFileExtension();
            case CONTENT:
               return this.getContent();
            case HASH:
               return this.getHash();
         }
      }

      return null;
   }

   @Override
   public boolean isMalicious() {
      return false;
   }
}
