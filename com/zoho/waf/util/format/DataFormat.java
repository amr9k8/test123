package com.zoho.waf.util.format;

import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.error.GeneralException;
import java.util.Collection;
import java.util.Iterator;

public interface DataFormat<T> {
   Iterator<String> keys();

   void put(String var1, Object var2);

   Object get(String var1);

   default Object get(String key, Object defaultValue) {
      Object obj = this.get(key);
      return obj == null ? defaultValue : obj;
   }

   String getString(String var1);

   default String getString(String key, String defaultValue) {
      String value = this.getString(key);
      return value == null ? defaultValue : value;
   }

   boolean isChild(Object var1);

   boolean isChildIterator(Object var1);

   void putChild(String var1, Object var2) throws GeneralException;

   Object getFirstChild(String var1) throws GeneralException;

   void putChildViaFormat(String var1, DataFormat var2);

   void putChildViaFormat(String var1, Collection<DataFormat> var2);

   default void putChildViaFormatIterator(String key, DataFormatIterator valuesIterator) {
      while (valuesIterator.hasNext()) {
         this.putChildViaFormat(key, valuesIterator.next());
      }
   }

   DataFormat getChildFormat(String var1) throws GeneralException;

   Collection<DataFormat> getAllChildAsFormat(String var1);

   DataFormatIterator getAllChildFormatIterator(String var1) throws GeneralException;

   DataFormat getFirstChildAsFormat(String var1);

   T getOriginal();

   default DataFormat convertTo(FormatFactory formatFactory) throws GeneralException {
      throw new GeneralException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   FormatFactory getFormatterFactory();
}
