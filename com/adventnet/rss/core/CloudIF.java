package com.adventnet.rss.core;

public interface CloudIF {
   String getDomain();

   void setDomain(String var1);

   int getPort();

   void setPort(int var1);

   String getPath();

   void setPath(String var1);

   String getRegisterProcedure();

   void setRegisterProcedure(String var1);

   String getProtocol();

   void setProtocol(String var1);
}
