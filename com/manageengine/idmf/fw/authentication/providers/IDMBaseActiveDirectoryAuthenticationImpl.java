package com.manageengine.idmf.fw.authentication.providers;

import com.manageengine.idmf.fw.authentication.IDMBaseAuthenticationImpl;

public class IDMBaseActiveDirectoryAuthenticationImpl extends IDMBaseAuthenticationImpl {
   public static final String TAG_NAME = "ActiveDirectory";

   @Override
   public String getTagName() throws Exception {
      return "ActiveDirectory";
   }
}
