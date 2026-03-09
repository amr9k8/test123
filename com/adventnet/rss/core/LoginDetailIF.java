package com.adventnet.rss.core;

public interface LoginDetailIF {
   FormActionIF getFormAction();

   void setFormAction(FormActionIF var1);

   String getUsername();

   void setUsername(String var1);

   String getPassword();

   void setPassword(String var1);

   String getLoginLink();

   void setLoginLink(String var1);
}
