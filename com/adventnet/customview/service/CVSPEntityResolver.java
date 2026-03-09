package com.adventnet.customview.service;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class CVSPEntityResolver implements EntityResolver {
   @Override
   public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException {
      InputStream stream = this.getClass().getClassLoader().getResourceAsStream("dtd/customview-service-providers.dtd");
      BufferedInputStream bis = new BufferedInputStream(stream);
      return new InputSource(bis);
   }
}
