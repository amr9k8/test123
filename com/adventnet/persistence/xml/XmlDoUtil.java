package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.EnDecryptionValueHandler;
import com.adventnet.persistence.PersistenceUtil;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class XmlDoUtil {
   private static final Logger LOGGER = Logger.getLogger(XmlDoUtil.class.getName());
   private static EnDecryptionValueHandler enDecryptionValueHandler = null;

   private XmlDoUtil() {
   }

   public static ParentChildrenMap getPCM(String rootName, DataObject data) throws Exception {
      ParentChildrenMap pcm = null;
      List tableNames = PersistenceUtil.sortTables(data.getTableNames());
      boolean swap_parent_child = false;
      XmlFormatBuilder builder = new XmlFormatBuilder(swap_parent_child);
      return builder.createFormat(tableNames, rootName);
   }

   public static Object convert(String value, String dataType) throws MetaDataException {
      return MetaDataUtil.convert(value, dataType);
   }

   public static boolean checkIfDynamicValueGeneratorExists(String tableName) {
      boolean exists = false;
      Object[] keys = DynamicValueHandlerRepositry.dynamicHandlers.keySet().toArray();
      LOGGER.log(Level.FINE, "Dynamic value handlers are {0}", DynamicValueHandlerRepositry.dynamicHandlers);
      if (keys.length <= 0) {
         return false;
      } else {
         for (int i = 0; i < keys.length; i++) {
            String key = (String)keys[i];
            if (key.startsWith(tableName)) {
               exists = true;
               break;
            }
         }

         return exists;
      }
   }

   private static EnDecryptionValueHandler getEnDecryptionHandler() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      if (enDecryptionValueHandler == null) {
         String className = PersistenceUtil.getEnDecryptionValueHandler("XML");
         if (className != null) {
            enDecryptionValueHandler = (EnDecryptionValueHandler)Class.forName(className).newInstance();
         }
      }

      return enDecryptionValueHandler;
   }

   public static String encryptValue(String value) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      return getEnDecryptionHandler() != null ? enDecryptionValueHandler.encrypt(value) : value;
   }

   public static String decryptValue(String value) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      return getEnDecryptionHandler() != null ? enDecryptionValueHandler.decrypt(value) : value;
   }
}
