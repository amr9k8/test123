package com.adventnet.sym.adsm.common.server.model;

import java.util.Properties;

public interface NativeListener {
   void addRow(Properties var1);

   boolean isCompleted();

   String getPrimaryGroupToken(String var1, String var2);
}
