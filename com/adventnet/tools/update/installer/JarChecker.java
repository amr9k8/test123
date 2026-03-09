package com.adventnet.tools.update.installer;

import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

public class JarChecker {
   public String getTheMainAttributesValue(String jarName, String key) {
      String value = null;

      try {
         JarFile jar = new JarFile(jarName);
         Manifest mani = jar.getManifest();
         Attributes mainAttr = mani.getMainAttributes();
         Object[] obj = this.getTheAttributesKeys(mainAttr);

         for (int j = 0; j < obj.length; j++) {
            if (obj[j].toString().equalsIgnoreCase(key)) {
               return (String)mainAttr.get(obj[j]);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return value;
   }

   private Object[] getTheAttributesValues(Attributes attr) {
      Object[] key = attr.keySet().toArray();
      int length = key.length;
      Object[] values = new Object[length];

      for (int j = 0; j < length; j++) {
         values[j] = attr.get(key[j]);
      }

      return values;
   }

   private Object[] getTheAttributesKeys(Attributes attr) {
      return attr.keySet().toArray();
   }

   public String getTheSubAttributesValue(String jarName, String key) {
      String value = null;

      try {
         JarFile jar = new JarFile(jarName);
         Manifest mani = jar.getManifest();
         Map map = mani.getEntries();
         Object[] array = map.keySet().toArray();

         for (int i = 0; i < array.length; i++) {
            Attributes attr = (Attributes)map.get(array[i]);
            Object[] obj = this.getTheAttributesKeys(attr);

            for (int j = 0; j < obj.length; j++) {
               if (obj[j].toString().equalsIgnoreCase(key)) {
                  return (String)attr.get(obj[j]);
               }
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return value;
   }
}
