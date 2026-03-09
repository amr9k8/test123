package com.adventnet.webclient.util;

import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class EntityResolverImpl implements EntityResolver {
   private InputStream dtdFileStream = null;
   private Properties dtdMappings = null;
   private String dtdFileName = null;

   public EntityResolverImpl(Properties mappings) {
      this.dtdMappings = mappings;
   }

   public EntityResolverImpl(InputStream dtdStream, Properties mappings) {
      this(mappings);
      this.dtdFileStream = dtdStream;
   }

   public EntityResolverImpl(String dtdFileName) {
      this.dtdFileName = dtdFileName;
   }

   public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException {
      BufferedInputStream bis = null;
      if (this.dtdFileName != null) {
         FileInputStream dtdFileStream = new FileInputStream(this.dtdFileName);
         bis = new BufferedInputStream(dtdFileStream);
      } else if (this.dtdFileStream != null) {
         bis = new BufferedInputStream(this.dtdFileStream);
      } else {
         bis = new BufferedInputStream(this.getClass().getResourceAsStream(this.dtdMappings.getProperty(publicId)));
      }

      InputSource inputSource = new InputSource(bis);
      return inputSource;
   }
}
