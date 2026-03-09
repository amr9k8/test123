package com.adventnet.webclient.util;

import javax.xml.transform.ErrorListener;
import javax.xml.transform.TransformerException;

public class ErrorListenerImpl implements ErrorListener {
   public void warning(TransformerException e) throws TransformerException {
      System.err.println("TRANSFORMATION WARNING!");
      System.err.println(e.getMessageAndLocation());
      throw e;
   }

   public void error(TransformerException e) throws TransformerException {
      System.err.println("TRANSFORMATION ERROR!");
      System.err.println(e.getMessageAndLocation());
      throw e;
   }

   public void fatalError(TransformerException e) throws TransformerException {
      System.err.println("TRANSFORMATION FATAL ERROR!!");
      System.err.println(e.getMessageAndLocation());
      throw e;
   }
}
