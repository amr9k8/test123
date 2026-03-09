package com.adventnet.db.persistence.metadata.extended;

public interface PiiValueHandler {
   String getMaskedValue(Object var1, String var2);

   String getMaskedValue(Object var1, String var2, Object var3);
}
