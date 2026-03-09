package com.zoho.waf.util.format;

import com.zoho.waf.util.error.GeneralException;
import java.util.Iterator;

public abstract class DataFormatConverter {
   protected DataFormat input;
   protected DataFormat output;

   public DataFormatConverter() {
   }

   public DataFormatConverter(DataFormat input) {
      this.input = input;
   }

   public void setInput(DataFormat input) {
      this.input = input;
   }

   public DataFormat getInput() {
      return this.input;
   }

   protected void processKey(String key) throws GeneralException {
      Object value = this.input.get(key);
      this.putAttribute(key, value);
   }

   protected void putAttribute(String key, Object value) {
      this.output.put(key, value);
   }

   protected void processInputChild(String key, DataFormat format) throws GeneralException {
      Object object = this.getOutputFormat(key, format);
      this.output.putChild(key, object);
   }

   protected void processInputChildIterator(String key, DataFormatIterator iterator) throws GeneralException {
      if (iterator != null) {
         while (iterator.hasNext()) {
            this.processInputChild(key, iterator.next());
         }
      }
   }

   public void transform() throws GeneralException {
      Iterator<String> keys = this.input.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         Object value = this.input.get(key);
         if (this.input.isChild(value)) {
            this.processInputChild(key, this.input.getChildFormat(key));
         } else if (this.input.isChildIterator(value)) {
            this.processInputChildIterator(key, this.input.getAllChildFormatIterator(key));
         } else {
            this.processKey(key);
         }
      }
   }

   protected abstract DataFormat getNewOutputInstance() throws GeneralException;

   protected abstract Object getOutputFormat(String var1, DataFormat var2) throws GeneralException;

   public DataFormat getOutput() throws GeneralException {
      if (this.output == null) {
         this.output = this.getNewOutputInstance();
         this.transform();
      }

      return this.output;
   }
}
