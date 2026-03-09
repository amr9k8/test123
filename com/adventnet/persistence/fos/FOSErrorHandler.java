package com.adventnet.persistence.fos;

/** @deprecated */
public interface FOSErrorHandler {
   void handleError(FOSException var1);

   void handleReplicationError(int var1, String var2, String var3, boolean var4);
}
