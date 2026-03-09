package com.adventnet.tree.parser;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

public class TreeDefinitionEntityResolver implements EntityResolver {
   @Override
   public InputSource resolveEntity(String publicID, String systemID) throws IOException {
      try {
         File file = new File(systemID);
         String fileName = file.getName();
         ClassLoader clsLoader = this.getClass().getClassLoader();
         URL url = clsLoader.getResource("dtd/tree-definition.dtd");
         InputStream stream = url.openStream();
         return new InputSource(stream);
      } catch (Exception var8) {
         Logger.getLogger(this.getClass().getName()).log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
         throw new IOException(var8.getMessage());
      }
   }
}
