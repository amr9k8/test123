package com.zoho.waf.util.json;

import java.lang.reflect.Field;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JSONFactory {
   private static final Logger LOGGER = Logger.getLogger(JSONFactory.class.getName());
   private static final String JACKSON_LIBRARY_CLASS = "com.zoho.waf.util.json.JacksonLibrary";
   private static JSONLibrary defaultLibrary;

   public static JSONLibrary library() {
      return defaultLibrary;
   }

   static {
      try {
         Class<?> jacksonLibraryClass = Class.forName("com.zoho.waf.util.json.JacksonLibrary");
         Field initFailedField = jacksonLibraryClass.getField("initFailed");
         boolean initFailed = initFailedField.getBoolean(null);
         if (!initFailed) {
            Field JSONLibraryField = jacksonLibraryClass.getField("INSTANCE");
            defaultLibrary = (JSONLibrary)JSONLibraryField.get(null);
         }
      } catch (IllegalArgumentException | NoClassDefFoundError | ReflectiveOperationException var4) {
         LOGGER.log(Level.WARNING, "Cannot access {0} due to {1}.", new Object[]{"com.zoho.waf.util.json.JacksonLibrary", var4.toString()});
      }

      if (defaultLibrary == null) {
         defaultLibrary = JsonOrgLibrary.INSTANCE;
      }

      LOGGER.log(Level.INFO, "Using JSON library {0}.", defaultLibrary.getClass().getName());
   }
}
