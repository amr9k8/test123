package com.adventnet.persistence.xml;

import java.util.Properties;

public interface DynamicValueHandler extends StateHolder {
   Object getColumnValue(String var1, String var2, Properties var3, String var4) throws DynamicValueHandlingException;

   String getAttributeValue(String var1, String var2, Properties var3, Object var4) throws DynamicValueHandlingException;
}
