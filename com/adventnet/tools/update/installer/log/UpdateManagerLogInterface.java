package com.adventnet.tools.update.installer.log;

import java.util.Properties;

public interface UpdateManagerLogInterface {
   void init(Properties var1);

   void log(String var1);

   void log(String var1, int var2);

   void fail(String var1);

   void fail(String var1, Throwable var2);

   String getString(String var1);

   void close();
}
