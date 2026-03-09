package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.db.persistence.metadata.MetaDataException;

public class DefaultValueValidator implements CustomAttributeValidator {
   @Override
   public boolean validateStaticAttribute(String key, String existingAttrValue, String newAttrValue) throws MetaDataException {
      if (newAttrValue != null && !newAttrValue.isEmpty()) {
         return true;
      } else {
         throw new MetaDataException("value provided for key [" + key + "]  cannot have empty/null value");
      }
   }

   @Override
   public boolean validateDynamicAttribute(String key, String existingAttrValue, String newAttrValue) throws MetaDataException {
      throw new MetaDataException("defaultValue of column should not be changed during run time");
   }
}
