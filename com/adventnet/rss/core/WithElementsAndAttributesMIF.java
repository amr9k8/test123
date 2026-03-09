package com.adventnet.rss.core;

public interface WithElementsAndAttributesMIF {
   String getElementValue(String var1);

   String[] getElementValues(String var1, String[] var2);

   String getAttributeValue(String var1, String var2);

   String[] getAttributeValues(String var1, String[] var2);
}
