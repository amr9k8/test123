package com.adventnet.db.persistence.metadata.generator;

import java.io.FileNotFoundException;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;

public class DDXMLGeneratorException extends Exception {
   public DDXMLGeneratorException(String message, Throwable exc) {
      super(message, exc);
   }

   public DDXMLGeneratorException(Throwable exc) {
      super(exc);
   }

   public static int getErrorCode(Exception exc) {
      int errorCode = 0;
      if (exc instanceof FileNotFoundException) {
         errorCode = 1001;
      } else if (exc instanceof ParserConfigurationException) {
         errorCode = 1002;
      } else if (exc instanceof TransformerConfigurationException) {
         errorCode = 1003;
      } else if (exc instanceof TransformerException) {
         errorCode = 1004;
      }

      return errorCode;
   }
}
