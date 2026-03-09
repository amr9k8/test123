package com.adventnet.sym.adsm.security.server;

import java.io.File;
import java.io.FileInputStream;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

public class ADMPResolver extends DefaultHandler {
   private String webPath = "";

   public ADMPResolver(String webPath) {
      this.webPath = webPath;
   }

   @Override
   public InputSource resolveEntity(String publicId, String systemId) {
      System.out.println(" PUVLID " + publicId + " DD " + systemId);
      InputSource source = null;

      try {
         FileInputStream stream = new FileInputStream(new File(this.webPath));
         source = new InputSource(stream);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return source;
   }
}
