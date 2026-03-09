package com.adventnet.mfw;

import java.util.Properties;

public interface ServerInterface {
   void startServer(Properties var1) throws Throwable;

   void sendStartUpNotification(Properties var1) throws Exception;

   void shutDown(boolean var1) throws Exception;

   String getVersion() throws Exception;

   int reinitialize(boolean var1);

   int restoreDB(String var1, String var2) throws Exception;

   int fileBackup(String var1, String var2) throws Exception;

   void startDB() throws Exception;

   void stopDB() throws Exception;

   int backupDB(String var1, String var2, int var3, String var4) throws Exception;

   void runStandAlone() throws Exception;

   long getServerID();

   void runStandAlone(String[] var1) throws Exception;
}
