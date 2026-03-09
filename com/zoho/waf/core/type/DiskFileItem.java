package com.zoho.waf.core.type;

import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.core.type.def.FileItem;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.util.FileUtil;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DiskFileItem extends FileItem implements DiskFileDefinition {
   private static final Logger LOGGER = Logger.getLogger(DiskFileItem.class.getName());
   private Map<Component, ParsedObject> parsedComponents;
   private final File file;
   private DiskFileDefinition.ACCESS_TYPE accessType;
   private String directory;

   public DiskFileItem(File file, DiskFileDefinition.ACCESS_TYPE accessType) {
      super(file.getName(), null);
      this.file = file;
      this.accessType = accessType;
      this.setDirectory(file.getParent());
   }

   public void setDirectory(String directory) {
      this.directory = directory;
   }

   @Override
   public String getDirectory() {
      return this.directory;
   }

   @Override
   public Object getContent() {
      if (this.content == null) {
         this.content = this.getParsedContentObject();
      }

      return this.content;
   }

   private Object getParsedContentObject() {
      try {
         return FileUtil.readFileAsString(this.file);
      } catch (IOException var2) {
         LOGGER.log(Level.SEVERE, "Content parsing from file failed");
         return null;
      }
   }

   @Override
   public DiskFileDefinition.ACCESS_TYPE getAccessType() {
      return this.accessType;
   }

   @Override
   public Object getProperty(Property property) {
      if (property instanceof DiskFileDefinition.DISK_FILE_PROPERTY) {
         DiskFileDefinition.DISK_FILE_PROPERTY diskFileProperty = (DiskFileDefinition.DISK_FILE_PROPERTY)property;
         switch (diskFileProperty) {
            case READ:
               return this.getAccessType() == DiskFileDefinition.ACCESS_TYPE.READ;
            case CREATE:
               return this.getAccessType() == DiskFileDefinition.ACCESS_TYPE.CREATE;
            case UPDATE:
               return this.getAccessType() == DiskFileDefinition.ACCESS_TYPE.UPDATE;
         }
      }

      return null;
   }

   @Override
   public void setParsedComponentValue(Component component, ParsedObject componentValue) {
      if (component instanceof DiskFileDefinition.DISK_FILE_COMPONENT) {
         if (this.parsedComponents == null) {
            this.parsedComponents = new HashMap<>();
         }

         this.parsedComponents.put(component, componentValue);
      }
   }

   @Override
   public ParsedObject getParsedComponentValue(Component component) {
      if (component instanceof DiskFileDefinition.DISK_FILE_COMPONENT) {
         DiskFileDefinition.DISK_FILE_COMPONENT fileComponent = (DiskFileDefinition.DISK_FILE_COMPONENT)component;
         ParsedObject parsedObject = this.parsedComponents == null ? null : this.parsedComponents.get(fileComponent);
         if (parsedObject == null) {
            Object object = null;
            switch (fileComponent) {
               case DIRECTORY:
                  object = this.getDirectory();
               default:
                  parsedObject = new ParsedObject(object);
                  this.setParsedComponentValue(fileComponent, parsedObject);
            }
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
      if (component instanceof DiskFileDefinition.DISK_FILE_COMPONENT) {
         DiskFileDefinition.DISK_FILE_COMPONENT fileComponent = (DiskFileDefinition.DISK_FILE_COMPONENT)component;
         switch (fileComponent) {
            case DIRECTORY:
               return this.getDirectory();
         }
      }

      return null;
   }
}
