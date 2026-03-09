package com.adventnet.db.persistence.metadata.extended;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.persistence.DataAccessException;
import java.io.IOException;
import java.util.Map;

public interface CustomAttributeHandler {
   boolean setAttribute(String var1, String var2, String var3, String var4) throws IOException, DataAccessException, MetaDataException;

   boolean setAttribute(String var1, String var2, String var3) throws IOException, DataAccessException, MetaDataException;

   Map<String, String> loadDynamicCustomDDAttributes() throws IOException, DataAccessException, MetaDataException;

   boolean removeAttribute(String var1, String var2, String var3) throws IOException, DataAccessException, MetaDataException;

   boolean removeAttribute(String var1, String var2) throws IOException, DataAccessException, MetaDataException;
}
