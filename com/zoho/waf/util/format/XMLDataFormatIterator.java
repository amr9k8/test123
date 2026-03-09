package com.zoho.waf.util.format;

import java.util.Iterator;
import org.w3c.dom.Element;

public class XMLDataFormatIterator implements DataFormatIterator {
   private Iterator<Object> iterator;

   public XMLDataFormatIterator(Iterator<Object> iterator) {
      this.iterator = iterator;
   }

   @Override
   public boolean hasNext() {
      return this.iterator.hasNext();
   }

   public DataFormat next() {
      Object object = this.iterator.next();
      return object instanceof Element ? new XMLDataFormat((Element)object) : null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object next() {
      return this.next();
   }
}
