package com.adventnet.sym.adsm.common.server.security;

import java.io.File;
import java.io.FileInputStream;
import java.util.Enumeration;
import java.util.Properties;
import javax.servlet.http.HttpServletResponse;

public class SecurityManager {
   private static SecurityManager instance = null;
   private static Properties securitParams;

   private SecurityManager() {
      securitParams = new Properties();

      try {
         String fileName = System.getProperty("server.dir") + File.separator + "conf" + File.separator + "security_params.conf";
         File propFile = new File(fileName);
         if (propFile.exists()) {
            FileInputStream stream = new FileInputStream(fileName);
            securitParams.load(stream);
            stream.close();
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static SecurityManager getInstance() {
      if (instance == null) {
         synchronized (SecurityManager.class) {
            if (instance == null) {
               instance = new SecurityManager();
            }
         }
      }

      return instance;
   }

   public void setHeader(HttpServletResponse response) {
      Enumeration enu = securitParams.propertyNames();

      while (enu.hasMoreElements()) {
         String key = (String)enu.nextElement();
         response.setHeader(key, securitParams.getProperty(key));
      }
   }
}
