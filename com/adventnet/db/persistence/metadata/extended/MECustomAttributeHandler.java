package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.internal.AppResources;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MECustomAttributeHandler implements CustomAttributeHandler {
   private static final Logger LOGGER = Logger.getLogger(MECustomAttributeHandler.class.getName());
   private String dynamicFile = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "CustomAttr" + File.separator + "dynamic.attr";
   private Properties dynamicProperties = new Properties();
   private static final String ADD_ATTR = "add";
   private static final String MODIFY_ATTR = "modify";
   private static final String DELETE_ATTR = "delete";

   @Override
   public boolean setAttribute(String tableName, String columnName, String attributeName, String value) throws IOException, DataAccessException, MetaDataException {
      if (!attributeName.equals("maxsize") && !attributeName.equals("defaultvalue")) {
         String key = this.getKey(tableName, columnName, attributeName);
         CustomAttributeValidator instance = MetaDataUtil.getValidator(attributeName);
         if (instance == null) {
            instance = MetaDataUtil.getValidator("defaultvalidator");
         }

         if (this.dynamicProperties.get(key) == null) {
            if (instance.validateDynamicAttribute(key, null, value)) {
               return this.modifyDynamicFile(key, value, "add");
            }
         } else if (instance.validateDynamicAttribute(key, MetaDataUtil.getAttribute(key), value)) {
            return this.modifyDynamicFile(key, value, "modify");
         }

         return false;
      } else {
         throw new MetaDataException("maxSize/defaultValue of columns should not be changed during run time");
      }
   }

   private synchronized boolean modifyDynamicFile(String attrName, String attrValue, String action) throws IOException {
      if (action.equals("add")) {
         StringBuilder s = new StringBuilder();
         s.append("\n");
         s.append(attrName);
         s.append(" = ");
         s.append(attrValue);
         this.dynamicProperties.setProperty(attrName, attrValue);
         this.appendAttribute(s.toString());
         return true;
      } else {
         FileOutputStream fout = null;

         boolean e;
         try {
            fout = new FileOutputStream(this.dynamicFile);
            if (action.equals("modify")) {
               this.dynamicProperties.setProperty(attrName, attrValue);
               this.dynamicProperties.store(fout, null);
            }

            if (!action.equals("delete")) {
               return true;
            }

            if (this.dynamicProperties.remove(attrName) != null) {
               this.dynamicProperties.store(fout, null);
               return true;
            }

            LOGGER.log(Level.WARNING, "There is no custom attribute with key :: " + attrName);
            e = false;
         } catch (Exception var17) {
            LOGGER.log(Level.SEVERE, "Exception occured while storing dynamic attribute in dynamic.attr :: " + var17.getMessage());
            var17.printStackTrace();
            this.dynamicProperties.store(fout, null);
            return false;
         } finally {
            try {
               if (fout != null) {
                  fout.close();
               }
            } catch (Exception var16) {
               var16.printStackTrace();
            }
         }

         return e;
      }
   }

   private void appendAttribute(String attribute) {
      try {
         File file = new File(this.dynamicFile);
         if (!file.exists()) {
            file.getParentFile().mkdirs();
            file.createNewFile();
         }

         try (
            FileWriter fw = new FileWriter(file.getAbsoluteFile(), true);
            BufferedWriter bw = new BufferedWriter(fw);
         ) {
            bw.write(attribute);
         }
      } catch (IOException var35) {
         var35.printStackTrace();
      }
   }

   @Override
   public boolean setAttribute(String tableName, String attributeName, String value) throws IOException, DataAccessException, MetaDataException {
      return this.setAttribute(tableName, null, attributeName, value);
   }

   @Override
   public boolean removeAttribute(String tableName, String columnName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      if (attributeName.equals("maxsize") || attributeName.equals("defaultvalue")) {
         throw new MetaDataException("maxSize/defaultValue of columns should not be changed during run time");
      } else if (this.dynamicProperties.isEmpty()) {
         LOGGER.log(Level.WARNING, "There are no custom attributes to delete");
         return false;
      } else {
         String key = this.getKey(tableName, columnName, attributeName);
         return this.modifyDynamicFile(key, null, "delete");
      }
   }

   @Override
   public boolean removeAttribute(String tableName, String attributeName) throws IOException, DataAccessException, MetaDataException {
      return this.removeAttribute(tableName, null, attributeName);
   }

   public ConcurrentHashMap<String, String> loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      File file = new File(this.dynamicFile);
      if (file.exists()) {
         try (FileInputStream fileInput = new FileInputStream(this.dynamicFile)) {
            this.dynamicProperties.load(fileInput);
         }

         return new ConcurrentHashMap<>(this.dynamicProperties);
      } else {
         return new ConcurrentHashMap<>();
      }
   }

   private String getKey(String tableName, String columnName, String attributeName) {
      String key = null;
      if (columnName != null) {
         key = tableName + "." + columnName + "." + attributeName;
      } else {
         key = tableName + "." + attributeName;
      }

      return key;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Map loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException {
      return this.loadDynamicCustomDDAttributes();
   }
}
