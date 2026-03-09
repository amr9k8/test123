package com.adventnet.tree.parser;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLDecoder;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

public class TreeDefEntityResolverForTesting implements EntityResolver {
   @Override
   public InputSource resolveEntity(String publicID, String systemID) throws IOException {
      try {
         File file = new File(systemID);
         String fileName = file.getName();
         ClassLoader clsLoader = this.getClass().getClassLoader();
         URL url = new URL(URLDecoder.decode(new File("./conf/tree-definition.dtd").toURI().toURL().toExternalForm(), "UTF-8"));
         System.out.println("URL ::: " + url);
         InputStream stream = url.openStream();
         return new InputSource(stream);
      } catch (Exception var8) {
         var8.printStackTrace();
         throw new IOException(var8.getMessage());
      }
   }
}
