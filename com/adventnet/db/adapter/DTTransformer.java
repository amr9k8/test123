package com.adventnet.db.adapter;

public interface DTTransformer {
   Object transform(String var1, String var2, Object var3, String var4) throws Exception;

   Object unTransform(String var1, String var2, Object var3, String var4) throws Exception;
}
