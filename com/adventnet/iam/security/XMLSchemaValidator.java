package com.adventnet.iam.security;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;
import org.xml.sax.helpers.XMLReaderFactory;

public class XMLSchemaValidator {
   private static final Logger LOGGER = Logger.getLogger(XMLSchemaValidator.class.getName());
   static XMLReader reader = null;

   public static void validateXMLSchema(String fileName) throws Exception {
      if (reader == null) {
         reader = XMLReaderFactory.createXMLReader("org.apache.xerces.parsers.SAXParser");
         reader.setFeature("http://xml.org/sax/features/validation", true);
         reader.setFeature("http://apache.org/xml/features/validation/schema", true);
         reader.setErrorHandler(new XMLSchemaValidator.ErrorHandler());
      }

      reader.parse(fileName);
   }

   static class ErrorHandler extends DefaultHandler {
      @Override
      public void warning(SAXParseException e) throws SAXException {
         XMLSchemaValidator.LOGGER.log(Level.WARNING, "\nPARSE_WARNING: " + this.getDetails(e));
         throw e;
      }

      @Override
      public void error(SAXParseException e) throws SAXException {
         XMLSchemaValidator.LOGGER.log(Level.SEVERE, "\nPARSE_ERROR: " + this.getDetails(e));
         throw e;
      }

      @Override
      public void fatalError(SAXParseException e) throws SAXException {
         XMLSchemaValidator.LOGGER.log(Level.SEVERE, "\nPARSE_FATAL_ERROR: " + this.getDetails(e));
         throw e;
      }

      String getDetails(SAXParseException e) {
         return "File : "
            + e.getSystemId()
            + " ## Line No: "
            + e.getLineNumber()
            + " ## Column number: "
            + e.getColumnNumber()
            + " ## Message : "
            + e.getMessage();
      }
   }
}
