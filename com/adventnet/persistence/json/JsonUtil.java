package com.adventnet.persistence.json;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.EnDecryptionValueHandler;
import com.adventnet.persistence.PersistenceUtil;
import org.json.JSONException;

public class JsonUtil {
   private static EnDecryptionValueHandler enDecryptionValueHandler = null;

   static void assertTableName(String tableName) throws JSONException {
      try {
         if (MetaDataUtil.getTableDefinitionByName(tableName) == null) {
            throw createJsonExpception("Wrong table Name - " + tableName);
         }
      } catch (MetaDataException var2) {
         var2.printStackTrace();
      }
   }

   static JSONException createJsonExpception(String message) {
      return createJsonExpception(message, null);
   }

   static JSONException createJsonExpception(String message, Throwable cause) {
      JSONException toRet = new JSONException(message);
      if (cause != null) {
         toRet.initCause(cause);
      }

      return toRet;
   }

   private static EnDecryptionValueHandler getEnDecryptionHandler() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      if (enDecryptionValueHandler == null) {
         String className = PersistenceUtil.getEnDecryptionValueHandler("JSON");
         if (className == null) {
            className = JsonEnDecryptionValueHandler.class.getName();
         }

         enDecryptionValueHandler = (EnDecryptionValueHandler)Class.forName(className).newInstance();
      }

      return enDecryptionValueHandler;
   }

   public static String encryptValue(String value) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      return getEnDecryptionHandler().encrypt(value);
   }

   public static String decryptValue(String value) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      return getEnDecryptionHandler().decrypt(value);
   }
}
