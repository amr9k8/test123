package com.adventnet.db.persistence.metadata;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class MetaDataErrorHandler implements ErrorHandler {
   private static final Logger OUT = Logger.getLogger(MetaDataErrorHandler.class.getName());

   @Override
   public void error(SAXParseException exception) throws SAXException {
      String id = exception.getSystemId() == null ? "SystemId Unknown" : exception.getSystemId();
      String message = id + "; Line " + exception.getLineNumber() + "; Column " + exception.getColumnNumber() + "; ";
      System.err.print(message);
      OUT.log(Level.SEVERE, message);
      throw new SAXException(message + System.getProperty("line.separator") + exception.getMessage());
   }

   @Override
   public void fatalError(SAXParseException exception) throws SAXException {
      String id = exception.getSystemId() == null ? "SystemId Unknown" : exception.getSystemId();
      String message = id + "; Line " + exception.getLineNumber() + "; Column " + exception.getColumnNumber() + "; ";
      System.err.print(message);
      OUT.log(Level.SEVERE, message);
      throw new SAXException(message + System.getProperty("line.separator") + exception.getMessage());
   }

   @Override
   public void warning(SAXParseException exception) throws SAXException {
      String id = exception.getSystemId() == null ? "SystemId Unknown" : exception.getSystemId();
      String message = id + "; Line " + exception.getLineNumber() + "; Column " + exception.getColumnNumber() + "; ";
      OUT.log(Level.WARNING, message);
      OUT.log(Level.WARNING, "Parser warning: {0}", exception.getMessage());
   }
}
