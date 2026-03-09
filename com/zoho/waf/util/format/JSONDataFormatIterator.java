package com.zoho.waf.util.format;

import java.util.Iterator;
import org.json.JSONObject;

public class JSONDataFormatIterator implements DataFormatIterator {
   private Iterator<Object> iterator;

   public JSONDataFormatIterator(Iterator<Object> iterator) {
      this.iterator = iterator;
   }

   @Override
   public boolean hasNext() {
      return this.iterator.hasNext();
   }

   public DataFormat next() {
      Object object = this.iterator.next();
      return object instanceof JSONObject ? new JSONDataFormat((JSONObject)object) : null;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object next() {
      return this.next();
   }
}
