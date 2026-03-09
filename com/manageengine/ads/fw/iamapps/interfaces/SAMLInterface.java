package com.manageengine.ads.fw.iamapps.interfaces;

import java.io.File;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface SAMLInterface {
   void logout(HttpServletRequest var1, HttpServletResponse var2);

   void samlMFADispatch(HttpServletRequest var1, HttpServletResponse var2, ServletContext var3) throws Exception;

   void samlLoginDispatch(HttpServletRequest var1, HttpServletResponse var2) throws Exception;

   String getProductAccessUrl();

   boolean storeSAMLLogo(String var1, File var2);
}
