package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.db.persistence.metadata.MetaDataException;

public interface CustomAttributeValidator {
   boolean validateStaticAttribute(String var1, String var2, String var3) throws MetaDataException;

   boolean validateDynamicAttribute(String var1, String var2, String var3) throws MetaDataException;
}
