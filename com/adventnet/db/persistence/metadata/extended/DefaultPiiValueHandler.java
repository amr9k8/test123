package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public class DefaultPiiValueHandler implements PiiValueHandler {
   private static final String ENCRYPT = "ENCRYPT";
   private static final String EMAIL = "EMAIL";
   private static final String SHUFFLE = "SHUFFLE";
   private static final String PREFIX = "PREFIX";
   private static final String SUFFIX = "SUFFIX";
   private static final String PHONE = "PHONE";
   private static final String HIDE = "HIDE";
   private static final String MASK = "MASK";
   private static final String NONE = "NONE";
   private static final String DEFAULT = "DEFAULT";
   protected static String defaultPiiValue = PersistenceInitializer.getConfigurationValue("pii.default");
   protected static final boolean IS_PII_ENABLED = Boolean.valueOf(PersistenceInitializer.getConfigurationValue("pii.enable"));

   public DefaultPiiValueHandler() {
      if (defaultPiiValue == null) {
         defaultPiiValue = "NONE";
      }
   }

   @Override
   public String getMaskedValue(Object value, String type, Object additionalParam) {
      if (!IS_PII_ENABLED) {
         return String.valueOf(value);
      } else if (value == null) {
         return null;
      } else {
         String data = String.valueOf(value);
         int offset;
         if (additionalParam != null && additionalParam instanceof Integer) {
            offset = (Integer)additionalParam;
         } else {
            offset = 4;
         }

         if (type.equals("DEFAULT")) {
            type = defaultPiiValue;
         }

         if (!type.equals("SHUFFLE")) {
            if (type.equals("PREFIX")) {
               return data.length() > offset ? data.substring(0, offset).replaceAll(".", "*") + data.substring(offset) : this.mask(data);
            } else if (type.equals("SUFFIX")) {
               return data.length() > offset ? data.substring(0, offset) + data.substring(offset).replaceAll(".", "*") : this.mask(data);
            } else if (type.equals("EMAIL")) {
               return data.replaceAll("\\b(\\w{2})[^@]+@(\\w{2})\\S+(\\.[^\\s.]+)", "$1***@$2****$3");
            } else if (type.equals("PHONE")) {
               int length = data.length();
               return length > offset ? data.substring(0, length - offset).replaceAll(".", "*") + data.substring(length - offset) : this.mask(data);
            } else if (type.equals("HIDE")) {
               return "";
            } else if (type.equals("ENCRYPT")) {
               return CryptoUtil.encrypt(data);
            } else if (type.equals("MASK")) {
               return this.mask(data);
            } else {
               return type.equals("NONE") ? data : this.mask(data);
            }
         } else {
            List<String> valueAsList = Arrays.asList(data.split(""));
            Collections.shuffle(valueAsList);
            StringBuilder shuffledData = new StringBuilder();
            Iterator<String> dataIterator = valueAsList.iterator();

            while (dataIterator.hasNext()) {
               shuffledData.append(dataIterator.next());
            }

            return shuffledData.toString();
         }
      }
   }

   private String mask(String data) {
      return "*****";
   }

   @Override
   public String getMaskedValue(Object value, String type) {
      return this.getMaskedValue(value, type, null);
   }
}
