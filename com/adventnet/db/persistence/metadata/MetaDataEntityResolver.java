package com.adventnet.db.persistence.metadata;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URLDecoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.ext.EntityResolver2;

public class MetaDataEntityResolver implements EntityResolver2 {
   private static final Logger LOGGER = Logger.getLogger(MetaDataEntityResolver.class.getName());
   private boolean handlePublicIDs = false;
   String ddXMLDirectory = null;

   public void handlePublicID(boolean handle) {
      this.handlePublicIDs = handle;
   }

   public void setDDXMLDir(String dir) {
      this.ddXMLDirectory = dir;
   }

   @Override
   public InputSource resolveEntity(String publicId, String systemId) throws SAXException, IOException {
      LOGGER.log(Level.INFO, "Entered resolveEntity :: publicId :: [{0}], systemId :: [{1}]", new Object[]{publicId, systemId});
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public InputSource getExternalSubset(String name, String baseURI) throws SAXException, IOException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public InputSource resolveEntity(String name, String publicId, String baseURI, String systemId) throws SAXException, IOException {
      LOGGER.log(
         Level.INFO,
         "Entered resolveEntity2 :: systemId :: [{0}], publicId :: [{1}], name :: [{2}], baseURI :: [{3}]",
         new Object[]{systemId, publicId, name, baseURI}
      );
      boolean defaultDTD = false;
      if (publicId != null) {
         if (!this.handlePublicIDs) {
            throw new SAXException("The DOCTYPE of a data-dictionary.xml should contain only systemId as \"data-dictionary.dtd\"");
         }

         defaultDTD = true;
      }

      if (systemId != null && systemId.indexOf("http:") < 0) {
         BufferedInputStream bis = null;
         if (!defaultDTD && !"data-dictionary.dtd".equals(systemId)) {
            File file = new File(URLDecoder.decode(this.ddXMLDirectory + File.separator + systemId, "UTF-8"));
            LOGGER.log(Level.INFO, "Resolved systemId File is :: [{0}]", file);
            bis = new BufferedInputStream(new FileInputStream(file));
         } else {
            bis = new BufferedInputStream(this.getClass().getClassLoader().getResourceAsStream("dtd/data-dictionary.dtd"));
         }

         return new InputSource(bis);
      } else {
         throw new SAXException("SystemID cannot be [null] or an URL :: [" + systemId + "]");
      }
   }
}
