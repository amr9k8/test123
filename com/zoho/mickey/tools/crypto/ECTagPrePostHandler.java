package com.zoho.mickey.tools.crypto;

public interface ECTagPrePostHandler {
   void preHandle() throws Exception;

   void postHandle(boolean var1) throws Exception;
}
