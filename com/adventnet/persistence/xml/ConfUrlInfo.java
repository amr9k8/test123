package com.adventnet.persistence.xml;

import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;

public class ConfUrlInfo {
   URL url;
   String moduleName;
   Long moduleId;
   private static String server_home = AppResources.SERVER_HOME;

   public ConfUrlInfo(String moduleName, Long moduleId, URL serverHome) throws Exception {
      this.url = serverHome;
      this.moduleName = moduleName;
      this.moduleId = moduleId;
   }

   public String getModuleName() {
      return this.moduleName;
   }

   public Long getModuleId() {
      return this.moduleId;
   }

   public String getURL() {
      return this.url.toExternalForm();
   }

   public URL getResource(String fileName) {
      String urlstr = this.url.toString();
      if (!urlstr.endsWith(File.separator)) {
         urlstr = urlstr + File.separator;
      }

      urlstr = urlstr + "conf" + File.separator + this.moduleName + File.separator + fileName;

      try {
         URL resourceURL = new URL(urlstr);
         String fileString = resourceURL.getFile();
         File resourceFile = new File(fileString);
         return resourceFile.exists() ? resourceURL : null;
      } catch (Exception var6) {
         return null;
      }
   }

   public static String getRelativePath(String urlString) {
      try {
         StringBuilder relativePath = new StringBuilder("file:${server.home}");
         if (urlString.startsWith("file:")) {
            urlString = urlString.substring(5);
         }

         urlString = new File(urlString).getCanonicalPath().replaceAll("\\\\", "/");
         relativePath.append(urlString.substring(urlString.lastIndexOf("/conf/")));
         return relativePath.toString();
      } catch (Exception var2) {
         var2.printStackTrace();
         return null;
      }
   }

   public static String getExactPath(String relativePathString) {
      try {
         String serverHome = URLDecoder.decode(new File(server_home).toURI().toURL().toExternalForm(), "UTF-8");
         serverHome = serverHome.substring(5, serverHome.length() - 10);
         return relativePathString.replaceAll("\\$\\{server.home\\}", serverHome);
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }

   @Override
   public String toString() {
      return "ConfFile :: ModuleName --> " + this.moduleName + "   URL --> " + this.url;
   }
}
