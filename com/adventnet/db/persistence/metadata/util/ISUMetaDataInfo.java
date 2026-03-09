package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.MetaDataException;
import java.net.URL;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class ISUMetaDataInfo extends LocalMetaDataInfo {
   public static boolean forNewAttributes = false;
   private ConcurrentHashMap<String, String> newCustomAttributes = new ConcurrentHashMap<>(16, 0.75F, 1);

   @Override
   public void loadCustomAttributes(List<URL> listOfExtendedDDFiles, boolean validate, boolean loadDynamicAttributes) throws Exception {
      if (forNewAttributes) {
         this.newCustomAttributes.putAll(MetaDataUtil.getCustomAttributes(listOfExtendedDDFiles, validate));
      } else {
         super.loadCustomAttributes(listOfExtendedDDFiles, validate, false);
      }
   }

   @Override
   public String getAttribute(String key) throws MetaDataException {
      return forNewAttributes ? this.newCustomAttributes.get(key) : this.customAttributes.get(key);
   }
}
