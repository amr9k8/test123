package com.adventnet.persistence.xml;

import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.api.TransformerFactoryUtil;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactoryConfigurationError;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Element;

class XmlWriter {
   private static final String CLASS_NAME = XmlWriter.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   String xmlVersion = "1.0";

   void setXmlVersion(String xmlVersion) {
      this.xmlVersion = xmlVersion;
   }

   void write(Element element, OutputStream os, String encodingString) throws TransformerException, TransformerFactoryConfigurationError, IllegalArgumentException, IOException {
      LOGGER.entering(CLASS_NAME, "write", new Object[]{element});
      Transformer transformer = TransformerFactoryUtil.newInstance().newTransformer();
      DOMSource source = new DOMSource(element);
      StreamResult result = new StreamResult(os);
      String es = encodingString;
      if (this.isNullOrEmpty(encodingString)) {
         es = PersistenceInitializer.getConfigurationValue("xml-encoding-string");
         if (this.isNullOrEmpty(es)) {
            es = "iso-8859-1";
         }
      }

      LOGGER.log(Level.FINE, "es :: [{0}]", es);
      Properties prop = new Properties();
      prop.setProperty("encoding", es);
      prop.setProperty("indent", "yes");
      prop.setProperty("method", "xml");
      prop.put("{http://xml.apache.org/xslt}indent-amount", "4");
      prop.setProperty("version", this.xmlVersion);
      transformer.setOutputProperties(prop);
      transformer.transform(source, result);
      LOGGER.exiting(CLASS_NAME, "write");
   }

   private boolean isNullOrEmpty(String s) {
      return s == null || s.trim().length() == 0;
   }
}
