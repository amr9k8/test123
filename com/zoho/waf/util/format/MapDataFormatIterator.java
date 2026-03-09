package com.zoho.waf.util.format;

import java.util.Iterator;
import java.util.Map;

public class MapDataFormatIterator implements DataFormatIterator {
   private Iterator<Object> iterator;

   public MapDataFormatIterator(Iterator<Object> iterator) {
      this.iterator = iterator;
   }

   @Override
   public boolean hasNext() {
      return this.iterator.hasNext();
   }

   public DataFormat next() {
      Object object = this.iterator.next();
      return object instanceof Map ? new MapDataFormat((Map<String, Object>)object) : null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object next() {
      return this.next();
   }
}
